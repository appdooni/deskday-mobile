import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

val deskdayVersion: String = property("deskday.version") as String
val deskdayAuthor: String = property("deskday.author") as String

// Bake the semantic version and author into a generated source file so the
// About screen can show them on every platform.
val generateBuildInfo = tasks.register("generateBuildInfo") {
    val outDir = layout.buildDirectory.dir("generated/buildinfo/kotlin")
    inputs.property("version", deskdayVersion)
    inputs.property("author", deskdayAuthor)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().file("com/appdoon/deskday/BuildInfo.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package com.appdoon.deskday

            /** Generated from gradle.properties — do not edit. */
            object BuildInfo {
                const val VERSION = "$deskdayVersion"
                const val AUTHOR = "$deskdayAuthor"
            }
            """.trimIndent() + "\n",
        )
    }
}

kotlin {
    androidTarget()

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    jvmToolchain(17)

    sourceSets {
        commonMain {
            kotlin.srcDir(generateBuildInfo)
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation(compose.ui)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.datetime)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
            }
        }
        androidMain {
            dependencies {
                implementation(libs.kotlinx.coroutines.android)
            }
        }
    }
}

android {
    namespace = "com.appdoon.deskday.shared"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
    }
}
