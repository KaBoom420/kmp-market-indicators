package io.github.kaboom420.indicators

/**
 * Selectable source for a single-input study.
 */
public enum class Source {
    /** First price. */
    OPEN,
    /** Highest price. */
    HIGH,
    /** Lowest price. */
    LOW,
    /** Last price. */
    CLOSE,
    /** Mean of the high and low. */
    HL2,
    /** Typical price. */
    HLC3,
    /** Arithmetic mean of open, high, low and close. */
    OHLC4,
    /** Volume in the caller's units. */
    VOLUME;

    /** Read this field without transforming the input stream. */
    public fun value(bar: Bar): Double = when (this) {
        OPEN -> bar.open
        HIGH -> bar.high
        LOW -> bar.low
        CLOSE -> bar.close
        HL2 -> bar.hl2
        HLC3 -> bar.hlc3
        OHLC4 -> bar.ohlc4
        VOLUME -> bar.volume
    }
}

/**
 * A numeric parameter exposed to an editor.
 * @property name Stable case-sensitive key.
 * @property default Initial value.
 * @property min Inclusive lower bound.
 * @property max Inclusive upper bound.
 * @property integer Whether fractional input is invalid.
 */
public data class Parameter(
    public val name: String,
    public val default: Double,
    public val min: Double = 1.0,
    public val max: Double = 100_000.0,
    public val integer: Boolean = true,
) {
    init { require(name.isNotBlank() && accepts(default)) }

    /** Validate a proposed value independently of the indicator's cross-parameter rules. */
    public fun accepts(value: Double): Boolean = value.isFinite() && value in min..max && (!integer || value % 1.0 == 0.0)
}
