package io.github.kaboom420.indicators

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Description of candle geometry, independent of preceding trend or predictive interpretation.
 * @property body Absolute distance between open and close.
 * @property upper Top shadow length.
 * @property lower Bottom shadow length.
 * @property range Distance between high and low.
 * @property direction Sign of the close minus open, zero for an exact doji.
 */
public data class Geometry(
    public val body: Double,
    public val upper: Double,
    public val lower: Double,
    public val range: Double,
    public val direction: Int,
) {
    /** Body fraction of the full range. A flat bar scores zero. */
    public val bodyFraction: Double get() = if (range == 0.0) 0.0 else body / range
}

/** Compute absolute candle dimensions. */
public fun Bar.geometry(): Geometry = Geometry(
    abs(close - open), high - max(open, close), min(open, close) - low, high - low,
    when { close > open -> 1; close < open -> -1; else -> 0 },
)

/**
 * Mechanical candle classifications. Signals use body comparisons, without an assumed trend.
 * @property doji Small real body relative to a nonzero range.
 * @property hammer Short upper shadow and a lower shadow at least twice the body size.
 * @property invertedHammer Short lower shadow and a long upper shadow.
 * @property engulfing Signed body engulfing, +1 bullish and -1 bearish.
 * @property harami Signed body containment with opposite directions.
 * @property inside Current high and low are strictly within the preceding range.
 * @property outside Current high and low strictly enclose the preceding range.
 * @property marubozu Signed near-full-body candle with at most 5 percent total shadow.
 */
public data class CandlePatterns(
    public val doji: Boolean, public val hammer: Boolean, public val invertedHammer: Boolean,
    public val engulfing: Int, public val harami: Int, public val inside: Boolean, public val outside: Boolean,
    public val marubozu: Int,
)

/** Classify the current candle and its relation to the previous candle. */
public fun candlePatterns(dojiFraction: Double = 0.10): Study<CandlePatterns> = indicator {
    require(dojiFraction in 0.0..1.0)
    var previous: Bar? = null
    Evaluation { b, c ->
        val old = previous
        if (c) previous = b
        val g = b.geometry()
        val opposite = old != null && old.geometry().direction * g.direction == -1
        val covering = opposite && max(b.close, b.open) >= max(old.close, old.open) &&
            min(b.close, b.open) <= min(old.close, old.open) && g.body > abs(old.close - old.open)
        val inner = opposite && max(b.close, b.open) < max(old.close, old.open) &&
            min(b.close, b.open) > min(old.close, old.open)
        CandlePatterns(
            g.range > 0 && g.bodyFraction <= dojiFraction,
            g.body > 0 && g.upper <= g.body * 0.5 && g.lower >= 2 * g.body,
            g.body > 0 && g.lower <= g.body * 0.5 && g.upper >= 2 * g.body,
            if (covering) g.direction else 0,
            if (inner) g.direction else 0,
            old != null && b.high < old.high && b.low > old.low,
            old != null && b.high > old.high && b.low < old.low,
            if (g.bodyFraction >= 0.95) g.direction else 0,
        )
    }
}
