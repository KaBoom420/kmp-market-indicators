import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import org.jetbrains.kotlin.gradle.tasks.Kotlin2JsCompile
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeCompile

plugins {
    alias(libs.plugins.kmp)
    alias(libs.plugins.android)
    alias(libs.plugins.dokka)
    alias(libs.plugins.maven)
}

group = "io.github.kaboom420"
version = "0.1.0"

kotlin {
    explicitApi()
    compilerOptions { allWarningsAsErrors.set(true) }
    @OptIn(ExperimentalAbiValidation::class)
    abiValidation()
    jvmToolchain(21)
    jvm { compilerOptions.jvmTarget.set(JvmTarget.JVM_17) }
    android {
        namespace = "io.github.kaboom420.indicators.binance"
        compileSdk = 37
        minSdk = 26
        withHostTest {}
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
        compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
    }
    js { browser(); nodejs() }
    linuxX64()
    macosArm64()
    wasmJs { browser(); nodejs() }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":"))
            api("io.github.kaboom420:binance-kmp-connector:0.2.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
        getByName("androidDeviceTest").dependencies { implementation(libs.android.runner) }
    }
}

// Keep local paths out of JS, Wasm and native artifacts and their source maps.
val relativeSources = "-Xklib-relative-path-base=${layout.projectDirectory.asFile.absolutePath}"
tasks.withType<KotlinNativeCompile>().configureEach { compilerOptions.freeCompilerArgs.add(relativeSources) }
tasks.withType<Kotlin2JsCompile>().configureEach { compilerOptions.freeCompilerArgs.add(relativeSources) }

val repositoryUrl = "https://github.com/KaBoom420/kmp-market-indicators"

dokka {
    moduleName.set("KMP Market Indicators for Binance")
    moduleVersion.set(project.version.toString())
    dokkaPublications.configureEach {
        failOnWarning.set(true)
        suppressInheritedMembers.set(true)
        suppressObviousFunctions.set(true)
    }
    dokkaSourceSets.configureEach {
        reportUndocumented.set(true)
        sourceLink {
            localDirectory.set(layout.projectDirectory.dir("src"))
            remoteUrl.set(uri("$repositoryUrl/blob/v${project.version}/kmp-market-indicators-binance/src"))
            remoteLineSuffix.set("#L")
        }
    }
    dokkaSourceSets.named("commonMain") {
        includes.from("docs/module.md")
    }
}

val projectNotices = listOf("LICENSE", "NOTICE", "TRADEMARKS.md", "THIRD-PARTY-NOTICES.txt")
val documentationNotices = projectNotices.map { rootProject.layout.projectDirectory.file(it).asFile to it }
val documentationFolder = layout.buildDirectory.dir("dokka/html")
tasks.named("dokkaGeneratePublicationHtml") {
    inputs.files(documentationNotices.map { it.first })
    doLast {
        for ((file, path) in documentationNotices) {
            file.copyTo(documentationFolder.get().file(path).asFile, overwrite = true)
        }
    }
}

tasks.withType<Jar>().configureEach {
    if (name == "jvmJar" || name.endsWith("SourcesJar") || name.endsWith("DokkaJavadocJar")) {
        from(projectNotices.map { rootProject.file(it) }) { into("META-INF") }
    }
}

mavenPublishing {
    coordinates(project.group.toString(), project.name, project.version.toString())
    if (providers.gradleProperty("central").orNull == "true") {
        publishToMavenCentral()
        signAllPublications()
    }
    pom {
        name.set("KMP Market Indicators for Binance")
        description.set("Optional Kotlin Flow adapters for Binance KMP Connector candles, trades and order books.")
        url.set(repositoryUrl)
        licenses {
            license {
                name.set("Apache License, Version 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("repo")
            }
        }
        developers {
            developer {
                id.set("KaBoom420")
                name.set("KaBoom420")
                url.set("https://github.com/KaBoom420")
            }
        }
        scm {
            url.set(repositoryUrl)
            connection.set("scm:git:$repositoryUrl.git")
            developerConnection.set("scm:git:ssh://git@github.com/KaBoom420/kmp-market-indicators.git")
        }
    }
}

publishing {
    repositories {
        maven {
            name = "staging"
            url = rootProject.layout.buildDirectory.dir("staging").get().asFile.toURI()
        }
    }
}
