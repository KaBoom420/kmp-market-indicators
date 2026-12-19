package io.github.kaboom420.indicators

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/** Initial value convention for recursive filters. */
public enum class Seed {
    /** Use the first observation. There is no initial gap. */
    FIRST,
    /** Wait for a complete window and initialize with its arithmetic mean. */
    AVERAGE,
}

/** Rolling total over the most recent [period] observations. */
public fun sum(period: Int): Scalar = indicator {
    val total = Rolling(period)
    Evaluation(total::next)
}

/** Arithmetic moving average. The first result is at zero-based index period minus one. */
public fun sma(period: Int): Scalar = sum(period).map { it / period }

/** An exponentially weighted average with an explicit initial window and [alpha] in (0, 1]. */
public fun smooth(period: Int, alpha: Double, seed: Seed = Seed.AVERAGE): Scalar = indicator {
    length(period)
    require(alpha > 0 && alpha <= 1)
    var observations = 0
    var acc = 0.0
    var initialized = false
    Evaluation { x, commit ->
        val ready = initialized || seed == Seed.FIRST || observations + 1 == period
        val value = when {
            initialized -> acc + alpha * (x - acc)
            seed == Seed.FIRST -> x
            else -> acc + (x - acc) / (observations + 1)
        }
        if (commit) {
            acc = value
            if (!initialized) observations++
            initialized = ready
        }
        value.takeIf { ready }
    }
}

/** Exponential moving average with weight 2 / (period + 1). */
public fun ema(period: Int, seed: Seed = Seed.AVERAGE): Scalar = smooth(period, 2.0 / (length(period) + 1), seed)

/** Wilder's moving average, also called RMA or SMMA. */
public fun rma(period: Int): Scalar = smooth(period, 1.0 / length(period))

/** Linearly weighted moving average with the largest weight on the latest observation. */
public fun wma(period: Int): Scalar = indicator {
    val window = Window(period)
    val weight = period.toDouble() * (period + 1) / 2
    var total = 0.0
    var weighted = 0.0
    var anchor = 0.0
    var elapsed = 0
    val refresh = max(256, period)
    Evaluation { x, commit ->
        val ready = window.ready
        val base = if (window.size == 0) x else anchor
        val price = x - base
        val y = if (window.full) weighted - total + price * period else weighted + price * (window.size + 1)
        if (commit) {
            anchor = base
            total += price - if (window.full) window.expired - base else 0.0
            weighted = y
            window.add(x)
            // Bound accumulated rounding error in long replays at amortized constant cost.
            if (++elapsed == refresh) {
                anchor = x
                total = 0.0
                weighted = 0.0
                for (i in 0 until window.size) {
                    val v = window[i] - x
                    total += v
                    weighted += (window.size - i) * v
                }
                elapsed = 0
            }
        }
        (base + y / weight).takeIf { ready }
    }
}

/** Double exponential average, 2 × EMA − EMA(EMA). */
public fun dema(period: Int, seed: Seed = Seed.AVERAGE): Scalar = indicator {
    val e1 = ema(period, seed)
    val e2 = e1.fresh()
    Evaluation { x, commit ->
        e1.step(x, commit)?.let { a -> e2.step(a, commit)?.let { 2 * a - it } }
    }
}

/** Triple exponential moving average with three sequential EMA warm-ups. */
public fun tema(period: Int, seed: Seed = Seed.AVERAGE): Scalar = indicator {
    val e1 = ema(period, seed)
    val e2 = e1.fresh()
    val e3 = e1.fresh()
    Evaluation { x, commit ->
        val a = e1.step(x, commit)
        val b = a?.let { e2.step(it, commit) }
        if (a == null || b == null) null else e3.step(b, commit)?.let { 3 * (a - b) + it }
    }
}

/** Triangular moving average. The two centered SMA lengths span exactly [period] bars. */
public fun trima(period: Int): Scalar {
    length(period)
    return sma((period + 1) / 2).then(sma(period / 2 + 1))
}

/** Hull moving average. Both the half-length and square-root windows round down, with a minimum of one. */
public fun hma(period: Int): Scalar = indicator {
    val slow = wma(period)
    val fast = wma(max(1, period / 2))
    val out = wma(max(1, floor(sqrt(period.toDouble())).toInt()))
    Evaluation { x, commit ->
        val a = fast.step(x, commit)
        val b = slow.step(x, commit)
        if (a == null || b == null) null else out.step(2 * a - b, commit)
    }
}

/** Fixed lag in observations, including zero for an identity transform. */
public fun lag(period: Int = 1): Scalar = indicator {
    require(period in 0..1_000_000)
    val w = Window(max(1, period))
    Evaluation { x, commit ->
        val value = if (period == 0) x else w.expired.takeIf { w.full }
        if (commit && period > 0) w.add(x)
        value
    }
}

/** A zero-lag EMA using the price plus the change over floor((period − 1) / 2) bars. */
public fun zlema(period: Int): Scalar = indicator {
    val e = ema(period)
    val old = lag((period - 1) / 2)
    Evaluation { x, commit -> old.step(x, commit)?.let { e.step(2 * x - it, commit) } }
}

/** Arnaud Legoux moving average with a fractional Gaussian center and oldest index zero. */
public fun alma(period: Int, offset: Double = 0.85, sigma: Double = 6.0): Scalar = indicator {
    require(offset in 0.0..1.0 && sigma > 0.0 && sigma.isFinite())
    val w = Window(period)
    val center = offset * (period - 1)
    val size = period / sigma
    val weights = DoubleArray(period) {
        val d = (period - 1 - it - center) / size
        exp(-0.5 * d * d)
    }
    val total = weights.sum()
    require(total > 0) { "Degenerate Gaussian" }
    Evaluation { x, commit ->
        val ready = w.ready
        var y = x * weights[0]
        if (ready) for (i in 1 until period) y += weights[i] * w[i - 1]
        if (commit) w.add(x)
        (y / total).takeIf { ready }
    }
}

/** Kaufman's efficiency ratio. Flat windows have zero directional efficiency. */
public fun efficiency(period: Int = 10): Scalar = indicator {
    val previous = lag()
    val past = lag(period)
    val travel = sum(period)
    Evaluation { x, c ->
        val first = past.step(x, c)
        val distance = previous.step(x, c)?.let { travel.step(abs(x - it), c) }
        if (first == null || distance == null) null
        else if (distance <= 0.0) 0.0 else (abs(x - first) / distance).coerceIn(0.0, 1.0)
    }
}

/** Kaufman adaptive moving average. The first update uses the preceding price as its seed. */
public fun kama(period: Int = 10, fast: Int = 2, slow: Int = 30): Scalar = indicator {
    require(length(fast) < length(slow))
    val er = efficiency(period)
    val a = 2.0 / (fast + 1)
    val b = 2.0 / (slow + 1)
    var last = 0.0
    Evaluation { x, c ->
        val ratio = er.step(x, c)
        val factor = (ratio ?: 0.0) * (a - b) + b
        val next = if (ratio == null) x else last + factor * factor * (x - last)
        if (c) last = next
        next.takeIf { ratio != null }
    }
}

/** Tilson T3 using six EMAs and volume factor [factor]. */
public fun t3(period: Int = 5, factor: Double = 0.7): Scalar = indicator {
    require(factor in 0.0..1.0)
    val filters = List(6) { ema(period) }
    val v = factor
    val a = -v * v * v
    val b = 3 * v * v - 3 * a
    val d = (1 + v) * (1 + v) * (1 + v)
    val cc = 1 - a - b - d
    Evaluation { x, commit ->
        var y = x
        var result = 0.0
        for (i in filters.indices) {
            y = filters[i].step(y, commit) ?: return@Evaluation null
            result += when (i) {
                2 -> d * y
                3 -> cc * y
                4 -> b * y
                5 -> a * y
                else -> 0.0
            }
        }
        result
    }
}

/** Running average over every observation since reset, using a stable incremental update. */
public fun cumulativeMean(): Scalar = indicator {
    var count = 0L
    var previous = 0.0
    Evaluation { x, c ->
        val mean = previous + (x - previous) / (count + 1)
        if (c) { previous = mean; count++ }
        mean
    }
}

/** Running total since the last reset. */
public fun cumulative(): Scalar = indicator {
    var total = 0.0
    Evaluation { x, c -> (total + x).also { if (c) total = it } }
}
