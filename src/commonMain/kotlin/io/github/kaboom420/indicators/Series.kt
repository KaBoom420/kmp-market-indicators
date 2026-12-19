package io.github.kaboom420.indicators

/** A single step of an indicator. When `commit` is false, this function must leave its state unchanged. */
public fun interface Evaluation<I : Any, O : Any> {
    /** Return the output at [input], or null during warm-up or for an undefined value. */
    public fun evaluate(input: I, commit: Boolean): O?
}

/**
 * A single-owner streaming calculation. Null represents an unavailable result, never a zero.
 * [preview] can be called repeatedly with replacements of an unfinished observation.
 * [push] commits exactly one observation. Maintain a separate instance per series.
 * The caller supplies the observation order. Use [CandleStream] to enforce time ordering.
 */
public class Indicator<I : Any, O : Any> internal constructor(private val factory: () -> Evaluation<I, O>) {
    private var engine: Evaluation<I, O> = factory()

    /** Number of committed inputs, including warm-up. */
    public var count: Long = 0
        private set

    /** Last committed result, unaffected by [preview]. */
    public var last: O? = null
        private set

    internal fun step(value: I, commit: Boolean): O? {
        require(value !is Double || value.isFinite()) { "Use finite observations" }
        val result = engine.evaluate(value, commit)
        if (commit) {
            count++
            last = result
        }
        return result
    }

    /** Evaluate one unfinished observation without modifying committed history. */
    public fun preview(value: I): O? = step(value, false)

    /** Consume a completed observation and return its result. */
    public fun push(value: I): O? = step(value, true)

    /** Start over with identical parameters and no observations. */
    public fun reset() {
        engine = factory()
        count = 0
        last = null
    }

    /** Independent calculation with identical parameters and empty history. */
    public fun fresh(): Indicator<I, O> = Indicator(factory)

    /** Return one result per input using a fresh instance, preserving this stream. */
    public fun calculate(values: Iterable<I>): List<O?> {
        val copy = fresh()
        return values.map(copy::push)
    }

    /** Select a field from an external data type, without copying its history. */
    public fun <T : Any> on(select: (T) -> I): Indicator<T, O> = indicator {
        val src = fresh()
        Evaluation { value, commit -> src.step(select(value), commit) }
    }

    /** Transform available outputs. Null skips the downstream transformation. */
    public fun <T : Any> map(transform: (O) -> T?): Indicator<I, T> = indicator {
        val src = fresh()
        Evaluation { value, commit -> src.step(value, commit)?.let(transform) }
    }

    /** Chain two independent streams. The second warms up only on valid outputs from the first. */
    public fun <T : Any> then(next: Indicator<O, T>): Indicator<I, T> = indicator {
        val src = fresh()
        val dst = next.fresh()
        Evaluation { value, commit -> src.step(value, commit)?.let { dst.step(it, commit) } }
    }
}

/**
 * Create a custom streaming calculation. Every call to [factory] must allocate fresh state.
 * Keep state inside the factory and change it only on a committed observation.
 */
public fun <I : Any, O : Any> indicator(factory: () -> Evaluation<I, O>): Indicator<I, O> = Indicator(factory)

/** A streaming transformation of one numeric series. */
public typealias Scalar = Indicator<Double, Double>

/** A streaming calculation consuming candles. */
public typealias Study<T> = Indicator<Bar, T>

/** Select the closing price for a numeric indicator. */
public fun <T : Any> Indicator<Double, T>.onClose(): Study<T> = on(Bar::close)

/** Evaluate a numeric series into a compact array. Missing values use [Double.NaN]. */
public fun Scalar.calculate(values: DoubleArray): DoubleArray {
    val copy = fresh()
    return DoubleArray(values.size) { copy.push(values[it]) ?: Double.NaN }
}

/**
 * Reconcile updates to a single time series. Provisional observations replace the previous
 * preview. A repeated, identical close is idempotent. A revised close or an out-of-order bar
 * must be replayed from an earlier checkpoint or a fresh instance.
 *
 * @param prototype Calculator to clone. The caller retains its original state.
 * @property intervalMillis Optional fixed interval. A gap causes a failure before any commit.
 */
public class CandleStream<T : Any>(
    prototype: Study<T>,
    public val intervalMillis: Long? = null,
) {
    init { require(intervalMillis == null || intervalMillis > 0) }

    private val study = prototype.fresh()

    /** Most recent final observation. */
    public var closed: Bar? = null
        private set

    /** Latest replacement of the unfinished candle. */
    public var pending: Bar? = null
        private set

    /** Count of distinct final observations. */
    public val size: Long get() = study.count

    /** Most recent final result, excluding all provisional observations. */
    public val last: T? get() = study.last

    /**
     * Submit a full cumulative bar. A new timestamp cannot silently close an unfinished bar.
     * [final] is the exchange's close flag, not a local estimate based on wall time.
     */
    public fun update(bar: Bar, final: Boolean): T? {
        val previous = closed
        if (previous != null) {
            if (final && bar == previous) return last
            require(previous.time < bar.time) { "Bar is stale or revises a committed candle" }
            require(intervalMillis == null || bar.time - previous.time == intervalMillis) { "Missing interval" }
        }
        require(pending == null || pending?.time == bar.time) { "Close the pending candle before advancing" }
        if (!final) return study.preview(bar).also { pending = bar }
        return study.push(bar).also { closed = bar; pending = null }
    }

    /** Discard an unfinished preview without affecting the last confirmed result. */
    public fun discardPreview() { pending = null }

    /** Clear both completed and provisional observations. */
    public fun reset() {
        study.reset()
        closed = null
        pending = null
    }
}
