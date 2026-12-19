<h1 align="center">
  <img src="docs/assets/cover.svg" alt="KMP Market Indicators" width="100%">
</h1>

<p align="center">
  <a href="https://github.com/KaBoom420/kmp-market-indicators/releases/latest"><img src="https://img.shields.io/github/v/release/KaBoom420/kmp-market-indicators?display_name=tag&amp;label=latest%20release&amp;labelColor=111e33&amp;color=38dfbd&amp;style=for-the-badge" alt="Latest GitHub release"></a>
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> &nbsp;·&nbsp;
  <a href="docs/catalogue.md">102 studies</a> &nbsp;·&nbsp;
  <a href="docs/calculation.md">Calculation rules</a> &nbsp;·&nbsp;
  <a href="docs/binance.md">Binance &amp; Flow</a> &nbsp;·&nbsp;
  <a href="docs/testing.md">Test matrix</a>
</p>

**Technical indicators for historical candles and live markets, written in Kotlin Multiplatform.** Feed one price at a time or replay a whole history. Preview an unfinished candle without counting it twice. The same code runs in a mobile app, a browser or a backend service.

**[v0.1.0](https://github.com/KaBoom420/kmp-market-indicators/releases/tag/v0.1.0)** &nbsp; · &nbsp; [Starter ZIP](https://github.com/KaBoom420/kmp-market-indicators/releases/download/v0.1.0/kmp-market-indicators-0.1.0-starter.zip) &nbsp; · &nbsp; [API reference](https://github.com/KaBoom420/kmp-market-indicators/releases/download/v0.1.0/kmp-market-indicators-0.1.0-dokka.zip) &nbsp; · &nbsp; [SHA-256](https://github.com/KaBoom420/kmp-market-indicators/releases/download/v0.1.0/SHA256SUMS) &nbsp; · &nbsp; [Apache 2.0](LICENSE)

| Candle studies | Categories | Kotlin targets | Required exchange accounts |
| ---: | ---: | ---: | ---: |
| **102** | **7** | **8** | **0** |

## One average, two views of the current candle

```kotlin
import io.github.kaboom420.indicators.*

fun main() {
    val average = sma(3)
    average.push(10.0)
    average.push(12.0)

    println(average.preview(17.0)) // 13.0 while the candle is open
    println(average.push(14.0))    // 12.0 after the close
    println(average.count)         // 3
}
```

A replay calls `push` once per confirmed price. A live chart can call `preview` on each update and commit the final price with `push`. For exchange events, `CandleStream` also checks timestamps, rejects gaps and ignores identical repeated closes.

## Quick start

Download the **[starter ZIP](https://github.com/KaBoom420/kmp-market-indicators/releases/download/v0.1.0/kmp-market-indicators-0.1.0-starter.zip)**, [verify it](docs/testing.md#verify-a-download) and unpack it. Run the included example with JDK 21. Windows users can substitute `gradlew.bat`.

```sh
cd kmp-market-indicators-0.1.0
./gradlew -p examples run
```

The example uses bundled Maven artifacts and synthetic observations. It needs no Android SDK, API key or market connection. Gradle can download its own distribution, plugins and dependencies on the first run.

### Add to a project

Version 0.1.0 is distributed through GitHub Releases. Maven Central is pending. Copy the starter's `build/staging` directory to `vendor/indicators` at the root of your application. Add its repository to the existing repositories in `settings.gradle.kts`.

```kotlin
dependencyResolutionManagement {
    repositories {
        maven {
            url = uri("vendor/indicators")
            content { includeGroup("io.github.kaboom420") }
        }
        mavenCentral()
        google()
    }
}
```

Choose one dependency in `build.gradle.kts`.

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            api("io.github.kaboom420:kmp-market-indicators:0.1.0")
        }
    }
}
```

| Artifact in `io.github.kaboom420` | When to use it |
| --- | --- |
| `kmp-market-indicators` | Typed calculations and a searchable registry. No UI, exchange SDK or network connection required. |
| `kmp-market-indicators-api` | Small OHLCV and study interfaces for authors of charts, editors and optional plugins. |
| `kmp-market-indicators-binance` | The full library plus conversions and streaming operators for [Binance KMP Connector 0.2.0](https://github.com/KaBoom420/binance-kmp-connector). [Install both repositories](docs/binance.md). |

For a source checkout, generate the same local Maven directory with `./gradlew publishAllPublicationsToStagingRepository`. The optional exchange module has a [separate build switch](docs/binance.md#build-from-source).

## From research to a live chart

### Batch and streaming

```kotlin
import io.github.kaboom420.indicators.*

fun momentum(prices: DoubleArray): DoubleArray = rsi(14).calculate(prices)

fun spread(bars: List<Bar>): List<Double?> {
    val difference = ema(9).zip(ema(21)) { fast, slow -> fast - slow }
    return difference.onClose().calculate(bars)
}
```

A nullable result represents warm-up or missing input. The compact `DoubleArray` variant uses `Double.NaN`. Each batch starts with a fresh calculator. Replaying a history leaves the live instance unchanged.

### One line from a public WebSocket

With the [optional adapter](docs/binance.md), add a typed calculation to an existing stream.

```kotlin
val readings = updates.study(rsi(14).onClose(), intervalMillis = 900_000L)
```

Each collector gets its own running state. The [complete example](examples/src/binance/kotlin/Exchange.kt) seeds the calculation from public BTCUSDT candles and reads three live updates.

### A catalogue for user interfaces

```kotlin
val menu = Studies.find("moving averages")
val definition = requireNotNull(Studies["EMA"])
val editor = definition.open(mapOf("Length" to 9.0), Source.CLOSE)
val preview = editor.update(Bar(0L, 10.0, 12.0, 9.0, 11.0), final = false)
```

Definitions expose default parameters, valid ranges, output names, reference levels and placement. See the [complete generated catalogue](docs/catalogue.md) for all 102 entries. Additional typed functions cover confirmed pivots, custom sessions, resampling, depth, microprice, order flow and trade-by-trade profiles.

## Design choices

- **One state per series.** Use `fresh()` to isolate instruments and timeframes. Call `reset()` before replaying a corrected history.
- **Defined conventions.** Choose first-price or full-window EMA seeding, sample or population deviations and a flat-market RSI policy. [Read the formulas and edge cases](docs/calculation.md).
- **Real executions when available.** Use reported turnover for trade-weighted VWAP. Pass aggressor volume for CVD and individual trades for footprint profiles.
- **No hidden subscriptions.** The core has no account, filesystem or exchange dependency. The optional adapter transforms values and flows supplied by the caller.

## Platforms and verification

JVM 17 bytecode · Android API 26+ · Linux x64 · macOS arm64 · iOS arm64 · iOS Simulator arm64 · Kotlin/JS · Kotlin/Wasm JS

Built with Kotlin 2.5.0 and Gradle 9.8.1. [Reproduce the checks](docs/testing.md), review the [changelog](CHANGELOG.md) or [report a discrepancy](https://github.com/KaBoom420/kmp-market-indicators/issues/new/choose). Include the input observations, warm-up convention and the first differing output.

Indicator outputs describe the data you supply. They cannot establish a trading edge or guarantee a return.

## Support the project

[![GitHub Sponsors](https://img.shields.io/badge/GitHub_Sponsors-242938?logo=githubsponsors&logoColor=ff73ad&style=flat-square)](https://github.com/sponsors/KaBoom420)
[![Buy Me a Coffee](https://img.shields.io/badge/Buy_Me_a_Coffee-FFDD00?logo=buymeacoffee&logoColor=171717&style=flat-square)](https://buymeacoffee.com/kaboom420)

Feedback, reproducible bug reports and examples help keep this project useful. Sponsorship is optional. All features remain available under the same open-source license.

## License

[Apache License 2.0](LICENSE) · [Notice](NOTICE) · [Third-party notices](THIRD-PARTY-NOTICES.txt) · [Trademarks](TRADEMARKS.md)

Independent software by [KaBoom420](https://github.com/KaBoom420). Binance is a trademark of its respective owner. This project has no affiliation with Binance.
