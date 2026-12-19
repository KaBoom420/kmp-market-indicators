package io.github.kaboom420.indicators

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal fun observations(count: Int, seed: Int = 1729): List<Bar> {
    val r = Random(seed)
    var close = 250.0
    return List(count) { i ->
        val open = close
        close = max(25.0, open + 0.6 * sin(i * 0.13) + r.nextDouble(-1.7, 1.7))
        val high = max(open, close) + r.nextDouble(0.01, 1.5)
        val low = min(open, close) - r.nextDouble(0.01, 1.5)
        val volume = if (i % 31 == 0) 0.0 else r.nextDouble(0.1, 200.0)
        Bar(i * 900000L, open, high, low, close, volume, volume * ((high + low) / 2), volume * r.nextDouble())
    }
}

class CatalogueTest {
    @Test fun lookupAndParameters() {
        assertTrue(Studies.all.size >= 100)
        assertTrue(Studies.find("averages").size >= 10)
        assertTrue(Studies.find("Relative Strength").any { it.id == "RSI" })
        assertEquals("STOCHRSI", Studies[" stochrsi "]?.id)
        assertNull(Studies["unavailable"])
        assertEquals(Studies.all.size, Studies.all.distinctBy { it.id }.size)
        for (def in Studies.all) {
            assertEquals(def.outputs.size, def.outputs.distinct().size, def.id)
            assertEquals(def.parameters.size, def.defaults.size, def.id)
            assertTrue(def.histogram.all { it in def.outputs.indices }, def.id)
            assertTrue(def.dots.all { it in def.outputs.indices }, def.id)
            assertFailsWith<IllegalArgumentException>(def.id) { def.create(mapOf("unknown" to 2.0)) }
            for (p in def.parameters) {
                assertTrue(p.accepts(p.default), def.id)
                assertFailsWith<IllegalArgumentException>(def.id) { def.create(mapOf(p.name to Double.NaN)) }
                assertFailsWith<IllegalArgumentException>(def.id) { def.create(mapOf(p.name to p.max + 1)) }
                if (p.integer) assertFailsWith<IllegalArgumentException>(def.id) { def.create(mapOf(p.name to p.min + 0.5)) }
            }
        }
        assertFailsWith<IllegalArgumentException> { Studies["MACD"]!!.create(mapOf("Fast" to 40.0)) }
        assertFailsWith<IllegalArgumentException> { Studies["RSI"]!!.create(source = null) }
        assertFailsWith<IllegalArgumentException> { Studies["ATR"]!!.create(source = Source.OPEN) }
    }

    private fun same(a: DoubleArray?, b: DoubleArray?, id: String) {
        if (a == null || b == null) { assertTrue(a == null && b == null, id); return }
        assertEquals(a.size, b.size, id)
        for (i in a.indices) {
            if (a[i].isNaN()) assertTrue(b[i].isNaN(), id) else {
                assertTrue(a[i].isFinite(), id)
                assertEquals(a[i], b[i], max(abs(a[i]) * 1e-12, 1e-12), id)
            }
        }
    }

    @Test fun everyStudyIsCausalAndPreviewIsReplaceable() {
        val bars = observations(333)
        val other = observations(333, 42)
        for (d in Studies.all) {
            val stream = d.create()
            val runner = d.open()
            val independent = stream.fresh()
            val reached = BooleanArray(d.outputs.size)
            for ((i, bar) in bars.withIndex()) {
                val expected = independent.push(bar)
                val before = stream.last
                stream.preview(other[i])
                runner.update(other[i], false)
                same(before, stream.last, d.id)
                same(expected, stream.preview(bar), d.id)
                same(expected, runner.update(bar, false), d.id)
                same(expected, runner.update(bar, true), d.id)
                same(expected, stream.push(bar), d.id)
                if (expected != null) {
                    assertEquals(reached.size, expected.size, d.id)
                    for (j in expected.indices) if (expected[j].isFinite()) reached[j] = true
                }
            }
            assertEquals(bars.size.toLong(), stream.count)
            assertTrue(reached.any { it }, "Never ready: ${d.id}")
            stream.reset()
            assertEquals(0L, stream.count)
            assertNull(stream.last)
            same(stream.fresh().push(bars.first()), stream.push(bars.first()), d.id)
        }
    }

    @Test fun catalogueMatchesDirectFunctionsWithAlternateSource() {
        val src = observations(51)
        val runner = assertNotNull(Studies["EMA"]).open(mapOf("Length" to 5.0), Source.HLC3)
        val direct = ema(5).on<Bar>(Bar::hlc3)
        for (bar in src) assertEquals(direct.push(bar), runner.update(bar, true)?.single())
        val atr = assertNotNull(Studies["ATR"]).open()
        val actual = src.map { atr.update(it, true)?.first() }
        assertEquals(atr().calculate(src), actual)
    }

    @Test fun flatSeriesAndEmptyVolumeAreExplicit() {
        val flat = Bar(0, 7.0, 7.0, 7.0, 7.0, 0.0, 0.0, 0.0)
        for (d in Studies.all) {
            val stream = d.open()
            repeat(120) {
                val out = stream.update(flat.copy(time = it * 60_000L), true)
                if (out != null) assertTrue(out.all { value -> !value.isInfinite() }, d.id)
            }
        }
        assertEquals(50.0, rsi(2).calculate(listOf(1.0, 1.0, 1.0)).last())
        assertNull(rsi(2, FlatWindow.MISSING).calculate(listOf(1.0, 1.0, 1.0)).last())
        assertEquals(100.0, rsi(2, FlatWindow.UPPER).calculate(listOf(1.0, 1.0, 1.0)).last())
        assertNull(vwap().push(flat))
        assertEquals(0.0, atr(1).push(flat))
    }
}
