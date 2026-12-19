package io.github.kaboom420.indicators

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * One displayed price level. Quantities must already be in consistent units.
 * @property price Price of a displayed bid or ask.
 * @property quantity Positive remaining quantity.
 */
public data class Level(public val price: Double, public val quantity: Double) {
    init { require(price.isFinite() && quantity.isFinite() && quantity > 0) }
}

/**
 * Synchronized, uncrossed best quotes. Supply a new observation after each accepted book update
 * and reset order-flow indicators whenever a stream loses synchronization.
 * @property bid Highest bid.
 * @property ask Lowest ask.
 */
public data class Quote(public val bid: Level, public val ask: Level) {
    init { require(bid.price < ask.price) { "Locked or crossed quote" } }

    /** Midpoint of best bid and ask. */
    public val mid: Double get() = bid.price * 0.5 + ask.price * 0.5

    /** Full spread in price units. */
    public val spread: Double get() = ask.price - bid.price

    /** Relative spread in basis points. Undefined for a zero midpoint. */
    public val spreadBps: Double? get() = if (mid == 0.0) null else 10_000 * spread / abs(mid)

    /** Normalized top-of-book quantity imbalance, positive for heavier bids. */
    public val imbalance: Double get() = (bid.quantity - ask.quantity) / (bid.quantity + ask.quantity)

    /** Top-of-book weighted midpoint, closer to the ask when the bid queue is larger. */
    public val microprice: Double get() = bid.price + spread * bid.quantity / (bid.quantity + ask.quantity)
}

/**
 * Normalized bid minus ask size using the first [depth] levels of each side, best price first.
 * Requires ordered, unique prices and full requested depth. Set [notional] for quote valuation.
 */
public fun depthImbalance(
    bids: List<Level>, asks: List<Level>, depth: Int, notional: Boolean = false,
): Double {
    require(depth > 0 && min(bids.size, asks.size) >= depth)
    require(bids[0].price < asks[0].price)
    var bid = 0.0
    var ask = 0.0
    for (i in 0 until depth) {
        val b = bids[i]
        val a = asks[i]
        if (i > 0) require(b.price < bids[i - 1].price && a.price > asks[i - 1].price)
        if (notional) require(b.price > 0 && a.price > 0)
        bid += if (notional) b.price * b.quantity else b.quantity
        ask += if (notional) a.price * a.quantity else a.quantity
    }
    return (bid - ask) / (bid + ask)
}

/**
 * Best-quote order flow imbalance, summed over [period] quote changes. A positive contribution
 * represents added bid liquidity or reduced ask liquidity. This is not traded volume.
 * [Cont, Kukanov and Stoikov](https://arxiv.org/abs/1011.6402)
 */
public fun orderFlowImbalance(period: Int = 1): Indicator<Quote, Double> = indicator {
    var previous: Quote? = null
    val rolling = sum(period)
    Evaluation { q, c ->
        val old = previous
        if (c) previous = q
        if (old == null) return@Evaluation null
        var flow = 0.0
        if (q.bid.price >= old.bid.price) flow += q.bid.quantity
        if (q.bid.price <= old.bid.price) flow -= old.bid.quantity
        if (q.ask.price <= old.ask.price) flow -= q.ask.quantity
        if (q.ask.price >= old.ask.price) flow += old.ask.quantity
        rolling.step(flow, c)
    }
}

/**
 * A trade at an integer tick, avoiding floating-point price buckets.
 * @property tick Price divided by exchange tick size and converted to an integer by the caller.
 * @property quantity Executed volume, counted exactly once.
 * @property buyerInitiated True for an aggressive buyer, false for an aggressive seller.
 */
public data class Print(public val tick: Long, public val quantity: Double, public val buyerInitiated: Boolean) {
    init { require(quantity.isFinite() && quantity > 0) }
}

/**
 * Aggregated transactions at one price row.
 * @property tick Lowest inclusive tick of the row.
 * @property buys Aggressive buy volume.
 * @property sells Aggressive sell volume.
 */
public data class Footprint(public val tick: Long, public val buys: Double, public val sells: Double) {
    /** Total traded quantity at this row. */
    public val volume: Double get() = buys + sells

    /** Buy minus sell quantity at this row. */
    public val delta: Double get() = buys - sells
}

/**
 * Profile of executed volume, computed from actual trades only.
 * @property rows Occupied rows in ascending tick order.
 * @property pointOfControl Most active price row. Ties favor the lower price.
 * @property valueLow Lower inclusive tick of the selected value area.
 * @property valueHigh Upper inclusive tick of the selected value area.
 * @property total Total quantity including both trade directions.
 */
public data class VolumeProfile(
    public val rows: List<Footprint>,
    public val pointOfControl: Footprint,
    public val valueLow: Long,
    public val valueHigh: Long,
    public val total: Double,
)

/**
 * Bin executed trades into price rows anchored at tick zero. Starting at the point of control,
 * expand one occupied row at a time toward the larger adjacent volume (lower row on a tie)
 * until at least [valueFraction] of the volume is covered. Returns null for an empty tape.
 */
public fun volumeProfile(
    prints: Iterable<Print>, ticksPerRow: Int = 1, valueFraction: Double = 0.70,
): VolumeProfile? {
    require(ticksPerRow >= 1 && valueFraction > 0.0 && valueFraction <= 1.0)
    val map = mutableMapOf<Long, DoubleArray>()
    for (trade in prints) {
        val offset = trade.tick.mod(ticksPerRow.toLong())
        require(trade.tick >= Long.MIN_VALUE + offset)
        val tick = trade.tick - offset
        require(tick <= Long.MAX_VALUE - (ticksPerRow - 1))
        val row = map.getOrPut(tick) { DoubleArray(2) }
        row[if (trade.buyerInitiated) 0 else 1] += trade.quantity
    }
    if (map.isEmpty()) return null
    val rows = map.entries.sortedBy { it.key }.map { (tick, amount) -> Footprint(tick, amount[0], amount[1]) }
    val total = rows.sumOf(Footprint::volume)
    require(total.isFinite())
    val peak = rows.indices.maxBy { rows[it].volume }
    var lo = peak
    var hi = peak
    var volume = rows[peak].volume
    while (volume < total * valueFraction && (lo > 0 || hi < rows.lastIndex)) {
        val below = rows.getOrNull(lo - 1)?.volume ?: 0.0
        val above = rows.getOrNull(hi + 1)?.volume ?: 0.0
        if (below >= above) volume += rows[--lo].volume else volume += rows[++hi].volume
    }
    return VolumeProfile(rows, rows[peak], rows[lo].tick, rows[hi].tick + (ticksPerRow - 1), total)
}

/** A window of individual signed trades, normalized by total traded size. */
public fun tradeImbalance(period: Int): Indicator<Print, Double> = indicator {
    val net = sum(period)
    val gross = sum(period)
    Evaluation { p, c ->
        val a = net.step(if (p.buyerInitiated) p.quantity else -p.quantity, c)
        val b = gross.step(p.quantity, c)
        if (a == null || b == null || b <= 0.0) null else min(1.0, max(-1.0, a / b))
    }
}
