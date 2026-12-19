# Calculation conventions

[Home](../README.md) · [Catalogue](catalogue.md) · [Verification](testing.md)

## Choose a data model

Use `Double` for a price, `Bar` for an OHLCV interval, `Quote` for a top of book and `Print` for an execution. A price series can be projected from any domain object with `.on { ... }`. Each calculator belongs to one ordered stream. Serialize changes on a single owner and use `fresh()` for each symbol and interval.

`Bar.time` is UTC opening time in milliseconds. Use a single volume unit across the series. OHLC must be finite and inside the range. Volume is nonnegative, reported taker-buy volume is within the total, and absent turnover or aggressor data is represented by `null`. Signed prices are supported.

## Streaming contract

| Operation | Changes the stream | Intended use |
| --- | --- | --- |
| `preview(x)` | No | Render the latest provisional value |
| `push(x)` | Yes | Commit one price or completed candle |
| `calculate(values)` | No | Evaluate from an empty state and return aligned results |
| `fresh()` | No | Another independent calculator with the same configuration |
| `reset()` | Yes | Discard running history and warm up again |

Raw calculators accept every observation in the supplied order. Use `CandleStream` for deduplication and continuity checks.

```kotlin
val stream = CandleStream(sma(2).onClose(), intervalMillis = 60_000L)
val a = Bar(0, 10.0, 12.0, 9.0, 11.0)
val b = Bar(60_000, 11.0, 13.0, 8.0, 12.0)
stream.update(a, final = true)                     // null
stream.update(b, final = false)                    // 11.5
stream.update(b.copy(close = 9.0), final = true)   // 10.0
stream.update(b.copy(close = 9.0), final = true)   // still 10.0
check(stream.size == 2L)
```

A revised close, a missing fixed interval or an advance past an unfinished candle is rejected. Rebuild from confirmed data after a correction. For calendar intervals whose wall-clock durations differ, use explicit calendar validation upstream. The core cannot infer whether an exchange has finalized a row.

## Warm-up and formulas

Indices below start at zero. The first valid observation can be later if a required divisor or input is missing.

| Calculation | First result | Rule |
| --- | --- | --- |
| SMA(n) | n − 1 | Arithmetic mean of the trailing n prices |
| EMA(n) | n − 1 | Initial window mean, then α = 2 / (n + 1). `Seed.FIRST` starts at 0 |
| RMA(n) | n − 1 | Initial window mean, then α = 1 / n |
| RSI(n) | n | 100 × smoothed gains / (smoothed gains + losses). Flat windows default to 50 |
| ATR(n) | n − 1 | Wilder average of max(high, previous close) − min(low, previous close). First range uses high − low |
| DMI(n, m) | n | Strictly larger positive directional move wins. The initial comparison needs a previous bar |
| ADX(n, m) | n + m − 1 | Wilder average of directional strength |
| Standard deviation(n) | n − 1 | Population by default. Choose `sample = true` for Bessel's correction |
| Pivot high or low(l, r) | l + r at earliest | Candidate is confirmed r bars later. Ties favor the newest extremum |

A scalar `null` represents warm-up or an undefined result. The `DoubleArray` batch API uses `NaN`. Multi-line outputs can have some missing columns while others are ready. Chained studies advance the second stage only on an available result. This matters when comparing deltas to vendors that propagate gaps or forward-fill them.

### Alignment and smoothing

For HMA(n), the two short windows are max(1, floor(n / 2)) and max(1, floor(√n)).
For example, HMA(15) uses weights over 7 and 15 bars followed by a 3-bar WMA.
For Ichimoku, a span calculated at index i is displayed at i + max(0, displacement − 1).
The default displacement of 26 therefore uses spans computed 25 bars earlier.
Compare studies using the same rounding, alignment and session rules.

### Session volume

`vwap()` weights typical candle prices, (high + low + close) / 3. `vwap(VolumePrice.TRADED)` divides the sum of quote turnover by the sum of base volume and requires reported turnover for each positive-volume candle. It is accurate to the precision of the supplied totals and floating-point arithmetic. The deviation bands use bar prices. Individual trade dispersion cannot be inferred from those totals.

Sessions reset at 00:00 UTC by default. If history begins after the open, the first session is partial. Use `anchoredVwap(time)` or a session key to customize it. `cvd()` sums 2 × taker-buy volume − total volume. It also resets at 00:00 UTC by default. A missing taker field invalidates the running total until the next session boundary. Pass `cvd { 0L }` for one total over the whole history.

### Ticks and book depth

```kotlin
val quote = Quote(Level(99.0, 8.0), Level(101.0, 2.0))
check(quote.imbalance == 0.6)
check(quote.microprice == 100.6)
val profile = volumeProfile(listOf(Print(10L, 4.0, true), Print(11L, 2.0, false)), ticksPerRow = 2)
check(profile?.pointOfControl?.delta == 2.0)
```

Quote imbalance uses displayed size. Order flow imbalance accumulates bid and ask changes. A footprint counts executions. Reconstruct and synchronize the order book before passing a snapshot, applying zero-quantity deletions upstream. Tick buckets are integers and use floor alignment. The value area expands toward the larger adjacent occupied row, with lower prices winning ties.

### Composing streams

```kotlin
val fast = ema(9, Seed.FIRST)
val slow = ema(21, Seed.FIRST)
val difference = fast.zip(slow) { a, b -> a - b }
val above = difference.then(crossover(0.0))
val oneHour = resample(baseMillis = 60_000L, targetMillis = 3_600_000L)
val hourlyRsi = oneHour.then(rsi(14).onClose())
```

The resampler emits only complete groups. It drops a group that starts mid-period or loses a source bar to a gap, then resumes at the next boundary. Duplicate or earlier times are rejected. Heikin-Ashi prices are synthetic display values.

## Work and memory

Calculators keep state rather than a copy of the input history. Rolling means, Wilder smoothing and recursive EMA updates cost constant amortized work. Quantiles and the median keep a sorted window. A preview uses binary search. A commit can move O(n) values. Deviation-based studies may scan a window. A batch produces an aligned array or list and therefore allocates space proportional to its length. Profile construction groups ticks and sorts occupied rows.

Inspect the [typed sources](../src/commonMain/kotlin/io/github/kaboom420/indicators), [batch comparisons](../src/commonTest/kotlin/io/github/kaboom420/indicators/ReferenceTest.kt) and [boundary cases](../src/commonTest/kotlin/io/github/kaboom420/indicators/StreamTest.kt) for details.
