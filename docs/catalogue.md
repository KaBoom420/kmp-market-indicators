# Study catalogue

The 102 entries below come from the release registry. Use the ID for lookup and the exact parameter names for overrides. Blank results mean the calculation needs more data. A missing column in a partial result is Double.NaN.

[Quick start](../README.md#quick-start) · [Conventions](calculation.md) · [Binance adapter](binance.md)

## Moving averages

| ID | Study | Inputs | Default parameters | Columns | Placement |
| --- | --- | --- | --- | --- | --- |
| `SMA` | Simple Moving Average | CLOSE | Length 20 | SMA | Price |
| `EMA` | Exponential Moving Average | CLOSE | Length 20 | EMA | Price |
| `RMA` | Wilder Moving Average | CLOSE | Length 14 | RMA | Price |
| `WMA` | Weighted Moving Average | CLOSE | Length 20 | WMA | Price |
| `HMA` | Hull Moving Average | CLOSE | Length 20 | HMA | Price |
| `DEMA` | Double Exponential Moving Average | CLOSE | Length 20 | DEMA | Price |
| `TEMA` | Triple Exponential Moving Average | CLOSE | Length 20 | TEMA | Price |
| `TRIMA` | Triangular Moving Average | CLOSE | Length 20 | TRIMA | Price |
| `ZLEMA` | Zero Lag Exponential Moving Average | CLOSE | Length 20 | ZLEMA | Price |
| `ALMA` | Arnaud Legoux Moving Average | CLOSE | Length 9, Offset 0.85, Sigma 6 | ALMA | Price |
| `KAMA` | Kaufman Adaptive Moving Average | CLOSE | Length 10, Fast 2, Slow 30 | KAMA | Price |
| `T3` | Tillson T3 | CLOSE | Length 5, Factor 0.7 | T3 | Price |
| `VWMA` | Volume Weighted Moving Average | Bar | Length 20 | VWMA | Price |
| `CMA` | Cumulative Mean | CLOSE | — | CMA | Price |
| `MEDIAN` | Rolling Median | CLOSE | Length 20 | MEDIAN | Price |
| `QUANTILE` | Rolling Quantile | CLOSE | Length 20, Fraction 0.75 | QUANTILE | Price |
| `LINREG` | Linear Regression | CLOSE | Length 20, Offset 0 | LINREG | Price |

## Trend

| ID | Study | Inputs | Default parameters | Columns | Placement |
| --- | --- | --- | --- | --- | --- |
| `SUPERTREND` | Supertrend | Bar | Length 10, Factor 3 | Up, Down | Price |
| `PSAR` | Parabolic SAR | Bar | Start 0.02, Step 0.02, Max 0.2 | Up, Down | Price |
| `DMI` | Directional Movement Index | Bar | Length 14, Smoothing 14 | +DI, -DI, DX, ADX | Pane |
| `ADX` | Average Directional Index | Bar | Length 14, Smoothing 14 | ADX | Pane |
| `AROON` | Aroon | Bar | Length 25 | Up, Down | Pane |
| `AROONOSC` | Aroon Oscillator | Bar | Length 25 | Osc | Pane |
| `VORTEX` | Vortex Indicator | Bar | Length 14 | VI+, VI- | Pane |
| `CHANDELIER` | Chandelier Exit | Bar | Length 22, Factor 3, ATR 22 | Long, Short | Price |
| `ICHIMOKU` | Ichimoku Cloud · aligned | Bar | Fast 9, Base 26, Slow 52, Shift 26 | Conversion, Base, Cloud high, Cloud low | Price |
| `PIVOTS` | Classic Pivots · prior UTC day | Bar | — | P, R1, R2, R3, S1, S2, S3 | Price |
| `PIVOT_HIGH` | Confirmed Pivot High | HIGH | Left 2, Right 2 | High | Price |
| `PIVOT_LOW` | Confirmed Pivot Low | LOW | Left 2, Right 2 | Low | Price |
| `K_ER` | Kaufman Efficiency Ratio | CLOSE | Length 10 | K_ER | Pane |
| `SLOPE` | Linear Regression Slope | CLOSE | Length 20 | Slope | Pane |

## Momentum

| ID | Study | Inputs | Default parameters | Columns | Placement |
| --- | --- | --- | --- | --- | --- |
| `RSI` | Relative Strength Index | CLOSE | Length 14 | RSI | Pane |
| `CUTLER` | Cutler RSI | CLOSE | Length 14 | CUTLER | Pane |
| `MACD` | Moving Average Convergence Divergence | CLOSE | Fast 12, Slow 26, Signal 9 | MACD, Signal, Hist | Pane |
| `PPO` | Percentage Price Oscillator | CLOSE | Fast 12, Slow 26, Signal 9 | PPO, Signal, Hist | Pane |
| `STOCH` | Stochastic Oscillator | Bar | Length 14, K 3, D 3 | %K, %D | Pane |
| `STOCHRSI` | Stochastic RSI | CLOSE | RSI 14, Window 14, K 3, D 3 | %K, %D | Pane |
| `WILLR` | Williams %R | Bar | Length 14 | WILLR | Pane |
| `CCI` | Commodity Channel Index | HLC3 | Length 20, Scale 0.015 | CCI | Pane |
| `CMO` | Chande Momentum Oscillator | CLOSE | Length 14 | CMO | Pane |
| `TSI` | True Strength Index | CLOSE | Slow 25, Fast 13 | TSI | Pane |
| `TRIX` | Triple Exponential Oscillator | CLOSE | Length 15 | TRIX | Pane |
| `MOM` | Momentum | CLOSE | Length 10 | MOM | Pane |
| `ROC` | Rate of Change | CLOSE | Length 10 | ROC | Pane |
| `AO` | Awesome Oscillator | Bar | Fast 5, Slow 34 | AO | Pane |
| `BOP` | Balance of Power | Bar | — | BOP | Pane |
| `COPPOCK` | Coppock Curve | CLOSE | Long 14, Short 11, Smoothing 10 | COPPOCK | Pane |
| `RVGI` | Relative Vigor Index | Bar | Length 10 | RVI, Signal | Pane |
| `UO` | Ultimate Oscillator | Bar | Fast 7, Medium 14, Slow 28 | UO | Pane |
| `DISPARITY` | Disparity Index | CLOSE | Length 14 | DISPARITY | Pane |

## Volatility

| ID | Study | Inputs | Default parameters | Columns | Placement |
| --- | --- | --- | --- | --- | --- |
| `ATR` | Average True Range | Bar | Length 14 | ATR | Pane |
| `NATR` | Normalized ATR | Bar | Length 14 | NATR | Pane |
| `TR` | True Range | Bar | — | TR | Pane |
| `BB` | Bollinger Bands | CLOSE | Length 20, Deviations 2 | Basis, Upper, Lower | Price |
| `BBW` | Bollinger Bandwidth | CLOSE | Length 20, Deviations 2 | BBW | Pane |
| `BBP` | Bollinger %B | CLOSE | Length 20, Deviations 2 | BBP | Pane |
| `DONCHIAN` | Donchian Channels | Bar | Length 20 | Middle, Upper, Lower | Price |
| `KELTNER` | Keltner Channels | Bar | Length 20, Factor 2, ATR 10 | Basis, Upper, Lower | Price |
| `ENV` | Moving Average Envelope | CLOSE | Length 20, Percent 2.5 | Basis, Upper, Lower | Price |
| `CHOP` | Choppiness Index | Bar | Length 14 | CHOP | Pane |
| `CHV` | Chaikin Volatility | Bar | Length 10, Change 10 | CHV | Pane |
| `PARK` | Parkinson Volatility | Bar | Length 20, Bars per year 365 | PARK | Pane |
| `HV` | Historical Volatility | CLOSE | Length 20, Bars per year 365 | HV | Pane |
| `ULCER` | Ulcer Index | CLOSE | Length 14 | ULCER | Pane |
| `VR` | Volatility Ratio | CLOSE | Fast 5, Slow 20 | VR | Pane |

## Volume

| ID | Study | Inputs | Default parameters | Columns | Placement |
| --- | --- | --- | --- | --- | --- |
| `VOL` | Traded Volume | Bar | — | VOL | Pane |
| `VWAP` | Session VWAP · typical price | Bar | Hours 24 | VWAP | Price |
| `VWAP_EXACT` | Session VWAP · from turnover | Bar | Hours 24 | VWAP_EXACT | Price |
| `VWAP_BANDS` | VWAP Deviation Bands | Bar | Factor 1 | VWAP, Upper, Lower | Price |
| `OBV` | On Balance Volume | Bar | — | OBV | Pane |
| `MFI` | Money Flow Index | Bar | Length 14 | MFI | Pane |
| `MFV` | Money Flow Volume | Bar | — | MFV | Pane |
| `ADL` | Accumulation Distribution | Bar | — | ADL | Pane |
| `CMF` | Chaikin Money Flow | Bar | Length 20 | CMF | Pane |
| `CHO` | Chaikin Oscillator | Bar | Fast 3, Slow 10 | CHO | Pane |
| `PVT` | Price Volume Trend | Bar | — | PVT | Pane |
| `EFI` | Elder Force Index | Bar | Length 13 | EFI | Pane |
| `EOM` | Ease of Movement | Bar | Length 14 | EOM | Pane |
| `PVO` | Percentage Volume Oscillator | Bar | Fast 12, Slow 26, Signal 9 | PVO, Signal, Hist | Pane |
| `RVOL` | Relative Volume | Bar | Length 20 | RVOL | Pane |
| `NVI` | Negative Volume Index | Bar | — | NVI | Pane |
| `PVI` | Positive Volume Index | Bar | — | PVI | Pane |
| `DELTA` | Taker Volume Delta | Bar | — | DELTA | Pane |
| `CVD` | Cumulative Volume Delta | Bar | — | CVD | Pane |

## Statistics

| ID | Study | Inputs | Default parameters | Columns | Placement |
| --- | --- | --- | --- | --- | --- |
| `STD` | Standard Deviation | CLOSE | Length 20 | STD | Pane |
| `VAR` | Rolling Variance | CLOSE | Length 20 | VAR | Pane |
| `ZSCORE` | Standard Score | CLOSE | Length 20 | ZSCORE | Pane |
| `MAD` | Mean Absolute Deviation | CLOSE | Length 20 | MAD | Pane |
| `PCTRANK` | Percentile Rank | CLOSE | Length 50 | PCTRANK | Pane |
| `HIGHEST` | Highest Value | HIGH | Length 20 | HIGHEST | Price |
| `LOWEST` | Lowest Value | LOW | Length 20 | LOWEST | Price |
| `HIGHESTBARS` | Bars Since Highest | HIGH | Length 20 | HIGHESTBARS | Pane |
| `LOWESTBARS` | Bars Since Lowest | LOW | Length 20 | LOWESTBARS | Pane |
| `LOG` | Log Return | CLOSE | Length 1 | LOG | Pane |
| `SUM` | Rolling Sum | CLOSE | Length 20 | SUM | Pane |
| `CUM` | Cumulative Total | CLOSE | — | CUM | Pane |

## Candlesticks

| ID | Study | Inputs | Default parameters | Columns | Placement |
| --- | --- | --- | --- | --- | --- |
| `DOJI` | Doji | Bar | Fraction 0.1 | Doji | Pane |
| `HAMMER` | Hammer and Inverted Hammer | Bar | — | Shape | Pane |
| `ENGULF` | Engulfing | Bar | — | Direction | Pane |
| `HARAMI` | Harami | Bar | — | Direction | Pane |
| `INSIDE` | Inside and Outside Bars | Bar | — | Shape | Pane |
| `MARUBOZU` | Marubozu | Bar | — | Direction | Pane |

## Beyond the registry

Crossings, confirmed pivots, custom sessions, resampling, order books and trade-by-trade profiles also have typed functions. The editor catalogue covers configurable candle studies.
