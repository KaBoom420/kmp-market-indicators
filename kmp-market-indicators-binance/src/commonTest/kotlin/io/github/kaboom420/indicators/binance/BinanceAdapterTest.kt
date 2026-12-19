package io.github.kaboom420.indicators.binance

import io.github.kaboom420.binance.*
import io.github.kaboom420.indicators.Print
import io.github.kaboom420.indicators.sma
import io.github.kaboom420.indicators.onClose
import io.github.kaboom420.indicators.vwap
import io.github.kaboom420.indicators.VolumePrice
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class BinanceAdapterTest {
    private val btc = Symbol("BTCUSDT")
    private val amount = Decimal("2.50")
    private val candle = Candle(
        0L, 59999L, Decimal("90.0"), Decimal("100"), Decimal("86"), Decimal("94"),
        amount, Decimal("230"), 7L, Decimal("1.2"), Decimal("112.8"),
    )

    @Test fun mappingAndTurnover() {
        val b = candle.toBar()
        assertEquals(2.5, b.volume)
        assertEquals(1.2, b.buyVolume)
        assertEquals(92.0, vwap(VolumePrice.TRADED).push(b))
    }

    @Test fun liveReplacementsAndDuplicateCloses() = runTest {
        val next = candle.copy(openTime = 60000L, closeTime = 119999L)
        val closed = CandleUpdate(btc, 120000L, next, true)
        val prototype = sma(2).onClose()
        val output = flowOf(
            CandleUpdate(btc, 60001L, next.copy(close = Decimal("90")), false),
            CandleUpdate(btc, 90001L, next.copy(close = Decimal("98")), false),
            closed, closed,
        ).study(prototype, 60000L, listOf(candle))
        val values = output.toList()
        assertEquals(listOf(92.0, 96.0, 94.0), values.map { it.value })
        assertEquals(listOf(1L, 1L, 2L), values.map { it.completed })
        assertEquals(values, output.toList())
        assertEquals(0L, prototype.count)
        assertFailsWith<IllegalArgumentException> {
            flowOf(closed, closed.copy(symbol = Symbol("ETHUSDT"))).study(prototype).toList()
        }
        assertFailsWith<IllegalArgumentException> {
            flowOf(closed).study(prototype, 30000L, listOf(candle)).toList()
        }
    }

    @Test fun seedSkipsTheStillOpenRestCandle() = runTest {
        val next = candle.copy(openTime = 60000L, closeTime = 119999L)
        val window = listOf(candle, next.copy(close = Decimal("90")))
        val values = flowOf(
            CandleUpdate(btc, 90001L, next.copy(close = Decimal("98")), false),
            CandleUpdate(btc, 120000L, next, true),
        ).study(sma(2).onClose(), 60000L, window).toList()
        assertEquals(listOf(96.0, 94.0), values.map { it.value })
        assertEquals(listOf(1L, 2L), values.map { it.completed })
    }

    @Test fun depthAndSpread() {
        val bid = Decimal("89")
        val ask = Decimal("91")
        val qty = Decimal("7.5")
        val quote = BookTicker(btc, bid, amount, ask, qty, 0, 12).toQuote()
        assertEquals(90.0, quote.mid)
        assertEquals(-0.5, quote.imbalance)
        val book = Depth(99, listOf(Level(bid, amount)), listOf(Level(ask, qty)), null, null)
        assertEquals(-0.5, book.imbalance(1))
        assertFailsWith<IllegalArgumentException> { book.imbalance(2) }
        assertFailsWith<IllegalArgumentException> { Level(ask, Decimal("0")).toLevel() }
    }

    @Test fun noDoubleRoundingInPriceBuckets() {
        val trade = AggregateTrade(11, Decimal("0.29000"), amount, 110, 115, 0L, true)
        assertEquals(Print(29L, 2.5, false), trade.toPrint(Decimal("0.010000")))
        assertEquals(Print(29L, 2.5, false), trade.toPrint(Decimal("1e-2")))
        assertEquals(Print(116L, 2.5, true),
            Trade(8, Decimal("29E-2"), amount, 0, false).toPrint(Decimal("0.0025")))
        assertFailsWith<IllegalArgumentException> { trade.toPrint(Decimal("0.04")) }
        assertFailsWith<IllegalArgumentException> { trade.toPrint(Decimal("0")) }
        assertFailsWith<IllegalArgumentException> { trade.toPrint(Decimal("1e-200")) }
    }
}
