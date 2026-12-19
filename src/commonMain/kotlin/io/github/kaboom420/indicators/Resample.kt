package io.github.kaboom420.indicators

import kotlin.math.max
import kotlin.math.min

/**
 * Combine two chronological bars. Optional totals survive only if both contributors have data.
 * The result uses the first opening time and the last close.
 */
public fun Bar.combine(next: Bar): Bar {
    require(time < next.time) { "Bars must be in increasing order" }
    return Bar(
        time, open, max(high, next.high), min(low, next.low), next.close, volume + next.volume,
        turnover?.let { first -> next.turnover?.plus(first) },
        buyVolume?.let { first -> next.buyVolume?.plus(first) },
    )
}

/**
 * Combine completed base bars into fixed-duration UTC intervals. Never emits partial periods.
 * Uses strict continuity and alignment so an outage cannot silently produce a smaller bar.
 * The first source bar must begin on a target boundary. No future source values are used.
 *
 * @param baseMillis Length of each input in milliseconds.
 * @param targetMillis Length of each output in milliseconds, an integral multiple of [baseMillis].
 * @param offsetMillis Start offset for interval alignment.
 */
public fun resample(baseMillis: Long, targetMillis: Long, offsetMillis: Long = 0L): Study<Bar> = indicator {
    require(baseMillis > 0 && targetMillis >= baseMillis && targetMillis % baseMillis == 0L)
    val ratio = targetMillis / baseMillis
    var part: Bar? = null
    var count = 0L
    var previous: Long? = null
    Evaluation { b, c ->
        val prior = previous
        require(prior == null || (b.time > prior && b.time - prior == baseMillis)) { "Gap or duplicate input" }
        require(count > 0 || b.time.mod(targetMillis) == offsetMillis.mod(targetMillis)) { "Unaligned start" }
        val value = part?.combine(b) ?: b
        val complete = count + 1 == ratio
        if (c) {
            count = if (complete) 0 else count + 1
            part = if (complete) null else value
            previous = b.time
        }
        if (complete) value else null
    }
}

/** Heikin-Ashi candles initialized with (open + close) / 2. Synthetic prices are for display. */
public fun heikinAshi(): Study<Bar> = indicator {
    var prior: Bar? = null
    Evaluation { b, c ->
        val open = prior?.let { (it.open + it.close) / 2 } ?: ((b.open + b.close) / 2)
        val close = b.ohlc4
        val next = Bar(b.time, open, max(b.high, open), min(b.low, open), close, b.volume)
        if (c) prior = next
        next
    }
}

/** Apply [formula] to two synchronized, independently owned indicators. */
public fun <I : Any, A : Any, B : Any, O : Any> Indicator<I, A>.zip(
    other: Indicator<I, B>,
    formula: (A, B) -> O?,
): Indicator<I, O> = indicator {
    val one = fresh()
    val two = other.fresh()
    Evaluation { x, commit ->
        val a = one.step(x, commit)
        val b = two.step(x, commit)
        if (a != null && b != null) formula(a, b) else null
    }
}
