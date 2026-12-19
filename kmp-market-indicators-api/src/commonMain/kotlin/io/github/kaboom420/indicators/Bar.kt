package io.github.kaboom420.indicators

/**
 * One OHLCV interval. Time is the start of the interval, in UTC epoch milliseconds.
 * The volume and optional aggressor volume must use the same units. Keep the units
 * consistent across a series. A zero-volume bar is valid. Negative prices are allowed.
 *
 * @property time Opening time. Bars do not need to be equally spaced.
 * @property open First price in the interval.
 * @property high Highest price, including the open and close.
 * @property low Lowest price, including the open and close.
 * @property close Most recent price in the interval.
 * @property volume Cumulative traded amount for the whole interval so far.
 * @property turnover Optional traded value in quote currency for exact bar VWAP.
 * @property buyVolume Optional taker-buy volume, for volume delta.
 */
public data class Bar(
    public val time: Long,
    public val open: Double,
    public val high: Double,
    public val low: Double,
    public val close: Double,
    public val volume: Double = 0.0,
    public val turnover: Double? = null,
    public val buyVolume: Double? = null,
) {
    init {
        require(open.isFinite() && high.isFinite() && low.isFinite() && close.isFinite()) { "Invalid OHLC" }
        require(open in low..high && close in low..high) { "OHLC prices fall outside the candle" }
        require(volume.isFinite() && volume >= 0.0) { "Invalid volume" }
        require(turnover == null || turnover.isFinite()) { "Invalid turnover" }
        require(buyVolume == null || buyVolume in 0.0..volume) { "Invalid buy volume" }
    }

    /** Midpoint of the trading range. */
    public val hl2: Double get() = (high + low) * 0.5

    /** Typical price, the average of high, low and close. */
    public val hlc3: Double get() = (high + low + close) / 3

    /** Mean of all four prices. */
    public val ohlc4: Double get() = (open + high + low + close) * 0.25
}
