package io.github.kaboom420.indicators

/**
 * Introspectable, UI-independent study. The small catalogue layer adapts typed factories to
 * dynamically selected output columns. Null means a wholly unavailable result. Individual
 * missing columns are represented by Double.NaN so they never appear as an artificial zero.
 *
 * @property id Stable programmatic identifier.
 * @property name Display name.
 * @property group Category for search and grouping.
 * @property overlay Whether the default visual treatment shares the price axis.
 * @property outputs Names of the columns, in output order.
 * @property parameters Ordered, named configuration inputs.
 * @property source Default selectable input. Null means the study needs whole candles.
 * @property levels Suggested reference values for an oscillator pane.
 * @property histogram Output indices best shown as vertical bars.
 * @property dots Output indices best shown as separate markers.
 */
public class StudyDefinition internal constructor(
    override val id: String,
    override val name: String,
    override val group: String,
    override val overlay: Boolean,
    override val outputs: List<String>,
    override val parameters: List<Parameter>,
    override val source: Source?,
    override val levels: List<Double>,
    override val histogram: Set<Int>,
    override val dots: Set<Int>,
    private val factory: (Settings) -> Study<DoubleArray>,
) : StudySpec {
    /** Initial input values keyed by [Parameter.name]. */
    override val defaults: Map<String, Double> = parameters.associate { it.name to it.default }

    /** Build the portable streaming interface used by chart hosts. */
    override fun open(values: Map<String, Double>, source: Source?): StudyRunner {
        val stream = create(values, source)
        return StudyRunner { bar, final -> if (final) stream.push(bar) else stream.preview(bar) }
    }

    /**
     * Construct an independent stream. Invalid parameter values or unknown keys throw before
     * consuming any data. Unspecified parameters retain their defaults.
     */
    public fun create(values: Map<String, Double> = emptyMap(), source: Source? = this.source): Study<DoubleArray> {
        require((source == null) == (this.source == null)) { "Invalid source for $id" }
        require(values.keys.all { it in defaults }) { "Unknown $id parameter" }
        val ordered = DoubleArray(parameters.size) { i ->
            val p = parameters[i]
            val x = values[p.name] ?: p.default
            require(p.accepts(x)) { "Invalid $id.${p.name}" }
            x
        }
        return factory(Settings(ordered, source))
    }
}

internal class Settings(private val values: DoubleArray, private val source: Source?) {
    fun int(i: Int = 0): Int = values[i].toInt()
    fun number(i: Int = 0): Double = values[i]
    fun <T : Any> align(study: Indicator<Double, T>): Study<T> = study.on(requireNotNull(source)::value)
}

internal fun Study<Double>.column(): Study<DoubleArray> = map { doubleArrayOf(it) }
internal fun Study<Oscillator>.osc(hist: Boolean = true): Study<DoubleArray> = map {
    if (hist) doubleArrayOf(it.line, it.signal ?: Double.NaN, it.histogram ?: Double.NaN)
    else doubleArrayOf(it.line, it.signal ?: Double.NaN)
}
internal fun Study<Bands>.channels(): Study<DoubleArray> = map { doubleArrayOf(it.basis, it.upper, it.lower) }
internal fun Study<Directions>.pair(): Study<DoubleArray> = map { doubleArrayOf(it.up, it.down) }
internal fun Study<Trend>.trend(): Study<DoubleArray> = map {
    if (it.rising) doubleArrayOf(it.price, Double.NaN) else doubleArrayOf(Double.NaN, it.price)
}

internal fun period(value: Int, name: String = "Length", minimum: Int = 1): Parameter =
    Parameter(name, value.toDouble(), minimum.toDouble())

internal fun factor(value: Double, name: String = "Factor", min: Double = 0.0, max: Double = 100.0): Parameter =
    Parameter(name, value, min, max, false)

internal class Entries(private val group: String, private val output: MutableList<StudyDefinition>) {
    fun add(
        id: String, name: String, overlay: Boolean, vararg params: Parameter,
        outputs: String = id, source: Source? = null,
        levels: List<Double> = emptyList(), bars: Set<Int> = emptySet(), dots: Set<Int> = emptySet(),
        make: Settings.() -> Study<DoubleArray>,
    ) {
        output.add(StudyDefinition(id, name, group, overlay, outputs.split("|"), params.toList(), source,
            levels, bars, dots, make))
    }
}

/**
 * Discover built-in candle indicators for editors, batch runners and charts. Typed functions
 * such as [rsi], [macd] and [vwap] can also be used directly, with no registry or reflection.
 */
public object Studies : StudyLibrary {
    /** Complete list of dynamically configurable candle studies. */
    override val all: List<StudyDefinition> by lazy { builtIns() }

    private val byId: Map<String, StudyDefinition> by lazy {
        all.associateBy { it.id.uppercase() }.also { check(it.size == all.size) }
    }

    /** Case-insensitive lookup by identifier, returning null for an unknown study. */
    public operator fun get(id: String): StudyDefinition? = byId[id.trim().uppercase()]

    /** Filter by identifier, display name or category. The empty query matches all entries. */
    public fun find(query: String): List<StudyDefinition> {
        val key = query.trim()
        return all.filter { it.id.contains(key, true) || it.name.contains(key, true) || it.group.contains(key, true) }
    }
}
