import io.github.kaboom420.indicators.*
import java.nio.file.Files
import java.nio.file.Path

fun main(args: Array<String>) {
    if (args.firstOrNull() == "--catalogue") {
        val file = Path.of("../docs/catalogue.md")
        val expected = catalogue()
        if ("--write" in args) Files.writeString(file, expected)
        check(Files.readString(file) == expected) { "The reference does not match the published registry" }
        println("Checked ${Studies.all.size} study definitions.")
        return
    }

    val average = sma(3)
    listOf(10.0, 12.0).forEach { check(average.push(it) == null) }
    println("Provisional mean   ${average.preview(17.0)}")
    println("Final mean         ${average.push(14.0)}")
    check(average.count == 3L && average.last == 12.0)

    val r = CandleStream(rsi(2).onClose(), intervalMillis = 60_000L)
    val closes = listOf(100.0, 105.0, 102.0)
    val bars = closes.mapIndexed { i, c -> Bar(i * 60_000L, c, c + 1, c - 1, c, 2.0) }
    for (bar in bars) {
        println("${bar.time} ms   RSI ${r.update(bar, final = true) ?: "warming up"}")
    }
    check(r.last == 62.5)
    check(r.update(bars.last(), final = true) == 62.5 && r.size == 3L)

    val runner = requireNotNull(Studies["EMA"]).open(mapOf("Length" to 3.0), Source.CLOSE)
    for (b in bars) runner.update(b, final = true)?.let { println("EMA                ${it.single()}") }
    val fast = ema(9, Seed.FIRST)
    val slow = ema(21, Seed.FIRST)
    val spread = fast.zip(slow) { a, b -> a - b }
    println("EMA spread         ${spread.calculate(closes)}")
    println("Studies            ${Studies.all.size}")
}

private fun catalogue(): String = buildString {
    appendLine("# Study catalogue")
    appendLine()
    appendLine("The ${Studies.all.size} entries below come from the release registry. Use the ID for lookup and " +
        "the exact parameter names for overrides. Blank results mean the calculation needs more data. " +
        "A missing column in a partial result is Double.NaN.")
    appendLine()
    appendLine("[Quick start](../README.md#quick-start) · [Conventions](calculation.md) · [Binance adapter](binance.md)")
    appendLine()
    for ((name, collection) in Studies.all.groupBy { it.group }) {
        appendLine("## $name")
        appendLine()
        appendLine("| ID | Study | Inputs | Default parameters | Columns | Placement |")
        appendLine("| --- | --- | --- | --- | --- | --- |")
        for (def in collection) {
            val inputs = def.source?.name ?: "Bar"
            val params = def.parameters.joinToString(", ") {
                it.name + " " + it.default.toString().removeSuffix(".0")
            }.ifEmpty { "—" }
            val placement = if (def.overlay) "Price" else "Pane"
            val id = 96.toChar() + def.id + 96.toChar()
            appendLine("| $id | ${def.name} | $inputs | $params | ${def.outputs.joinToString(", ")} | $placement |")
        }
        appendLine()
    }
    appendLine("## Beyond the registry")
    appendLine()
    appendLine("Crossings, confirmed pivots, custom sessions, resampling, order books and trade-by-trade profiles " +
        "also have typed functions. The editor catalogue covers configurable candle studies.")
}
