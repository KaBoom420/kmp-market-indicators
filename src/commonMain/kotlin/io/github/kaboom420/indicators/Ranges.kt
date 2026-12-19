package io.github.kaboom420.indicators

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * True range, including gaps from the previous close. With [includeFirst] the first
 * observation uses high minus low. Otherwise it is unavailable until bar two.
 */
public fun trueRange(includeFirst: Boolean = true): Study<Double> = indicator {
    var previous: Double? = null
    Evaluation { b, c ->
        val old = previous
        if (c) previous = b.close
        if (old == null) (b.high - b.low).takeIf { includeFirst }
        else max(b.high, old) - min(b.low, old)
    }
}

/**
 * [Average True Range](https://www.tradingview.com/support/solutions/43000501823-average-true-range-atr/)
 * using Wilder smoothing initialized with the mean of [period] valid ranges.
 */
public fun atr(period: Int = 14, includeFirst: Boolean = true): Study<Double> =
    trueRange(includeFirst).then(rma(period))

/** Average true range as a percentage of the current close. Undefined at zero. */
public fun natr(period: Int = 14): Study<Double> = indicator {
    val volatility = atr(period)
    Evaluation { b, c -> volatility.step(b, c)?.takeIf { b.close != 0.0 }?.let { 100 * it / abs(b.close) } }
}

/**
 * Price envelope. [basis] need not lie halfway between the bands.
 * @property basis Reference line.
 * @property upper Top of the channel.
 * @property lower Bottom of the channel.
 */
public data class Bands(public val basis: Double, public val upper: Double, public val lower: Double) {
    /** Full width in input price units. */
    public val width: Double get() = upper - lower

    /** Fractional position between bands, including values outside the channel. */
    public fun location(price: Double): Double? = if (width > 0) (price - lower) / width else null

    /** Width relative to the absolute reference value. */
    public val relativeWidth: Double? get() = if (basis == 0.0) null else width / abs(basis)
}

internal fun symmetric(basis: Double, offset: Double): Bands = Bands(basis, basis + offset, basis - offset)

internal fun multiplier(value: Double): Double {
    require(value.isFinite() && value >= 0.0) { "Expected a finite nonnegative multiplier" }
    return value
}

/** Bollinger Bands. The default uses population standard deviation around the arithmetic mean. */
public fun bollinger(period: Int = 20, deviations: Double = 2.0, sample: Boolean = false): Indicator<Double, Bands> =
    indicator {
        require(!sample || period >= 2)
        val m = Moments(length(period))
        val scale = multiplier(deviations)
        Evaluation { x, c -> m.next(x, c, sample)?.let { (mean, sd) -> symmetric(mean, sd * scale) } }
    }

/** Bollinger bandwidth as a percentage of the absolute basis. */
public fun bandwidth(period: Int = 20, deviations: Double = 2.0): Scalar =
    bollinger(period, deviations).map { b -> b.relativeWidth?.let { it * 100 } }

/** Bollinger %B, where 0 is the lower band and 1 is the upper band. */
public fun percentB(period: Int = 20, deviations: Double = 2.0): Scalar = indicator {
    val bands = bollinger(period, deviations)
    Evaluation { x, c -> bands.step(x, c)?.location(x) }
}

/** Moving average envelope at [percent] percent above and below an SMA or EMA. */
public fun envelope(period: Int = 20, percent: Double = 2.5, exponential: Boolean = false): Indicator<Double, Bands> {
    val scale = multiplier(percent) / 100
    return (if (exponential) ema(period) else sma(period)).map { symmetric(it, abs(it) * scale) }
}

/** Donchian channel, including the current observation. Use a lag for breakout tests. */
public fun donchian(period: Int = 20): Study<Bands> = indicator {
    val h = highest(period)
    val l = lowest(period)
    Evaluation { b, c ->
        val high = h.step(b.high, c)
        val low = l.step(b.low, c)
        if (high == null || low == null) null else Bands((high + low) * 0.5, high, low)
    }
}

/** Modern Keltner channel, a closing-price EMA surrounded by [factor] Wilder ATRs. */
public fun keltner(period: Int = 20, factor: Double = 2.0, atrPeriod: Int = 10): Study<Bands> = indicator {
    val basis = ema(period)
    val width = atr(atrPeriod)
    val scale = multiplier(factor)
    Evaluation { b, c ->
        val m = basis.step(b.close, c)
        val a = width.step(b, c)
        if (m == null || a == null) null else symmetric(m, a * scale)
    }
}

/** Choppiness index. Undefined on a zero-width channel. */
public fun choppiness(period: Int = 14): Study<Double> = indicator {
    require(period > 1)
    val channel = donchian(period)
    val tr = trueRange().then(sum(period))
    val divider = 100.0 / ln(period.toDouble())
    Evaluation { b, c ->
        val width = channel.step(b, c)?.width
        val path = tr.step(b, c)
        if (path == null || width == null || width <= 0.0 || path <= 0.0) null else divider * ln(path / width)
    }
}

/** Range expansion as the percentage change in the EMA of high minus low. */
public fun chaikinVolatility(period: Int = 10, changePeriod: Int = 10): Study<Double> =
    ema(period).then(roc(changePeriod)).on { it.high - it.low }

/** Parkinson high/low volatility per bar, optionally annualized. Positive prices only. */
public fun parkinson(period: Int = 20, barsPerYear: Double = 1.0): Study<Double> = indicator {
    require(barsPerYear > 0 && barsPerYear.isFinite())
    val average = sma(period)
    val scale = barsPerYear / (4 * ln(2.0))
    Evaluation { b, c ->
        require(b.low > 0) { "Parkinson volatility requires positive prices" }
        val value = ln(b.high / b.low)
        average.step(value * value, c)?.let { sqrt(max(0.0, it) * scale) }
    }
}

/** Ulcer Index. RMS of rolling percentage drawdowns over a second window of [period] bars. */
public fun ulcer(period: Int = 14): Scalar = indicator {
    val high = highest(period)
    val average = sma(period)
    Evaluation { x, c ->
        require(x > 0) { "Ulcer Index requires positive values" }
        high.step(x, c)?.let { h ->
            val drawdown = 100 * (x / h - 1)
            average.step(drawdown * drawdown, c)?.let { sqrt(max(0.0, it)) }
        }
    }
}

/** Percentage change between a recent and a long rolling standard deviation. */
public fun volatilityRatio(fast: Int = 5, slow: Int = 20): Scalar = indicator {
    require(fast < slow)
    val quick = stdev(fast)
    val baseline = stdev(slow)
    Evaluation { x, c ->
        val a = quick.step(x, c)
        val b = baseline.step(x, c)
        if (a == null || b == null || b == 0.0) null else 100 * (a / b - 1)
    }
}
