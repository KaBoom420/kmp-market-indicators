plugins {
    kotlin("jvm") version "2.5.0"
    application
}

val withBinance = providers.gradleProperty("withBinance").orNull == "true"

kotlin {
    jvmToolchain(21)
    compilerOptions { allWarningsAsErrors.set(true) }
    if (withBinance) sourceSets.main { kotlin.srcDir("src/binance/kotlin") }
}

dependencies {
    implementation("io.github.kaboom420:kmp-market-indicators:0.3.0")
    if (withBinance) implementation("io.github.kaboom420:kmp-market-indicators-binance:0.3.0")
}

application { mainClass.set(if (withBinance) "ExchangeKt" else "MainKt") }
