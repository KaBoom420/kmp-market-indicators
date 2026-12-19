# Changelog

## Unreleased

- `ichimoku` plots the leading spans `displacement − 1` bars ahead, as the TradingView built-in does. Today's cloud now comes from 25 bars ago with the default settings.
- `hma` rounds the square root of the length down, as `ta.hma` does.
- `resample` drops a group that starts mid-period or has a gap and resumes at the next boundary instead of failing.
- `cvd` resets at 00:00 UTC by default, like `vwap`. Pass `cvd { 0L }` for one running total.
- The Binance `study` adapter ignores seed candles that open at or after the first live candle, so a full REST window can be passed as is.
- `quantile` and `median` keep the window sorted instead of sorting it on every bar.

## 0.1.0 · 2026-12-19

First public release.

- Added streaming previews, committed observations, independent replay and typed composition.
- Added 102 configurable candle studies across seven groups, plus typed order flow, volume profiles, resampling and event logic.
- Split small public contracts from the implementation and optional Binance KMP Connector integration.
- Published eight Kotlin targets in a local Maven repository with runnable JVM examples and offline API documentation.

See the [calculation conventions](docs/calculation.md) and [verification matrix](docs/testing.md).
