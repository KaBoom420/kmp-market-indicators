package io.github.kaboom420.indicators

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Policy for an entirely flat RSI or money flow window. */
public enum class FlatWindow {
    /** Use the midpoint, 50. */
    NEUTRAL,
    /** Report an undefined result. */
    MISSING,
    /** Treat the absence of losses as 100, even when gains are zero. */
    UPPER,
}

internal fun relative(up: Double, down: Double, flat: FlatWindow): Double? = when {
    up + down > 0.0 -> 100.0 * up / (up + down)
    flat == FlatWindow.NEUTRAL -> 50.0
    flat == FlatWindow.UPPER -> 100.0
    else -> null
}

/** Wilder relative strength index. A length of 14 requires 15 prices for the first output. */
public fun rsi(period: Int = 14, flat: FlatWindow = FlatWindow.NEUTRAL): Scalar = indicator {
    val delta = change()
    val gains = rma(period)
    val losses = rma(period)
    Evaluation { x, c ->
        delta.step(x, c)?.let { d ->
            val g = gains.step(max(0.0, d), c)
            val l = losses.step(max(0.0, -d), c)
            if (g == null || l == null) null else relative(g, l, flat)
        }
    }
}

/** Chande momentum oscillator on rolling sums. Flat periods return zero. */
public fun cmo(period: Int = 14): Scalar = indicator {
    val delta = change()
    val gains = sum(period)
    val losses = sum(period)
    Evaluation { x, c ->
        delta.step(x, c)?.let { d ->
            val g = gains.step(max(0.0, d), c)
            val l = losses.step(max(0.0, -d), c)
            when {
                g == null || l == null -> null
                g + l <= 0.0 -> 0.0
                else -> (g - l) / (g + l) * 100
            }
        }
    }
}

/**
 * Oscillator with a signal line. The line can become available before the signal warms up.
 * @property line Primary oscillator.
 * @property signal Smoothed line or null during warm-up.
 */
public data class Oscillator(public val line: Double, public val signal: Double?) {
    /** Signed distance from the signal line. */
    public val histogram: Double? get() = signal?.let { line - it }
}

/** Moving average convergence/divergence. The fast, slow and signal filters share [seed]. */
public fun macd(
    fast: Int = 12, slow: Int = 26, signal: Int = 9, seed: Seed = Seed.AVERAGE,
): Indicator<Double, Oscillator> = movingDifference(fast, slow, signal, seed, false)

/** Percentage price oscillator. The slow average is the denominator. */
public fun ppo(
    fast: Int = 12, slow: Int = 26, signal: Int = 9, seed: Seed = Seed.AVERAGE,
): Indicator<Double, Oscillator> = movingDifference(fast, slow, signal, seed, true)

private fun movingDifference(
    fast: Int, slow: Int, signal: Int, seed: Seed, percent: Boolean,
): Indicator<Double, Oscillator> = indicator {
    require(fast < slow) { "Fast period must be shorter than slow period" }
    val a = ema(fast, seed)
    val b = ema(slow, seed)
    val s = ema(signal, seed)
    Evaluation { x, c ->
        val f = a.step(x, c)
        val l = b.step(x, c)
        if (f == null || l == null || (percent && l == 0.0)) null else {
            val value = if (percent) 100 * (f - l) / l else f - l
            Oscillator(value, s.step(value, c))
        }
    }
}

/** Rate of change of a triple-smoothed EMA, as a percentage. */
public fun trix(period: Int = 15): Scalar = ema(period).then(ema(period)).then(ema(period)).then(roc(1))

/** True strength index, computed as a double-smoothed change divided by a double-smoothed absolute change. */
public fun tsi(slow: Int = 25, fast: Int = 13): Scalar = indicator {
    val d = change()
    val numerator = ema(slow).then(ema(fast))
    val denominator = numerator.fresh()
    Evaluation { x, c ->
        d.step(x, c)?.let {
            val a = numerator.step(it, c)
            val b = denominator.step(abs(it), c)
            if (a == null || b == null) null else if (b == 0.0) 0.0 else 100 * a / b
        }
    }
}

/** Stochastic position in a scalar window. Returns 0 through 100, or 50 for a constant window. */
public fun stochastic(period: Int = 14): Scalar = indicator {
    val hi = highest(period)
    val lo = lowest(period)
    Evaluation { x, c -> position(x, hi.step(x, c), lo.step(x, c)) }
}

private fun position(x: Double, high: Double?, low: Double?): Double? = when {
    high == null || low == null -> null
    high == low -> 50.0
    else -> 100 * (x - low) / (high - low)
}

/** The location of the close in the current high-low range, expressed as percent. */
public fun stochasticK(period: Int = 14): Study<Double> = indicator {
    val hi = highest(period)
    val lo = lowest(period)
    Evaluation { b, c -> position(b.close, hi.step(b.high, c), lo.step(b.low, c)) }
}

private fun <T : Any> Indicator<T, Double>.oscillator(k: Int, d: Int): Indicator<T, Oscillator> = indicator {
    val a = then(sma(k))
    val s = sma(d)
    Evaluation { b, c -> a.step(b, c)?.let { Oscillator(it, s.step(it, c)) } }
}

/** Stochastic oscillator. The main and signal lines are smoothed with simple averages. */
public fun stoch(period: Int = 14, k: Int = 3, d: Int = 3): Study<Oscillator> =
    stochasticK(period).oscillator(k, d)

/** Stochastic RSI. Both outputs use the scale 0 through 100. */
public fun stochRsi(
    period: Int = 14, window: Int = 14, k: Int = 3, d: Int = 3,
): Indicator<Double, Oscillator> = rsi(period).then(stochastic(window)).oscillator(k, d)

/** Williams percent range on a scale of −100 through zero. */
public fun williamsR(period: Int = 14): Study<Double> = stochasticK(period).map { it - 100 }

/** Commodity channel index using [scale] times the mean absolute deviation. */
public fun cci(period: Int = 20, scale: Double = 0.015): Scalar = indicator {
    require(scale > 0 && scale.isFinite())
    val average = sma(period)
    val deviations = meanDeviation(period)
    Evaluation { x, c ->
        val m = average.step(x, c)
        val d = deviations.step(x, c)
        if (m == null || d == null) null else if (d == 0.0) 0.0 else (x - m) / (scale * d)
    }
}

/** Bill Williams' Awesome Oscillator using midpoint prices. */
public fun awesome(fast: Int = 5, slow: Int = 34): Study<Double> = indicator {
    require(fast < slow)
    val a = sma(fast)
    val b = sma(slow)
    Evaluation { bar, c ->
        val x = a.step(bar.hl2, c)
        val y = b.step(bar.hl2, c)
        if (x != null && y != null) x - y else null
    }
}

/** Balance of power. A zero-range bar contributes zero. */
public fun balanceOfPower(): Study<Double> = indicator {
    Evaluation { b, _ -> if (b.high == b.low) 0.0 else (b.close - b.open) / (b.high - b.low) }
}

/** Weighted moving average of the sum of long and short percentage changes. */
public fun coppock(long: Int = 14, short: Int = 11, smoothing: Int = 10): Scalar = indicator {
    require(short < long)
    val a = roc(short)
    val b = roc(long)
    val w = wma(smoothing)
    Evaluation { x, c ->
        val f = a.step(x, c)
        val s = b.step(x, c)
        if (f == null || s == null) null else w.step(f + s, c)
    }
}

/** Relative vigor index over the current window, with a symmetric four-point signal. */
public fun relativeVigor(period: Int = 10): Study<Oscillator> = indicator {
    fun weighted(): Scalar = indicator {
        val w = Window(3)
        Evaluation { x, c ->
            val y = if (w.full) (x + 2 * w[0] + 2 * w[1] + w[2]) / 6 else null
            if (c) w.add(x)
            y
        }
    }
    val n = weighted().then(sum(period))
    val d = n.fresh()
    val sig = weighted()
    Evaluation { b, c ->
        val a = n.step(b.close - b.open, c)
        val z = d.step(b.high - b.low, c)
        if (a == null || z == null) null else {
            val v = if (z == 0.0) 0.0 else a / z
            Oscillator(v, sig.step(v, c))
        }
    }
}

/** Ultimate oscillator using buying pressure and true range over three windows. */
public fun ultimate(fast: Int = 7, medium: Int = 14, slow: Int = 28): Study<Double> = indicator {
    require(fast < medium && medium < slow)
    val periods = listOf(fast, medium, slow)
    val bp = periods.map(::sum)
    val tr = periods.map(::sum)
    val prior = lag()
    Evaluation { bar, c ->
        prior.step(bar.close, c)?.let { prev ->
            val lo = min(prev, bar.low)
            val hi = max(prev, bar.high)
            var weighted = 0.0
            var ready = true
            for (i in periods.indices) {
                val n = bp[i].step(bar.close - lo, c)
                val d = tr[i].step(hi - lo, c)
                if (d == null || n == null) ready = false
                else weighted += (4 shr i) * (if (d == 0.0) 0.5 else n / d)
            }
            if (ready) 100 * weighted / 7 else null
        }
    }
}

/** Smoothed RSI using a running mean of changes rather than Wilder weighting. */
public fun cutlerRsi(period: Int = 14): Scalar = cmo(period).map { 50.0 + 0.5 * it }

/** Difference between the current price and its arithmetic moving average in percent. */
public fun disparity(period: Int = 14): Scalar = indicator {
    val avg = sma(period)
    Evaluation { x, c -> avg.step(x, c)?.takeIf { it != 0.0 }?.let { (x - it) / it * 100 } }
}
