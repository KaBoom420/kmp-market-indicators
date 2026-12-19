package io.github.kaboom420.indicators

import kotlin.math.max
import kotlin.math.min

/**
 * Direction of a crossing. Equal observations alone never emit a crossing.
 */
public enum class Crossing {
    /** First series moved strictly above the second from below or equal. */
    ABOVE,
    /** First series moved strictly below the second from above or equal. */
    BELOW,
    /** No new strict crossing. */
    NONE,
}

/** Compare consecutive aligned pairs. The first pair has no previous comparison and returns null. */
public fun crossing(): Indicator<Pair<Double, Double>, Crossing> = indicator {
    var old: Int? = null
    Evaluation { (a, b), c ->
        require(a.isFinite() && b.isFinite())
        val prior = old
        val now = when { a < b -> -1; a > b -> 1; else -> 0 }
        if (c) old = now
        when {
            prior == null -> null
            prior <= 0 && now > 0 -> Crossing.ABOVE
            prior >= 0 && now < 0 -> Crossing.BELOW
            else -> Crossing.NONE
        }
    }
}

/** Upward crossing of a fixed level. */
public fun crossover(level: Double): Indicator<Double, Boolean> {
    require(level.isFinite())
    return crossing().on<Double> { it to level }.map { it == Crossing.ABOVE }
}

/** Downward crossing of a fixed level. */
public fun crossunder(level: Double): Indicator<Double, Boolean> {
    require(level.isFinite())
    return crossing().on<Double> { it to level }.map { it == Crossing.BELOW }
}

/** Elapsed bars since the last true observation, including zero on the event bar. */
public fun barsSince(): Indicator<Boolean, Long> = indicator {
    var age: Long? = null
    Evaluation { condition, c ->
        val next = if (condition) 0L else age?.plus(1)
        if (c) age = next
        next
    }
}

/** Return the selected value at the [occurrence]-th most recent true condition (zero-based). */
public fun valueWhen(occurrence: Int = 0): Indicator<Pair<Boolean, Double>, Double> = indicator {
    require(occurrence in 0 until 1_000_000)
    val values = Window(occurrence + 1)
    Evaluation { (condition, x), c ->
        require(x.isFinite())
        val index = occurrence - if (condition) 1 else 0
        val result = when {
            index == -1 -> x
            index < values.size -> values[index]
            else -> null
        }
        if (condition && c) values.add(x)
        result
    }
}

/** A new high compared to all of the preceding [period] values. */
public fun rising(period: Int = 1): Indicator<Double, Boolean> = indicator {
    val h = highest(period)
    Evaluation { x, c ->
        val prev = h.last
        h.step(x, c)
        prev?.let { x > it }
    }
}

/** A new low compared to all of the preceding [period] values. */
public fun falling(period: Int = 1): Indicator<Double, Boolean> = indicator {
    val l = lowest(period)
    Evaluation { x, c ->
        val prev = l.last
        l.step(x, c)
        prev?.let { x < it }
    }
}

/**
 * A pivot high emitted only on the confirming bar, [right] observations after the candidate.
 * Tied extrema are resolved in favor of the newest value.
 */
public fun pivotHigh(left: Int = 2, right: Int = 2): Scalar = pivot(left, right, true)

/** Confirmed pivot low with the same timing and tie policy as [pivotHigh]. */
public fun pivotLow(left: Int = 2, right: Int = 2): Scalar = pivot(left, right, false)

private fun pivot(left: Int, right: Int, high: Boolean): Scalar = indicator {
    require(left >= 0 && right >= 0 && left.toLong() + right in 1 until 1_000_000L)
    val period = left + right + 1
    val extreme = Extreme(period, high)
    val back = if (right == 0) null else lag(right)
    Evaluation { x, c ->
        val value = if (back == null) x else back.step(x, c)
        val age = extreme.update(x, c, age = true)
        value.takeIf { age == right.toDouble() }
    }
}

/**
 * Standard Ichimoku calculations without any future reads.
 * @property conversion Midrange of the short period.
 * @property base Midrange of the medium period.
 * @property leadingA Mean of conversion and base, computed now.
 * @property leadingB Midrange of the longest period, computed now.
 * @property cloudTop Top of the cloud visible today, calculated [displacement] − 1 bars ago.
 * @property cloudBottom Bottom of today's cloud.
 * @property displacement Displacement setting. As in the TradingView built-in, the current bar counts
 *   as the first one, so the leading spans are plotted [displacement] − 1 bars ahead.
 */
public data class Ichimoku(
    public val conversion: Double?,
    public val base: Double?,
    public val leadingA: Double?,
    public val leadingB: Double?,
    public val cloudTop: Double?,
    public val cloudBottom: Double?,
    public val displacement: Int,
)

/**
 * Ichimoku cloud. Raw leading spans belong at index i + [displacement] − 1, which matches the
 * TradingView built-in for the same settings. Zero and one both leave the spans unshifted. The lagging line
 * is the current close plotted back in time and is deliberately omitted from historical inputs.
 */
public fun ichimoku(short: Int = 9, medium: Int = 26, long: Int = 52, displacement: Int = 26): Study<Ichimoku> =
    indicator {
        require(short <= medium && medium <= long && displacement >= 0)
        val quick = donchian(short)
        val basis = donchian(medium)
        val slow = donchian(long)
        val a = if (displacement > 1) lag(displacement - 1) else null
        val b = a?.fresh()
        Evaluation { bar, c ->
            val t = quick.step(bar, c)?.basis
            val k = basis.step(bar, c)?.basis
            val first = if (t != null && k != null) (t + k) * 0.5 else null
            val second = slow.step(bar, c)?.basis
            val x = if (a == null || first == null) first else a.step(first, c)
            val y = if (b == null || second == null) second else b.step(second, c)
            val top = if (x != null && y != null) max(x, y) else null
            val bottom = if (x != null && y != null) min(x, y) else null
            if (t == null) null else Ichimoku(t, k, first, second, top, bottom, displacement)
        }
    }

/**
 * Classic pivot points based on the previous completed session only.
 * @property pivot Previous typical price.
 * @property r1 First resistance.
 * @property r2 Second resistance.
 * @property r3 Third resistance.
 * @property s1 First support.
 * @property s2 Second support.
 * @property s3 Third support.
 */
public data class Pivots(
    public val pivot: Double,
    public val r1: Double,
    public val r2: Double,
    public val r3: Double,
    public val s1: Double,
    public val s2: Double,
    public val s3: Double,
)

/** Classic floor levels from a completed [bar]. */
public fun classicPivots(bar: Bar): Pivots {
    val p = bar.hlc3
    val range = bar.high - bar.low
    return Pivots(
        p, 2 * p - bar.low, p + range, bar.high + 2 * (p - bar.low),
        2 * p - bar.high, p - range, bar.low - 2 * (bar.high - p),
    )
}

/** Keep previous-session pivot points constant throughout the next session. */
public fun sessionPivots(session: (Bar) -> Long = { sessionId(it.time) }): Study<Pivots> = indicator {
    var prior: Bar? = null
    var previousId: Long? = null
    var levels: Pivots? = null
    Evaluation { b, c ->
        val id = session(b)
        val old = prior
        val same = id == previousId
        val pivots = if (same) levels else old?.let(::classicPivots)
        if (c) {
            prior = if (old == null || !same) b else old.combine(b)
            previousId = id
            levels = pivots
        }
        pivots
    }
}
