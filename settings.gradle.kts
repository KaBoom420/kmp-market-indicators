pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com\\.google.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven { url = uri(".market-deps/binance-kmp-connector") } }
            filter { includeModuleByRegex("io\\.github\\.kaboom420", "binance-kmp-connector(-.*)?") }
        }
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com\\.google\\.testing.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "kmp-market-indicators"

include(":kmp-market-indicators-api")

// The independent core and catalogue API build without any exchange library.
if (providers.gradleProperty("withBinance").orNull == "true") {
    include(":kmp-market-indicators-binance")
}
