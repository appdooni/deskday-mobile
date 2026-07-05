plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

val deskdayVersion: String = property("deskday.version") as String

/** 1.2.3 → 10203, so every semantic version maps to a increasing code. */
fun versionCodeOf(version: String): Int {
    val (major, minor, patch) = version.split(".").map { it.toInt() }
    return major * 10_000 + minor * 100 + patch
}

android {
    namespace = "com.appdoon.deskday"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.appdoon.deskday"
        minSdk = 26
        targetSdk = 35
        versionCode = versionCodeOf(deskdayVersion)
        versionName = deskdayVersion
    }

    buildTypes {
        release {
            // Distributed outside Play as a direct download; signed with the
            // debug key so the APK installs without a managed keystore.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    // ActivityResult lint (InvalidFragmentVersionForActivityResult) requires
    // a Fragment release newer than the one activity-compose pulls in.
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.play.services.location)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.datetime)
}
