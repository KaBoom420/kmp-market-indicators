package io.github.kaboom420.indicators

import kotlin.math.max
import kotlin.math.sqrt

internal fun length(value: Int): Int {
    require(value in 1..1_000_000) { "Period must be in 1..1000000" }
    return value
}

/** A fixed-capacity buffer. Logical index zero always denotes the newest committed value. */
internal class Window(val capacity: Int) {
    private val storage = DoubleArray(length(capacity))
    private var write = 0
    var size = 0
        private set
    val full: Boolean get() = size == capacity
    val ready: Boolean get() = size >= capacity - 1
    val expired: Double get() = if (full) storage[write] else 0.0
    operator fun get(lag: Int): Double {
        require(lag in 0 until size)
        val index = write - 1 - lag
        return storage[if (index < 0) index + capacity else index]
    }
    fun add(value: Double) {
        storage[write] = value
        if (++write == capacity) write = 0
        if (size < capacity) size++
    }
}

/** Streaming sum with compensation for a large base and small price changes. */
internal class Rolling(private val n: Int) {
    private val w = Window(n)
    var total = 0.0
        private set
    private var compensation = 0.0
    fun next(value: Double, commit: Boolean): Double? {
        val ready = w.ready
        val leaving = -w.expired - compensation
        val first = total + leaving
        val adding = value - ((first - total) - leaving)
        val result = first + adding
        if (commit) {
            compensation = (result - first) - adding
            total = result
            w.add(value)
        }
        return result.takeIf { ready }
    }
}

/** Monotone queue. Equal values select the most recent occurrence. */
internal class Extreme(capacity: Int, private val high: Boolean) {
    private val n = length(capacity)
    private val v = DoubleArray(n)
    private val at = LongArray(n)
    private var index = 0L
    private var head = 0
    private var size = 0
    fun update(x: Double, commit: Boolean, age: Boolean = false): Double? {
        val i = index
        var start = head
        var count = size
        if (count > 0 && at[start] <= i - n) {
            start = (start + 1) % n
            count--
        }
        fun dominates(a: Double, b: Double): Boolean = if (high) a >= b else a <= b
        val newer = count == 0 || dominates(x, v[start])
        val result = when {
            i + 1 < n -> null
            age -> if (newer) 0.0 else (i - at[start]).toDouble()
            else -> if (newer) x else v[start]
        }
        if (commit) {
            while (count > 0 && dominates(x, v[(start + count - 1) % n])) count--
            val k = (start + count) % n
            v[k] = x
            at[k] = i
            size = count + 1
            head = start
            index++
        }
        return result
    }
}

/** Removable Welford moments avoid subtracting two large squared prices. */
internal class Moments(private val n: Int) {
    private val w = Window(n)
    private var mean = 0.0
    private var m2 = 0.0
    fun next(x: Double, commit: Boolean, sample: Boolean = false): Pair<Double, Double>? {
        val ready = w.ready
        var m = mean
        var variance = m2
        var k = w.size
        if (w.full) {
            val old = w.expired
            if (n == 1) { m = 0.0; variance = 0.0 }
            else {
                val newMean = m + (m - old) / (n - 1)
                variance -= (old - m) * (old - newMean)
                m = newMean
            }
            k--
        }
        val delta = x - m
        m += delta / (k + 1)
        variance = max(0.0, variance + delta * (x - m))
        if (commit) {
            mean = m
            m2 = variance
            w.add(x)
        }
        return if (!ready) null else m to sqrt(variance / if (sample) n - 1 else n)
    }
}
