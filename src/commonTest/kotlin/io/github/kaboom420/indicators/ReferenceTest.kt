package io.github.kaboom420.indicators

import kotlin.math.*
import kotlin.random.Random
import kotlin.test.*

/** Independent batch formulas. These deliberately recompute windows instead of using streaming helpers. */
class ReferenceTest {
    private fun near(expected: Double, actual: Double?, tolerance: Double = 1e-8) {
        assertEquals(expected, assertNotNull(actual), tolerance)
    }

    @Test fun rollingWindowsAgainstDirectSums() {
        val rng = Random(9337)
        val data = List(1333) { rng.nextInt(-500, 500) / 4.0 }
        for (n in listOf(1, 2, 5, 37, 256, 511)) {
            val mean = sma(n)
            val line = wma(n)
            val deviation = stdev(n)
            val oldestHigh = highestBars(n)
            val oldestLow = lowestBars(n)
            val med = median(n)
            val fit = if (n > 1) regression(n) else null
            for (i in data.indices) {
                val x = data[i]
                val series = listOf(mean, line, deviation, oldestHigh, oldestLow, med)
                if (i + 1 < n) {
                    for (stream in series) assertNull(stream.push(x))
                    assertNull(fit?.push(x))
                    continue
                }
                val w = data.subList(i + 1 - n, i + 1)
                val center = w.average()
                val weighted = w.indices.sumOf { (it + 1) * w[it] } / (n * (n + 1) / 2.0)
                val sd = sqrt(w.sumOf { (it - center) * (it - center) } / n)
                val sorted = w.sorted()
                near(center, mean.push(x))
                near(weighted, line.push(x))
                near(sd, deviation.push(x))
                near((n - 1 - w.lastIndexOf(sorted.last())).toDouble(), oldestHigh.push(x))
                near((n - 1 - w.lastIndexOf(sorted.first())).toDouble(), oldestLow.push(x))
                near((sorted[n / 2] + sorted[(n - 1) / 2]) * 0.5, med.push(x))
                if (fit != null) {
                    val middle = (n - 1) / 2.0
                    val slope = w.indices.sumOf { (it - middle) * (w[it] - center) } /
                        w.indices.sumOf { (it - middle) * (it - middle) }
                    val result = assertNotNull(fit.push(x))
                    near(slope, result.slope)
                    near(center + slope * middle, result.value)
                    near(center - slope * middle, result.intercept)
                }
            }
        }
    }

    @Test fun slidingQuantilesMatchFullSortWithTiesPreviewsAndExtremeValues() {
        val data = List(87) { ((it * 17 + it / 7) % 9 - 4).toDouble() }
        for (n in listOf(1, 2, 5, 16)) for (p in listOf(0.0, 0.1, 0.5, 0.75, 1.0)) {
            val stream = quantile(n, p)
            for ((i, x) in data.withIndex()) {
                stream.preview(45.0)
                val before = stream.preview(x)
                val actual = stream.push(x)
                assertEquals(before, actual)
                if (i + 1 < n) {
                    assertNull(actual)
                } else {
                    val sorted = data.subList(i + 1 - n, i + 1).sorted()
                    val rank = (n - 1) * p
                    val a = rank.toInt()
                    val b = ceil(rank).toInt()
                    near(sorted[a] + (sorted[b] - sorted[a]) * (rank - a), actual)
                }
            }
        }
        for (p in listOf(0.0, 0.5, 1.0)) {
            val q = quantile(2, p)
            assertNull(q.push(-Double.MAX_VALUE))
            assertEquals((2 * p - 1) * Double.MAX_VALUE, q.push(Double.MAX_VALUE))
        }
    }

    @Test fun hullAverageRoundsTheSquareRootDown() {
        val rng = Random(4242)
        val data = List(400) { rng.nextInt(-500, 500) / 4.0 }
        fun direct(w: List<Double>): Double = w.indices.sumOf { (it + 1) * w[it] } / (w.size * (w.size + 1) / 2.0)
        // 7, 14 and 15 are lengths where rounding to nearest would pick a longer final WMA.
        for (n in listOf(4, 7, 14, 15, 20)) {
            val half = max(1, n / 2)
            val root = floor(sqrt(n.toDouble())).toInt()
            val raw = data.indices.map { i ->
                if (i + 1 < n) null else 2 * direct(data.subList(i + 1 - half, i + 1)) - direct(data.subList(i + 1 - n, i + 1))
            }
            val stream = hma(n)
            for (i in data.indices) {
                val actual = stream.push(data[i])
                if (i + 1 < n + root - 1) assertNull(actual) else
                    near(direct(raw.subList(i + 1 - root, i + 1).map { it!! }), actual)
            }
        }
    }

    @Test fun ichimokuCountsCurrentBarInDisplacement() {
        val rng = Random(2626)
        val bars = List(300) { i ->
            val open = 100 + rng.nextInt(-40, 40) / 4.0
            val close = 100 + rng.nextInt(-40, 40) / 4.0
            Bar(i * 60_000L, open, max(open, close) + rng.nextInt(0, 8) / 4.0, min(open, close) - rng.nextInt(0, 8) / 4.0, close)
        }
        fun mid(i: Int, n: Int): Double? = if (i + 1 < n) null else
            bars.subList(i + 1 - n, i + 1).let { w -> (w.maxOf { it.high } + w.minOf { it.low }) / 2 }
        fun spanA(i: Int): Double? { val t = mid(i, 9); val k = mid(i, 26); return if (t == null || k == null) null else (t + k) / 2 }
        val stream = ichimoku()
        for (i in bars.indices) {
            val actual = stream.push(bars[i])
            // A displacement of 26 includes the current bar, so look back 25 bars.
            val source = i - 25
            val a = if (source < 0) null else spanA(source)
            val b = if (source < 0) null else mid(source, 52)
            if (a == null || b == null) assertNull(actual?.cloudTop) else {
                near(max(a, b), actual?.cloudTop)
                near(min(a, b), actual?.cloudBottom)
            }
        }
        val unshifted = ichimoku(displacement = 1)
        for (i in bars.indices) {
            val actual = unshifted.push(bars[i])
            val a = spanA(i); val b = mid(i, 52)
            if (a != null && b != null) near(max(a, b), actual?.cloudTop)
        }
    }

    @Test fun highOffsetsAndSmallPriceChanges() {
        val sd = stdev(40)
        val ma = wma(40)
        val offset = 1_000_000_000.0
        for (i in 0 until 40_000) {
            val input = offset + if (i % 2 == 0) 0.125 else -0.125
            val v = sd.push(input)
            val m = ma.push(input)
            if (i >= 39 && i % 47 == 0) {
                near(0.125, v, 1e-7)
                near(offset + (input - offset) / 41.0, m, 2e-7)
            }
        }
        near(1.0, correlation(4).calculate(listOf(1.0 to 4.0, 3.0 to 8.0, 5.0 to 12.0, 8.0 to 18.0)).last())
        near(sqrt(2.0), stdev(2, sample = true).calculate(listOf(2.0, 4.0)).last())
    }

    @Test fun seedChoiceAndSeriesComposition() {
        val values = listOf(1.0, 3.0, 5.0, 7.0)
        assertEquals(listOf(null, null, 3.0, 5.0), ema(3).calculate(values))
        assertEquals(listOf(1.0, 2.0, 3.5, 5.25), ema(3, Seed.FIRST).calculate(values))
        near(13.0 / 3, rma(3).calculate(values).last())
        val fast = sma(2)
        val combined = fast.then(sma(2))
        assertEquals(listOf(null, null, 3.0, 5.0), combined.calculate(values))
        val difference = fast.zip(sma(3)) { a, b -> a - b }
        assertEquals(listOf(null, null, 1.0, 1.0), difference.calculate(values))
        assertEquals(0L, fast.count)
        assertTrue(fast.calculate(values.toDoubleArray())[0].isNaN())
        assertFailsWith<IllegalArgumentException> { fast.push(Double.NaN) }
        assertFailsWith<IllegalArgumentException> { sma(0) }
        assertFailsWith<IllegalArgumentException> { smooth(2, 1.1) }
        assertFailsWith<IllegalArgumentException> { quantile(7, -0.1) }
    }

    @Test fun rsiUsingSeparateWilderAverages() {
        val bars = observations(700)
        val r = rsi(14).onClose()
        val deltas = bars.zipWithNext { a, b -> b.close - a.close }
        var gains = deltas.take(14).sumOf { max(0.0, it) } / 14
        var losses = deltas.take(14).sumOf { max(0.0, -it) } / 14
        for ((i, bar) in bars.withIndex()) {
            val actual = r.push(bar)
            if (i < 14) assertNull(actual) else {
                if (i > 14) {
                    gains = (13 * gains + max(0.0, deltas[i - 1])) / 14
                    losses = (13 * losses + max(0.0, -deltas[i - 1])) / 14
                }
                near(100 - 100 / (1 + gains / losses), actual)
            }
        }
    }

    @Test fun trueRangeGapsAndDirectionalMovement() {
        val gap = listOf(Bar(0, 101.0, 104.0, 100.0, 102.0), Bar(1, 90.0, 96.0, 88.0, 90.0))
        assertEquals(listOf(4.0, 14.0), trueRange().calculate(gap))
        assertEquals(listOf(null, 14.0), trueRange(false).calculate(gap))
        near(9.0, atr(2).calculate(gap).last())
        val bars = observations(600)
        val direction = dmi(14, 8)
        val dx = mutableListOf<Double>()
        var up = 0.0
        var down = 0.0
        var range = 0.0
        var strength = 0.0
        for ((i, bar) in bars.withIndex()) {
            val reading = direction.push(bar)
            if (i < 14) assertNull(reading)
            if (i == 0) continue
            val prior = bars[i - 1]
            val a = bar.high - prior.high
            val b = prior.low - bar.low
            val k = if (i <= 14) 1.0 else 13.0 / 14
            up = k * up + if (a > b && a > 0) a else 0.0
            down = k * down + if (b > a && b > 0) b else 0.0
            range = k * range + maxOf(bar.high - bar.low, abs(prior.close - bar.low), abs(prior.close - bar.high))
            if (i < 14) continue
            assertNotNull(reading)
            near(100 * up / range, reading.plus)
            near(100 * down / range, reading.minus)
            dx += 100 * abs(up - down) / (up + down)
            near(dx.last(), reading.dx)
            if (dx.size < 8) assertNull(reading.adx) else {
                strength = if (dx.size == 8) dx.average() else (7 * strength + dx.last()) / 8
                near(strength, reading.adx)
            }
        }
    }

    @Test fun noSignalBeforeConfirmation() {
        val numbers = listOf(1.0, 9.0, 9.0, 6.0, 7.0)
        assertEquals(listOf(null, null, null, null, 9.0), pivotHigh(1, 2).calculate(numbers))
        val cross = crossover(10.0)
        assertNull(cross.push(10.0))
        assertEquals(true, cross.preview(11.0))
        assertEquals(false, cross.push(8.0))
        assertEquals(true, cross.push(11.0))
        assertEquals(false, cross.push(12.0))
        assertEquals(listOf(null, 0, 1, 2, 0).map { it?.toLong() }, barsSince().calculate(listOf(false, true, false, false, true)))
    }
}
