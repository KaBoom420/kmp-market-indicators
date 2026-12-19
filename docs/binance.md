# Optional Binance adapter

[Home](../README.md) · [Runnable example](../examples/src/binance/kotlin/Exchange.kt) · [Connector v0.3.0](https://github.com/KaBoom420/binance-kmp-connector/releases/tag/v0.3.0)

The independent indicators work with any data source. The optional module accepts public market models from Binance KMP Connector and returns the same typed indicator inputs. It does not create clients, open sockets, supply credentials or access an exchange account.

## Quick run

Starting in the unpacked indicator starter with JDK 21 and Python 3.9 or later, run the following commands. The first downloads the [public connector starter](https://github.com/KaBoom420/binance-kmp-connector/releases/tag/v0.3.0), checks its pinned SHA-256 and extracts only the local Maven repository. Pass `--archives /path/to/downloads` to use an existing ZIP instead.

```sh
python3 tools/bootstrap.py
./gradlew -p examples -PwithBinance=true run
```

The example requests BTCUSDT on 15-minute USDⓈ-M candles. It drops the newest REST observation, seeds RSI from completed bars, reads three WebSocket updates and closes the client. A provider restriction or connection failure may prevent the public example from running.

## Add to an application

Copy `build/staging` and `.market-deps/binance-kmp-connector` to `vendor/indicators` and `vendor/connector` in the consumer root. Keep the existing repositories for public dependencies.

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        maven { url = uri("vendor/indicators") }
        maven { url = uri("vendor/connector") }
        mavenCentral()
        google()
    }
}
```

```kotlin
// build.gradle.kts
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.kaboom420:kmp-market-indicators-binance:0.3.0")
        }
    }
}
```

The adapter brings the calculation library and connector transitively. Its source is in [Adapter.kt](../kmp-market-indicators-binance/src/commonMain/kotlin/io/github/kaboom420/indicators/binance/Adapter.kt).

## Collect updates

```kotlin
import io.github.kaboom420.binance.CandleUpdate
import io.github.kaboom420.indicators.*
import io.github.kaboom420.indicators.binance.*
import kotlinx.coroutines.flow.Flow

suspend fun consume(updates: Flow<CandleUpdate>) {
    updates.study(rsi(14).onClose(), intervalMillis = 900_000L).collect { reading ->
        if (reading.update.closed) println(reading.value)
    }
}
```

Use a separate collection for each symbol and interval. The adapter ignores seed bars at or after the first live open time. Supply confirmed closes for all earlier bars. If a candle rolls over between the REST call and the subscription, an earlier REST value may still be provisional. The example drops the newest REST observation to avoid committing such a value. With a fixed interval, a gap will stop collection. Fetch the missing closes, then restart with the corrected history. Identical duplicate closes do not emit another result.

| Conversion | Purpose |
| --- | --- |
| `Candle.toBar()` | Linear OHLC, base volume, quote turnover and taker-buy volume |
| `BookTicker.toQuote()` | Spread, midpoint, microprice and top-level imbalance |
| `BookLevel.toLevel()` | Positive standing book levels |
| `Depth.imbalance(5)` | Five complete levels on each side, ordered best first |
| `Trade.toPrint(tickSize)`, `AggregateTrade.toPrint(tickSize)` | Integer tick and aggressor side. A buyer acting as maker means the seller initiated the trade |

For tick conversion use the instrument's actual tick size. Off-tick prices and scaled coefficients outside positive 64-bit range are rejected. The adapter interprets linear contract volumes. Normalize inverse contract and contract-count units separately. Preserve the source decimals for financial records.

## Build from source

```sh
python3 tools/bootstrap.py
./gradlew -PwithBinance=true check dokkaGenerate publishAllPublicationsToStagingRepository
```

The default build contains only the core and its public interfaces. The adapter is included in the release starter. To use the full build from a checkout, pass `-PwithBinance=true` to every relevant Gradle invocation.

[Official kline stream](https://developers.binance.com/en/docs/catalog/core-trading-derivatives-trading-usd-s-m-futures/api/ws-streams/market#kline-candlestick-streams) · [Official market data](https://developers.binance.com/en/docs/catalog/core-trading-derivatives-trading-usd-s-m-futures/api/rest-api/market-data) · [Trademark notice](../TRADEMARKS.md)
