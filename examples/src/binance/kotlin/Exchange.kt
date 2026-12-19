import io.github.kaboom420.binance.BinanceClient
import io.github.kaboom420.binance.Interval
import io.github.kaboom420.binance.Symbol
import io.github.kaboom420.indicators.*
import io.github.kaboom420.indicators.binance.*
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Public USDⓈ-M candles. No API key, account endpoints, order placement or user data streams. */
fun main() = runBlocking {
    BinanceClient().use { client ->
        val futures = client.usdFutures
        withTimeout(60_000) {
            val symbol = Symbol("BTCUSDT")
            val recent = futures.market.candles(symbol, Interval.M15, limit = 100).data
            // Discard the newest REST candle. It may still be forming.
            val seed = recent.dropLast(1)
            val volumePrice = vwap(VolumePrice.TRADED)
            seed.forEach { volumePrice.push(it.toBar()) }
            println("VWAP over the loaded part of the latest UTC day = ${volumePrice.last}")
            futures.streams.candles(symbol, Interval.M15)
                .study(rsi(14).onClose(), intervalMillis = 900_000L, seed = seed)
                .take(3)
                .collect { (event, value, count) ->
                    check(value != null && value in 0.0..100.0)
                    println("${event.symbol}  closed=${event.closed}  committed=$count  RSI=$value")
                }
        }
    }
}
