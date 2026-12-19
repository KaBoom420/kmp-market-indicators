package io.github.kaboom420.indicators

/**
 * Minimal interface for chart editors and batch tools. The API artifact contains the contracts
 * only. The optional KMP Market Indicators implementation supplies the built-in studies.
 */
public interface StudyLibrary {
    /** Available definitions in presentation order. Each identifier must be unique. */
    public val all: List<StudySpec>
}

/** Machine-readable description of a study and its configuration. */
public interface StudySpec {
    /** Stable identifier for saved layouts. */
    public val id: String
    /** Human-readable name. */
    public val name: String
    /** Searchable category. */
    public val group: String
    /** Whether to draw the study on the price scale by default. */
    public val overlay: Boolean
    /** Ordered output names, one per column. */
    public val outputs: List<String>
    /** Accepted numeric inputs. */
    public val parameters: List<Parameter>
    /** Initial input values keyed by parameter name. */
    public val defaults: Map<String, Double>
    /** Default source, or null for studies requiring OHLCV bars. */
    public val source: Source?
    /** Suggested horizontal guides. */
    public val levels: List<Double>
    /** Column indices to render as histograms. */
    public val histogram: Set<Int>
    /** Column indices to render as isolated points. */
    public val dots: Set<Int>

    /** Create fresh state. Parameters omitted from [values] retain their default values. */
    public fun open(values: Map<String, Double> = emptyMap(), source: Source? = this.source): StudyRunner
}

/** One calculation per independent time series. Use separate instances across threads. */
public fun interface StudyRunner {
    /**
     * Preview an observation or commit a completed [bar]. A non-final preview must not modify
     * historical state. Null indicates warm-up and NaN marks a missing individual output.
     */
    public fun update(bar: Bar, final: Boolean): DoubleArray?
}
