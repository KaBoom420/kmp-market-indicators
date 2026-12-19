pluginManagement {
    repositories { mavenCentral(); gradlePluginPortal() }
}

dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven { url = uri("../build/staging") } }
            filter { includeModuleByRegex("io\\.github\\.kaboom420", "kmp-market-indicators(-.*)?") }
        }
        exclusiveContent {
            forRepository { maven { url = uri("../.market-deps/binance-kmp-connector") } }
            filter { includeModuleByRegex("io\\.github\\.kaboom420", "binance-kmp-connector(-.*)?") }
        }
        mavenCentral()
    }
}

rootProject.name = "market-indicators-examples"
