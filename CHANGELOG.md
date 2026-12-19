# Changelog

## [0.3.0](https://github.com/KaBoom420/kmp-market-indicators/releases/tag/v0.3.0) · 2026-12-20

- Updated the optional exchange adapter and its runnable example to use the published Binance KMP Connector 0.3.0. The calculation core remains exchange-independent.
- `ichimoku` counts the current bar as the first one when aligning the cloud. Today's cloud now comes from 25 bars ago with the default settings.
- `hma` rounds the square root of the length down. Recalculate cached results for lengths where this changes the final smoothing window.
- `resample` drops a group that starts mid-period or has a gap and resumes at the next boundary instead of failing.
- `cvd` resets at 00:00 UTC by default, like `vwap`. Pass `cvd { 0L }` for one running total.
- The Binance `study` adapter ignores seed candles that open at or after the first live candle, so a full REST window can be passed as is.
- `quantile` and `median` maintain a sorted window and interpolate opposite-sign extremes without overflow.

## 0.1.0 · 2026-12-19

First public release.

- Added streaming previews, committed observations, independent replay and typed composition.
- Added 102 configurable candle studies across seven groups, plus typed order flow, volume profiles, resampling and event logic.
- Split small public contracts from the implementation and optional Binance KMP Connector integration.
- Published eight Kotlin targets in a local Maven repository with runnable JVM examples and offline API documentation.

See the [calculation conventions](docs/calculation.md) and [verification matrix](docs/testing.md).
