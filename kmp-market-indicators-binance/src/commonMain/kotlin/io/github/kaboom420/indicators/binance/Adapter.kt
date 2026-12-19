package io.github.kaboom420.indicators.binance

import io.github.kaboom420.binance.AggregateTrade
import io.github.kaboom420.binance.BookTicker
import io.github.kaboom420.binance.Candle
import io.github.kaboom420.binance.CandleUpdate
import io.github.kaboom420.binance.Decimal
import io.github.kaboom420.binance.Depth
import io.github.kaboom420.binance.Level as BookLevel
import io.github.kaboom420.binance.Symbol
import io.github.kaboom420.binance.Trade
import io.github.kaboom420.indicators.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Convert linear USDⓈ-M [candles](https://developers.binance.com/en/docs/catalog/core-trading-derivatives-trading-usd-s-m-futures/api/rest-api/market-data#kline-candlestick-data).
 * Base volume and quote turnover are preserved. Inverse contracts use different units.
 * Keep the original decimals for all exchange-facing calculations.
 */
public fun Candle.toBar(): Bar = Bar(
    openTime, open.text.toDouble(), high.text.toDouble(), low.text.toDouble(), close.text.toDouble(),
    volume.text.toDouble(), turnover.text.toDouble(), takerBuyVolume.text.toDouble(),
)

/**
 * One observation. A partial candle may be replaced any number of times.
 * @property update Original exchange event with symbol, source timestamps and final flag.
 * @property value Output of this update, or null during warm-up.
 * @property completed Number of distinct final observations, including the seed.
 */
public data class Reading<T : Any>(
    public val update: CandleUpdate,
    public val value: T?,
    public val completed: Long,
)

/**
 * Calculate one study per collector from a single linear USDⓈ-M kline stream.
 * [Kline stream](https://developers.binance.com/en/docs/catalog/core-trading-derivatives-trading-usd-s-m-futures/api/ws-streams/market#kline-candlestick-streams)
 *
 * @param prototype Calculator to clone once per subscriber.
 * @param intervalMillis Pass the expected fixed duration to reject missing closes.
 * @param seed Chronological, confirmed bars. Seed bars that open at or after the first live bar are
 * ignored. Confirm any earlier seed close before subscribing, especially at interval boundaries.
 * The upstream owner is responsible for connecting, deduplicating old frames and replaying gaps.
 * Repeated identical final frames are ignored. A conflicting close fails the collection.
 */
public fun <T : Any> Flow<CandleUpdate>.study(
    prototype: Study<T>,
    intervalMillis: Long? = null,
    seed: List<Candle> = emptyList(),
): Flow<Reading<T>> = flow {
    val stream = CandleStream(prototype, intervalMillis)
    var symbol: Symbol? = null
    this@study.collect { update ->
        require(symbol == null || symbol == update.symbol) { "A study requires a single symbol" }
        if (symbol == null) {
            // The live stream decides which seed bars are history. REST returns the open candle last.
            for (bar in seed) if (bar.openTime < update.candle.openTime) stream.update(bar.toBar(), true)
        }
        symbol = update.symbol
        val bar = update.candle.toBar()
        val previous = stream.size
        val result = stream.update(bar, update.closed)
        if (!update.closed || previous != stream.size) emit(Reading(update, result, stream.size))
    }
}

/** Convert the displayed [top of book](https://developers.binance.com/en/docs/catalog/core-trading-derivatives-trading-usd-s-m-futures/api/rest-api/market-data#symbol-order-book-ticker). Reject locked, crossed or empty quotes. */
public fun BookTicker.toQuote(): Quote = Quote(
    Level(bidPrice.text.toDouble(), bidQty.text.toDouble()),
    Level(askPrice.text.toDouble(), askQty.text.toDouble()),
)

/** Convert one nonempty price level. A zero-size depth update is a deletion, never a quote. */
public fun BookLevel.toLevel(): Level = Level(price.text.toDouble(), quantity.text.toDouble())

/** Aggregate a synchronized [depth snapshot](https://developers.binance.com/en/docs/catalog/core-trading-derivatives-trading-usd-s-m-futures/api/rest-api/market-data#order-book), best levels first. Requires both sides at the requested depth. */
public fun Depth.imbalance(depth: Int, notional: Boolean = false): Double =
    depthImbalance(bids.take(depth).map { it.toLevel() }, asks.take(depth).map { it.toLevel() }, depth, notional)

private fun Decimal.fixed(): Pair<String, Int> {
    val value = text.lowercase()
    val mantissa = value.substringBefore('e')
    val shift = value.substringAfter('e', "0").toInt()
    require(shift in -128..128 && !mantissa.startsWith('-')) { "Expected a positive exchange decimal" }
    val raw = mantissa.replace(".", "").trimStart('0')
    require(raw.isNotEmpty())
    val digits = raw.trimEnd('0')
    return digits to (mantissa.substringAfter('.', "").length - shift - (raw.length - digits.length))
}

/** Divide as scaled integers. A nonintegral tick or an oversized coefficient is an error. */
private fun Decimal.tick(step: Decimal): Long {
    val (a, x) = fixed()
    val (b, y) = step.fixed()
    val numerator = (a + "0".repeat(maxOf(0, y - x))).toLong()
    val denominator = (b + "0".repeat(maxOf(0, x - y))).toLong()
    require(numerator % denominator == 0L) { "Trade price is off tick" }
    return numerator / denominator
}

/**
 * Convert an aggregate print using the exchange tick size and full traded quantity.
 * A buyer acting as maker implies an aggressive sell. Both scaled coefficients must fit in a Long.
 * [Aggregate trades](https://developers.binance.com/en/docs/catalog/core-trading-derivatives-trading-usd-s-m-futures/api/rest-api/market-data#compressed-aggregate-trades-list)
 */
public fun AggregateTrade.toPrint(tickSize: Decimal): Print =
    Print(price.tick(tickSize), quantity.text.toDouble(), !isBuyerMaker)

/** Convert one raw execution. Do not mix it with aggregate prints of the same trades. */
public fun Trade.toPrint(tickSize: Decimal): Print =
    Print(price.tick(tickSize), quantity.text.toDouble(), !isBuyerMaker)
