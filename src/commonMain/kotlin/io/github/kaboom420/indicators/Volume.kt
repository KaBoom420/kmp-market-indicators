package io.github.kaboom420.indicators

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Select a price for volume weighting. [TRADED] requires turnover on every positive-volume bar.
 * A typical-price proxy may differ materially from trade-by-trade VWAP.
 */
public enum class VolumePrice {
    /** Use (H + L + C) / 3. */
    TYPICAL,
    /** Use the closing price. */
    CLOSE,
    /** Use the value of all trades in quote currency divided by their base volume. */
    TRADED;

    internal fun value(bar: Bar): Double = when (this) {
        TYPICAL -> bar.hlc3
        CLOSE -> bar.close
        TRADED -> if (bar.volume == 0.0) bar.close else requireNotNull(bar.turnover) {
            "Exact VWAP requires turnover"
        } / bar.volume
    }
}

/** Fixed-length session identifier, anchored at [offsetMillis] since the Unix epoch. */
public fun sessionId(time: Long, lengthMillis: Long = 86_400_000L, offsetMillis: Long = 0L): Long {
    require(lengthMillis > 0)
    val day = time.floorDiv(lengthMillis)
    val offset = offsetMillis.mod(lengthMillis)
    return if (time.mod(lengthMillis) < offset) day - 1 else day
}

/**
 * Volume-weighted mean and population deviation of the selected bar prices.
 * @property value Weighted mean.
 * @property deviation Dispersion of the bar prices, not intrabar trade prices.
 * @property volume Sum of nonnegative weights in the current session.
 */
public data class WeightedPrice(public val value: Double, public val deviation: Double, public val volume: Double) {
    /** Build a symmetric envelope using [factor] weighted standard deviations. */
    public fun bands(factor: Double = 1.0): Bands = symmetric(value, multiplier(factor) * deviation)
}

/**
 * Session VWAP with a weighted, online population deviation. The default is UTC calendar days.
 * A null [session] result excludes a bar and breaks the accumulation. Supply a calendar-aware
 * session selector for overnight, holiday or daylight-saving changes. Empty sessions return null.
 */
public fun weightedPrice(
    price: VolumePrice = VolumePrice.TYPICAL,
    session: (Bar) -> Long? = { sessionId(it.time) },
): Study<WeightedPrice> = indicator {
    var key: Long? = null
    var weight = 0.0
    var mean = 0.0
    var m2 = 0.0
    Evaluation { b, c ->
        val id = session(b)
        val fresh = id == null || id != key
        var w = if (fresh) 0.0 else weight
        var avg = if (fresh) 0.0 else mean
        var variance = if (fresh) 0.0 else m2
        if (id != null && b.volume > 0.0) {
            val x = price.value(b)
            val delta = x - avg
            w += b.volume
            avg += delta * (b.volume / w)
            variance += b.volume * delta * (x - avg)
        }
        if (c) { key = id; weight = w; mean = avg; m2 = variance }
        if (w == 0.0) null else WeightedPrice(avg, sqrt(max(0.0, variance / w)), w)
    }
}

/** Session volume-weighted average price. Resets on UTC day changes by default. */
public fun vwap(
    price: VolumePrice = VolumePrice.TYPICAL,
    session: (Bar) -> Long? = { sessionId(it.time) },
): Study<Double> = weightedPrice(price, session).map(WeightedPrice::value)

/** VWAP from the first bar starting at or after [anchorTime] (UTC epoch milliseconds). */
public fun anchoredVwap(anchorTime: Long, price: VolumePrice = VolumePrice.TYPICAL): Study<Double> =
    vwap(price) { if (it.time >= anchorTime) 0L else null }

/** Rolling weighted mean. A full window with zero traded volume has no defined mean. */
public fun vwma(period: Int = 20, price: VolumePrice = VolumePrice.CLOSE): Study<Double> = indicator {
    val total = sum(period)
    val weights = sum(period)
    Evaluation { b, c ->
        val amount = total.step(price.value(b) * b.volume, c)
        val volume = weights.step(b.volume, c)
        if (amount == null || volume == null || volume <= 0.0) null else amount / volume
    }
}

/** On-balance volume, initialized to [initial] on the first observation. */
public fun obv(initial: Double = 0.0): Study<Double> = indicator {
    require(initial.isFinite())
    var prior: Double? = null
    var total = initial
    Evaluation { b, c ->
        val p = prior ?: b.close
        val next = total + when {
            b.close > p -> b.volume
            b.close < p -> -b.volume
            else -> 0.0
        }
        if (c) { prior = b.close; total = next }
        next
    }
}

/** Money flow volume. Flat high/low contributes zero. */
public fun moneyFlowVolume(): Study<Double> = indicator {
    Evaluation { b, _ ->
        val width = b.high - b.low
        if (width > 0.0) b.volume * ((b.close - b.low) - (b.high - b.close)) / width else 0.0
    }
}

/** Accumulation/distribution line from signed close-location volume. */
public fun accumulationDistribution(): Study<Double> = moneyFlowVolume().then(cumulative())

/** Chaikin oscillator, the difference between two EMAs of the accumulation/distribution line. */
public fun chaikinOscillator(fast: Int = 3, slow: Int = 10): Study<Double> =
    accumulationDistribution().then(macd(fast, slow, 1)).map(Oscillator::line)

/** Chaikin money flow. Zero volume across the entire window produces null. */
public fun cmf(period: Int = 20): Study<Double> = indicator {
    val signed = moneyFlowVolume().then(sum(period))
    val total = sum(period)
    Evaluation { b, c ->
        val flow = signed.step(b, c)
        val volume = total.step(b.volume, c)
        if (flow == null || volume == null || volume <= 0.0) null else flow / volume
    }
}

/**
 * [Money Flow Index](https://chartschool.stockcharts.com/table-of-contents/technical-indicators-and-overlays/technical-indicators/money-flow-index-mfi).
 * Measures positive and negative typical-price changes weighted by traded value.
 */
public fun mfi(period: Int = 14, flat: FlatWindow = FlatWindow.NEUTRAL): Study<Double> = indicator {
    var prior: Double? = null
    val gain = sum(period)
    val loss = sum(period)
    Evaluation { b, c ->
        val x = b.hlc3
        require(x >= 0.0) { "MFI requires a nonnegative typical price" }
        val p = prior
        if (c) prior = x
        if (p == null) return@Evaluation null
        val g = gain.step(if (x > p) x * b.volume else 0.0, c)
        val l = loss.step(if (x < p) x * b.volume else 0.0, c)
        if (g != null && l != null) relative(max(0.0, g), max(0.0, l), flat) else null
    }
}

/** Price-volume trend. A zero previous close leaves the running value unchanged. */
public fun pvt(): Study<Double> = indicator {
    var p = 0.0
    var total = 0.0
    Evaluation { b, c ->
        val next = if (p == 0.0) total else total + (b.close - p) / p * b.volume
        if (c) { total = next; p = b.close }
        next
    }
}

/** Elder's force index, an EMA of the close change times current volume. */
public fun forceIndex(period: Int = 13): Study<Double> = indicator {
    val delta = change()
    val smooth = ema(period)
    Evaluation { b, c -> delta.step(b.close, c)?.let { smooth.step(it * b.volume, c) } }
}

/** Ease of movement. Uses zero on inactive bars. Change [scale] to match instrument units. */
public fun easeOfMovement(period: Int = 14, scale: Double = 100_000_000.0): Study<Double> = indicator {
    require(scale.isFinite() && scale > 0.0)
    val delta = change()
    val smooth = sma(period)
    Evaluation { b, c ->
        delta.step(b.hl2, c)?.let {
            smooth.step(if (b.volume == 0.0) 0.0 else it * (b.high - b.low) * scale / b.volume, c)
        }
    }
}

/** Percentage volume oscillator with an EMA signal. */
public fun volumeOscillator(fast: Int = 12, slow: Int = 26, signal: Int = 9): Study<Oscillator> =
    ppo(fast, slow, signal).on(Bar::volume)

/** Current volume divided by its same-window arithmetic mean. Undefined if the mean is zero. */
public fun relativeVolume(period: Int = 20): Study<Double> = indicator {
    val avg = sma(period)
    Evaluation { b, c -> avg.step(b.volume, c)?.takeIf { it > 0 }?.let { b.volume / it } }
}

/** Negative volume index, updated only when volume declines. */
public fun nvi(initial: Double = 1000.0): Study<Double> = volumeIndex(initial, false)

/** Positive volume index, updated only when volume rises. */
public fun pvi(initial: Double = 1000.0): Study<Double> = volumeIndex(initial, true)

private fun volumeIndex(initial: Double, positive: Boolean): Study<Double> = indicator {
    require(initial.isFinite())
    var value = initial
    var last: Bar? = null
    Evaluation { b, c ->
        val old = last
        val ready = old != null && abs(old.close) > 0 && if (positive) b.volume > old.volume else b.volume < old.volume
        val result = if (ready) value * b.close / old.close else value
        if (c) { value = result; last = b }
        result
    }
}

/** Taker buy volume minus taker sell volume. Missing aggressor data is never inferred from candles. */
public fun volumeDelta(): Study<Double> = indicator {
    Evaluation { b, _ -> b.buyVolume?.let { 2 * it - b.volume } }
}

/**
 * Sum of observed buy/sell differences per session. A missing observation invalidates the
 * session until the next reset, avoiding a misleading partial total after a data gap.
 * Sessions reset on UTC day changes by default, as for [vwap]. Return a constant key for one
 * running total over the whole history.
 */
public fun cvd(session: (Bar) -> Long = { sessionId(it.time) }): Study<Double> = indicator {
    var key: Long? = null
    var running: Double? = 0.0
    Evaluation { b, c ->
        val id = session(b)
        val base = if (key == id) running else 0.0
        val buy = b.buyVolume
        val result = if (buy == null || base == null) null else base + (2 * buy - b.volume)
        if (c) { key = id; running = result }
        result
    }
}
