package io.github.kaboom420.indicators

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sqrt

/** Rolling maximum. Equal values are resolved in favor of the newest observation. */
public fun highest(period: Int): Scalar = extreme(period, true, false)

/** Rolling minimum. */
public fun lowest(period: Int): Scalar = extreme(period, false, false)

/** Number of bars since the most recent maximum in a full window. */
public fun highestBars(period: Int): Scalar = extreme(period, true, true)

/** Number of bars since the most recent minimum in a full window. */
public fun lowestBars(period: Int): Scalar = extreme(period, false, true)

private fun extreme(period: Int, high: Boolean, age: Boolean): Scalar = indicator {
    val queue = Extreme(period, high)
    Evaluation { x, c -> queue.update(x, c, age) }
}

/** Rolling standard deviation. Set [sample] to use Bessel's correction. */
public fun stdev(period: Int, sample: Boolean = false): Scalar = indicator {
    require(!sample || period >= 2)
    val stats = Moments(period)
    Evaluation { x, c -> stats.next(x, c, sample)?.second }
}

/** Rolling variance. Population variance is the default. */
public fun variance(period: Int, sample: Boolean = false): Scalar = stdev(period, sample).map { it * it }

/** Rolling standard score. Constant windows score zero. */
public fun zScore(period: Int = 20): Scalar = indicator {
    val stats = Moments(period)
    Evaluation { x, c ->
        stats.next(x, c)?.let { (m, sd) -> if (sd == 0.0) 0.0 else (x - m) / sd }
    }
}

/** Rolling mean absolute deviation from the arithmetic mean. */
public fun meanDeviation(period: Int): Scalar = indicator {
    val w = Window(period)
    val avg = sma(period)
    Evaluation { x, c ->
        val result = avg.step(x, c)?.let { m ->
            var total = abs(x - m)
            for (i in 0 until period - 1) total += abs(w[i] - m)
            total / period
        }
        if (c) w.add(x)
        result
    }
}

/**
 * Quantile using linear interpolation between adjacent order statistics. [fraction] is in 0..1.
 * The previous observations stay sorted, so each bar costs binary searches and up to two array shifts.
 */
public fun quantile(period: Int, fraction: Double): Scalar = indicator {
    require(fraction in 0.0..1.0)
    val w = Window(period)
    val sorted = SortedValues(period - 1)
    val rank = (period - 1) * fraction
    val a = floor(rank).toInt()
    Evaluation { x, c ->
        val result = if (!w.ready) null else {
            val low = sorted.withCandidate(a, x)
            val weight = rank - a
            if (weight == 0.0) low else {
                val high = sorted.withCandidate(a + 1, x)
                // Opposite signs can overflow high - low even when both inputs are finite.
                if (low < 0 && high > 0) low * (1 - weight) + high * weight
                else low + weight * (high - low)
            }
        }
        if (c) {
            if (sorted.size == period - 1 && period > 1) sorted.remove(w[period - 2])
            if (period > 1) sorted.insert(x)
            w.add(x)
        }
        result
    }
}

// Ascending values in Double.compareTo order, the same order DoubleArray.sort uses.
internal class SortedValues(capacity: Int) {
    private val values = DoubleArray(capacity)
    var size = 0
        private set

    private fun lowerBound(x: Double): Int {
        var lo = 0
        var hi = size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (values[mid].compareTo(x) < 0) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun insert(x: Double) {
        val at = lowerBound(x)
        values.copyInto(values, at + 1, at, size)
        values[at] = x
        size++
    }

    fun remove(x: Double) {
        val at = lowerBound(x)
        require(at < size && values[at].compareTo(x) == 0) { "Value is not in the window" }
        values.copyInto(values, at, at + 1, size)
        size--
    }

    /** Order statistic [k] of these values together with [candidate]. */
    fun withCandidate(k: Int, candidate: Double): Double {
        val p = lowerBound(candidate)
        return when {
            k < p -> values[k]
            k == p -> candidate
            else -> values[k - 1]
        }
    }
}

/** Median. For even windows, average the two central observations. */
public fun median(period: Int): Scalar = quantile(period, 0.5)

/** Percentage of the previous [period] observations less than or equal to the current value. */
public fun percentileRank(period: Int): Scalar = indicator {
    val w = Window(period)
    Evaluation { x, c ->
        val value = if (w.full) 100.0 * (0 until period).count { w[it] <= x } / period else null
        if (c) w.add(x)
        value
    }
}

/** Least-squares fit over positions 0 through period − 1.
 * @property value Fitted value at the last observation.
 * @property slope Change per observation.
 * @property intercept Fitted value at position zero.
 */
public data class Regression(public val value: Double, public val slope: Double, public val intercept: Double)

/** Ordinary least squares on equally spaced observations, updated in amortized constant time. */
public fun regression(period: Int): Indicator<Double, Regression> = indicator {
    require(period >= 2)
    val w = Window(period)
    val n = period.toDouble()
    val center = (n - 1) * 0.5
    val ss = n * (n * n - 1) / 12
    var origin = 0.0
    var sum = 0.0
    var sumXY = 0.0
    var elapsed = 0
    val refresh = maxOf(256, period)
    Evaluation { x, c ->
        val base = if (w.size == 0) x else origin
        val y = x - base
        val expired = if (w.full) w.expired - base else 0.0
        val s = sum + y - expired
        val xy = if (w.full) sumXY - sum + expired + (period - 1) * y else sumXY + w.size * y
        val ready = w.ready
        if (c) {
            origin = base
            sum = s
            sumXY = xy
            w.add(x)
            if (++elapsed == refresh) {
                origin = x
                sum = 0.0
                sumXY = 0.0
                for (i in 0 until w.size) {
                    val v = w[i] - origin
                    sum += v
                    sumXY += (w.size - 1 - i) * v
                }
                elapsed = 0
            }
        }
        if (!ready) null else {
            val slope = (xy - center * s) / ss
            val mean = base + s / n
            Regression(mean + slope * center, slope, mean - slope * center)
        }
    }
}

/** Fitted line sampled [offset] positions before the end of the current window. */
public fun linreg(period: Int, offset: Int = 0): Scalar = regression(period).map { it.value - offset * it.slope }

/** Simple difference from [period] bars ago, also called momentum. */
public fun change(period: Int = 1): Scalar = indicator {
    val old = lag(length(period))
    Evaluation { x, c -> old.step(x, c)?.let { x - it } }
}

/** Rate of change in percentage points. A zero denominator yields a missing observation. */
public fun roc(period: Int = 10): Scalar = indicator {
    val old = lag(length(period))
    Evaluation { x, c -> old.step(x, c)?.takeUnless { it == 0.0 }?.let { (x - it) / it * 100 } }
}

/** Natural log return. Returns null when either price is non-positive. */
public fun logReturn(period: Int = 1): Scalar = indicator {
    val old = lag(length(period))
    Evaluation { x, c -> old.step(x, c)?.takeIf { x > 0 && it > 0 }?.let { ln(x / it) } }
}

/** Annualized realized volatility in percent for a caller-supplied number of bars per year. */
public fun historicalVolatility(period: Int, barsPerYear: Double): Scalar {
    require(barsPerYear > 0 && barsPerYear.isFinite())
    return logReturn().then(stdev(period, sample = true)).map { 100 * sqrt(barsPerYear) * it }
}

/** Pearson correlation over aligned numeric pairs. Undefined for a constant input. */
public fun correlation(period: Int): Indicator<Pair<Double, Double>, Double> = indicator {
    require(period >= 2)
    val xw = Window(period)
    val yw = Window(period)
    var xm = 0.0
    var ym = 0.0
    var xx = 0.0
    var yy = 0.0
    var xy = 0.0
    Evaluation { (x, y), c ->
        require(x.isFinite() && y.isFinite())
        var ax = xm
        var ay = ym
        var bx = xx
        var by = yy
        var cross = xy
        var count = xw.size
        if (xw.full) {
            val oldX = xw.expired
            val oldY = yw.expired
            val dx = oldX - ax
            val dy = oldY - ay
            count--
            ax -= dx / count
            ay -= dy / count
            bx -= dx * (oldX - ax)
            by -= dy * (oldY - ay)
            cross -= dx * (oldY - ay)
        }
        val dx = x - ax
        val dy = y - ay
        count++
        ax += dx / count
        ay += dy / count
        bx += dx * (x - ax)
        by += dy * (y - ay)
        cross += dx * (y - ay)
        if (c) {
            xw.add(x)
            yw.add(y)
            xm = ax
            ym = ay
            xx = bx
            yy = by
            xy = cross
        }
        if (count == period && bx > 0 && by > 0) (cross / sqrt(bx * by)).coerceIn(-1.0, 1.0) else null
    }
}
