# Verification · 0.3.0

[Home](../README.md) · [Calculation rules](calculation.md) · [Study catalogue](catalogue.md) · [Contributing](../CONTRIBUTING.md)

## Verify a download

Download [SHA256SUMS](https://github.com/KaBoom420/kmp-market-indicators/releases/download/v0.3.0/SHA256SUMS) and the desired archive from [the same release](https://github.com/KaBoom420/kmp-market-indicators/releases/tag/v0.3.0). Run the check in the download directory before extracting the archive.

```sh
# Linux
sha256sum --check --ignore-missing SHA256SUMS
# macOS, with both ZIPs
shasum -a 256 -c SHA256SUMS
```

When switching versions in a checkout, move the old `.market-deps` directory aside before running the bootstrap script again. It will verify every new download against its pinned checksum.

A GitHub-generated source ZIP lacks staged binaries. Use the starter ZIP to consume the prebuilt release. Its `build/staging` directory contains three root artifacts and their platform variants in Maven layout. The separate Dokka archive has a landing page for all three references.

## Reproduce the build

Use JDK 21, the included Gradle 9.8.1 wrapper and Android SDK platform 37. Set `ANDROID_HOME` for source builds. The independent consumer example needs only JDK 21. Android requires API 26 or higher. Linux native checks use x64. The Apple tests require Apple Silicon and Xcode.

```sh
# Independent core and contract, no connector
./gradlew check
# Release build with the optional adapter
python3 tools/bootstrap.py
./gradlew -PwithBinance=true check dokkaGenerate publishAllPublicationsToStagingRepository
python3 tools/verify_publication.py
./gradlew -p examples run
./gradlew -p examples run --args="--catalogue"
```

`tools/bootstrap.py` uses the standard library only. It pins the [Binance KMP Connector 0.3.0 starter](https://github.com/KaBoom420/binance-kmp-connector/releases/tag/v0.3.0) by SHA-256. Unzip the connector yourself only if you prefer to set up your Maven repository manually. No GitHub token or API key is required. A browser executable is needed for Karma tests. Set `CHROME_BIN` if it is outside the standard search path.

`check` runs supported targets on the host. Android instrumentation and Apple checks are separate. A Linux run alone cannot validate all platforms.

```sh
./gradlew -PwithBinance=true jvmTest testAndroidHostTest linuxX64Test
./gradlew -PwithBinance=true jsNodeTest jsBrowserTest wasmJsNodeTest wasmJsBrowserTest
./gradlew -PwithBinance=true connectedAndroidDeviceTest
# Apple Silicon
./gradlew -PwithBinance=true macosArm64Test iosSimulatorArm64Test compileKotlinIosArm64
```

## Release checks

| Platform | Checks run | Scope |
| --- | ---: | --- |
| JVM on Linux and macOS | 27 each | 21 core, 5 adapter and a JVM discovery test |
| Android host | 26 | Shared core and adapter |
| Android emulator, API 34 x86_64 | 26 | Instrumented test APKs |
| Linux x64 and macOS arm64 | 26 each | Kotlin/Native executables |
| iOS arm64 simulator | 26 | Native test executables on a simulator |
| iOS arm64 device target | Compile only | Physical hardware was not tested |
| Kotlin/JS | 26 each | Node.js and headless Chrome |
| Kotlin/Wasm JS | 26 each | Node.js and headless Chrome |

The four registry tests iterate across many definitions. They do not prove numerical equivalence with every external chart vendor. [CatalogueTest](../src/commonTest/kotlin/io/github/kaboom420/indicators/CatalogueTest.kt) exercises default definitions, replacements, independent state, flat prices and empty volume. [ReferenceTest](../src/commonTest/kotlin/io/github/kaboom420/indicators/ReferenceTest.kt) compares rolling calculations to direct window recomputation, checks high-offset prices, Wilder averages and pivot timing. [StreamTest](../src/commonTest/kotlin/io/github/kaboom420/indicators/StreamTest.kt) covers timestamps, resampling, turnover, aggressor volume, quotes and tick profiles.

The [adapter suite](../kmp-market-indicators-binance/src/commonTest/kotlin/io/github/kaboom420/indicators/binance/BinanceAdapterTest.kt) uses recorded shapes with synthetic numbers. The [public smoke example](binance.md#quick-run) was run separately on the JVM against BTCUSDT. It received 99 seed bars and three provisional events. The committed count stayed at 99. Exchange access depends on region and provider policies.

## Reviewing changes

Run `./gradlew -PwithBinance=true updateKotlinAbi` only for intended public API changes. Review all affected ABI dumps. Regenerate the catalogue from the staged JVM artifacts using `./gradlew -p examples run --args="--catalogue --write"`. Run the verifier again. It checks POM data, metadata, source and documentation jars, notices, variant URLs, checksums and local build paths.
