package io.github.kaboom420.indicators

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Positive and negative directional indicators with a slower trend-strength line.
 * @property plus Positive directional movement as a percentage of smoothed true range.
 * @property minus Negative directional movement as a percentage of smoothed true range.
 * @property dx Absolute directional spread relative to total directional movement, in percent.
 * @property adx Average directional index, null until the second smoothing window fills.
 */
public data class Directional(
    public val plus: Double, public val minus: Double, public val dx: Double, public val adx: Double?,
)

/**
 * Wilder's directional movement index. The first directional change requires two bars.
 * The first ADX is available at zero-based index period + smoothing - 1.
 * [Calculation guide](https://chartschool.stockcharts.com/table-of-contents/technical-indicators-and-overlays/technical-indicators/average-directional-index-adx)
 */
public fun dmi(period: Int = 14, smoothing: Int = period): Study<Directional> = indicator {
    var prev: Bar? = null
    val gain = rma(period)
    val loss = rma(period)
    val tr = atr(period, includeFirst = false)
    val strength = rma(smoothing)
    Evaluation { b, c ->
        val old = prev
        if (c) prev = b
        val t = tr.step(b, c)
        if (old == null) return@Evaluation null
        val up = b.high - old.high
        val down = old.low - b.low
        val p = gain.step(if (up > down && up > 0) up else 0.0, c)
        val m = loss.step(if (down > up && down > 0) down else 0.0, c)
        if (t == null || p == null || m == null) return@Evaluation null
        val plus = if (t > 0) 100 * p / t else 0.0
        val minus = if (t > 0) 100 * m / t else 0.0
        val dx = if (plus + minus > 0) 100 * abs(plus - minus) / (plus + minus) else 0.0
        Directional(plus, minus, dx, strength.step(dx, c))
    }
}

/** Average directional index using [dmi]. */
public fun adx(period: Int = 14, smoothing: Int = period): Study<Double> = dmi(period, smoothing).map { it.adx }

/**
 * Paired directional lines.
 * @property up Positive line.
 * @property down Negative line.
 */
public data class Directions(public val up: Double, public val down: Double) {
    /** Difference of the positive and negative lines. */
    public val spread: Double get() = up - down
}

/** Aroon up/down measured from the newest high and low over [period] intervals (period + 1 bars). */
public fun aroon(period: Int = 25): Study<Directions> = indicator {
    require(period in 1 until 1_000_000)
    val h = highestBars(period + 1)
    val l = lowestBars(period + 1)
    Evaluation { b, c ->
        val hi = h.step(b.high, c)
        val lo = l.step(b.low, c)
        if (hi == null || lo == null) null else Directions(100 * (period - hi) / period, 100 * (period - lo) / period)
    }
}

/** Vortex indicator over [period] changes. Undefined when total true range is zero. */
public fun vortex(period: Int = 14): Study<Directions> = indicator {
    var prev: Bar? = null
    val up = sum(period)
    val down = sum(period)
    val tr = trueRange(false).then(sum(period))
    Evaluation { b, c ->
        val old = prev
        if (c) prev = b
        val t = tr.step(b, c)
        if (old == null) return@Evaluation null
        val p = up.step(abs(b.high - old.low), c)
        val n = down.step(abs(b.low - old.high), c)
        if (t == null || t <= 0 || p == null || n == null) null else Directions(p / t, n / t)
    }
}

/**
 * Direction and level of a trailing trend line.
 * @property price Current level.
 * @property rising True when the line tracks an uptrend.
 */
public data class Trend(public val price: Double, public val rising: Boolean)

/**
 * [Supertrend](https://www.tradingview.com/support/solutions/43000634738-supertrend/).
 * Starts on the upper band. The direction flips only on a strict closing-price break.
 */
public fun supertrend(period: Int = 10, factor: Double = 3.0): Study<Trend> = indicator {
    val width = atr(period)
    val scale = multiplier(factor)
    var prev: Double? = null
    var upper = 0.0
    var lower = 0.0
    var rising = false
    Evaluation { b, c ->
        val a = width.step(b, c) ?: return@Evaluation null
        val last = prev
        val hi = b.hl2 + a * scale
        val lo = b.hl2 - a * scale
        val u = if (last == null || last > upper) hi else min(hi, upper)
        val l = if (last == null || last < lower) lo else max(lo, lower)
        val up = last != null && if (rising) b.close >= l else b.close > u
        if (c) {
            prev = b.close
            upper = u
            lower = l
            rising = up
        }
        Trend(if (up) l else u, up)
    }
}

/** Long and short Chandelier Exit levels. [Directions.up] is the protective level for a long. */
public fun chandelier(period: Int = 22, factor: Double = 3.0, atrPeriod: Int = period): Study<Directions> = indicator {
    val channel = donchian(period)
    val width = atr(atrPeriod)
    val scale = multiplier(factor)
    Evaluation { b, c ->
        val range = channel.step(b, c)
        val a = width.step(b, c)
        if (range == null || a == null) null else Directions(range.upper - a * scale, range.lower + a * scale)
    }
}

/**
 * [Parabolic stop and reverse](https://chartschool.stockcharts.com/table-of-contents/technical-indicators-and-overlays/technical-overlays/parabolic-sar).
 * Starts on the second observation, using the direction of the first close change. Each
 * projected level is constrained by the last two completed highs or lows before testing a reversal.
 */
public fun parabolicSar(start: Double = 0.02, step: Double = 0.02, maximum: Double = 0.20): Study<Trend> = indicator {
    require(start > 0 && step > 0 && start <= maximum && maximum <= 1.0 && step.isFinite())
    var prev: Bar? = null
    var older: Bar? = null
    var level = 0.0
    var extreme = 0.0
    var factor = start
    var rising = false
    Evaluation { b, c ->
        val last = prev
        val before = older
        if (c) { older = last; prev = b }
        if (last == null) return@Evaluation null
        var up = if (before == null) b.close >= last.close else rising
        var ep = extreme
        var af = factor
        var sar: Double
        if (before == null) {
            sar = if (up) min(last.low, b.low) else max(last.high, b.high)
            ep = if (up) max(last.high, b.high) else min(last.low, b.low)
        } else {
            val projected = level + factor * (extreme - level)
            sar = if (up) minOf(projected, last.low, before.low) else maxOf(projected, last.high, before.high)
            if (if (up) b.low < sar else b.high > sar) {
                sar = if (up) max(extreme, b.high) else min(extreme, b.low)
                up = !up
                ep = if (up) b.high else b.low
                af = start
            } else if (if (up) b.high > ep else b.low < ep) {
                ep = if (up) b.high else b.low
                af = min(maximum, af + step)
            }
        }
        if (c) { rising = up; level = sar; extreme = ep; factor = af }
        Trend(sar, up)
    }
}
