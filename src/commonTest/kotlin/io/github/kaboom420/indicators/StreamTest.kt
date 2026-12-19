package io.github.kaboom420.indicators

import kotlin.test.*

class StreamTest {
    private val first = Bar(0L, 10.0, 12.0, 9.0, 11.0, 3.0, 32.0, 2.5)
    private val second = Bar(60_000L, 11.0, 13.0, 8.0, 9.0, 2.0, 20.0, 0.0)

    @Test fun changingAndRepeatedKlines() {
        val stream = CandleStream(sma(2).onClose(), intervalMillis = 60_000L)
        assertNull(stream.update(first, false))
        assertFailsWith<IllegalArgumentException> { stream.update(second, false) }
        assertNull(stream.update(first, true))
        assertEquals(11.5, stream.update(second.copy(close = 12.0), false))
        assertNull(stream.last)
        assertEquals(10.0, stream.update(second, false))
        assertNull(stream.update(first, true))
        assertEquals(second, stream.pending)
        assertEquals(10.0, stream.update(second, true))
        assertEquals(10.0, stream.update(second, true))
        assertNull(stream.pending)
        assertEquals(2L, stream.size)
        assertFailsWith<IllegalArgumentException> { stream.update(second.copy(close = 12.0), true) }
        assertFailsWith<IllegalArgumentException> { stream.update(first, false) }
        assertFailsWith<IllegalArgumentException> { stream.update(second.copy(time = 180_000), true) }
        assertEquals(2L, stream.size)
        stream.update(first.copy(time = 120_000L), false)
        stream.discardPreview()
        assertNull(stream.pending)
        assertEquals(second, stream.closed)
        stream.reset()
        assertNull(stream.last)
        assertNull(stream.closed)
        assertEquals(0L, stream.size)
    }

    @Test fun fullBucketsOnly() {
        val combine = resample(60_000, 120_000)
        assertNull(combine.push(first))
        assertFailsWith<IllegalArgumentException> { combine.push(first) }
        val both = Bar(0L, 10.0, 13.0, 8.0, 9.0, 5.0, 52.0, 2.5)
        assertEquals(both, combine.preview(second))
        assertNull(combine.preview(second.copy(turnover = null))?.turnover)
        assertEquals(both, combine.push(second))
        assertEquals(2L, combine.count)
        assertNull(combine.push(first.copy(time = 120_000L)))
        assertFailsWith<IllegalArgumentException> { resample(60_000, 90_000) }
        assertFailsWith<IllegalArgumentException> { first.combine(first) }
    }

    @Test fun incompleteBucketsAreSkipped() {
        val combine = resample(60_000, 180_000)
        fun at(minute: Long) = first.copy(time = minute * 60_000L)
        // A live stream that starts mid-period waits for the next boundary.
        assertNull(combine.push(at(1)))
        assertNull(combine.push(at(2)))
        assertNull(combine.push(at(3)))
        assertNull(combine.push(at(4)))
        assertEquals(180_000L, combine.push(at(5))?.time)
        // A missing source bar drops that group instead of emitting a shorter one.
        assertNull(combine.push(at(6)))
        assertNull(combine.push(at(8)))
        assertNull(combine.push(at(9)))
        assertNull(combine.push(at(10)))
        assertEquals(540_000L, combine.push(at(11))?.time)
    }

    @Test fun quotedTurnoverAndSessionBoundaries() {
        val exact = vwap(VolumePrice.TRADED)
        assertEquals(32.0 / 3, exact.push(first))
        assertFailsWith<IllegalArgumentException> { exact.push(second.copy(turnover = null)) }
        assertEquals(10.4, assertNotNull(exact.push(second)), 1e-12)
        val day = 86_400_000L
        val zero = first.copy(time = day, volume = 0.0, buyVolume = 0.0, turnover = 0.0)
        assertNull(exact.preview(zero))
        assertEquals(10.4, assertNotNull(exact.last), 1e-12)
        assertNull(exact.push(zero))
        assertEquals(10.0, exact.push(second.copy(time = day + 60_000L)))
        val from = anchoredVwap(60_000L, VolumePrice.CLOSE)
        assertNull(from.push(first))
        assertEquals(9.0, from.push(second))
        assertEquals(-1L, sessionId(-1))
        assertEquals(-1L, sessionId(5, 60, 6))
        assertEquals(0L, sessionId(6, 60, 6))
        assertEquals(1L, sessionId(66, 60, 6))
    }

    @Test fun missingAggressorDataIsNotAZero() {
        val cumulative = cvd { sessionId(it.time) }
        assertEquals(2.0, cumulative.push(first))
        assertEquals(0.0, cumulative.preview(second))
        assertNull(cumulative.push(second.copy(buyVolume = null)))
        assertNull(cumulative.push(first.copy(time = 120_000L)))
        assertEquals(-2.0, cumulative.push(second.copy(time = 86_400_000L)))
        assertEquals(2.0, volumeDelta().push(first))
        assertNull(volumeDelta().push(first.copy(buyVolume = null)))
    }

    @Test fun quoteChangesAreNotExecutions() {
        val q = Quote(Level(99.0, 8.0), Level(101.0, 2.0))
        assertEquals(100.0, q.mid)
        assertEquals(100.6, q.microprice)
        assertEquals(0.6, q.imbalance)
        assertEquals(200.0, q.spreadBps)
        val ofi = orderFlowImbalance()
        assertNull(ofi.push(q))
        val next = Quote(Level(99.0, 7.0), Level(101.0, 6.0))
        assertEquals(-5.0, ofi.preview(next))
        assertEquals(-5.0, ofi.push(next))
        assertEquals(10.0, ofi.push(Quote(Level(100.0, 4.0), Level(102.0, 6.0))))
        val b = listOf(q.bid, Level(98.0, 2.0))
        val a = listOf(q.ask, Level(102.0, 3.0))
        assertEquals(1.0 / 3.0, depthImbalance(b, a, 2))
        assertEquals((988.0 - 508.0) / (988.0 + 508.0), depthImbalance(b, a, 2, notional = true))
        assertFailsWith<IllegalArgumentException> { depthImbalance(b, a, 3) }
        assertFailsWith<IllegalArgumentException> { depthImbalance(b.reversed(), a, 2) }
        assertFailsWith<IllegalArgumentException> { Quote(q.ask, q.bid) }
    }

    @Test fun signedVolumeAndValueArea() {
        val tape = listOf(Print(10, 4.0, true), Print(11, 2.0, false), Print(8, 3.0, false), Print(13, 3.0, true))
        val profile = assertNotNull(volumeProfile(tape, 2))
        assertEquals(12.0, profile.total)
        assertEquals(8L, profile.valueLow)
        assertEquals(11L, profile.valueHigh)
        assertEquals(Footprint(10L, 4.0, 2.0), profile.pointOfControl)
        assertEquals(2.0, profile.pointOfControl.delta)
        assertNull(volumeProfile(emptyList()))
        assertEquals(-2L, volumeProfile(listOf(Print(-1, 1.0, true)), 2)?.pointOfControl?.tick)
        val ratio = tradeImbalance(2).calculate(tape)
        assertEquals(listOf(null, 1.0 / 3, -1.0, 0.0), ratio)
    }

    @Test fun invalidInputIsRejectedAtTheSource() {
        assertFailsWith<IllegalArgumentException> { first.copy(close = 12.1) }
        assertFailsWith<IllegalArgumentException> { first.copy(volume = -1.0) }
        assertFailsWith<IllegalArgumentException> { first.copy(buyVolume = 4.0) }
        assertFailsWith<IllegalArgumentException> { first.copy(turnover = Double.NaN) }
        assertFailsWith<IllegalArgumentException> { first.copy(high = Double.POSITIVE_INFINITY) }
        assertFailsWith<IllegalArgumentException> { Print(12, 0.0, true) }
        assertFailsWith<IllegalArgumentException> { Level(12.0, 0.0) }
    }
}
