plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi")
}

android {
    namespace = "fr.courtillon.onimobile"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.courtillon.onimobile"
        // Environment.isExternalStorageManager and MANAGE_EXTERNAL_STORAGE exist from Android 11, and wgpu's swapchain waits for ever below it.
        minSdk = 30
        targetSdk = 35
        // Rises with every CI run, so a newer APK installs over the last one.
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "12").toInt()
        versionName = "0.3.9"
        ndk { abiFilters += "arm64-v8a" }
    }

    // The engine's library is read in place, never extracted twice.
    packaging {
        jniLibs.useLegacyPackaging = false
    }

    // One committed debug key, so each build installs over the previous one and keeps the pairing.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("net.java.dev.jna:jna:5.15.0@aar")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
    // The model's coroutines held on a dispatcher never run in the screenshots, so no call reaches the engine.
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
