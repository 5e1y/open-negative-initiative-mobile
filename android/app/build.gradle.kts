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
        // Rises with every CI run, above the hand's builds, so a newer APK installs over the last one.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.let { 1000 + it.toInt() } ?: 45
        versionName = "0.9.20"
        ndk { abiFilters += "arm64-v8a" }
        // The instrumented checks, on the owner's phone alone: what only the real surface shows.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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

    // R8 shrinks it; src/main/baseline-prof.txt, installed by profileinstaller, compiles the hot paths ahead of time.
    // Signed with the debug key, so it installs over the debug build.
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
        // The APK of a change to try on the phone: the release, but for R8, which reads the whole app again at each edit.
        create("day") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    // The app's own checks fail the build: the desktop's palette or a teal read outside DS.kt is an error.
    lint { error += setOf("DesktopPalette", "DesktopTeal") }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    // The specimen's preview, debug builds only: nothing of it ships in a release.
    debugImplementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("net.java.dev.jna:jna:5.15.0@aar")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // Installs the Baseline Profile on a sideloaded APK, where no store compiles it.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    lintChecks(project(":lint-rules"))
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    // The model's coroutines held on a dispatcher never run in the screenshots, so no call reaches the engine.
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

// The screenshots' accent guard reads their pixels through java.awt, which android.jar lacks: unit tests see the JDK.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    if (name.endsWith("UnitTestKotlin")) compilerOptions.noJdk.set(false)
}

// The specimen, both waves' shelves, is one frame thousands of pixels tall, held several times over as Paparazzi compresses it.
// The classes run side by side, a core left to the machine.
tasks.withType<Test>().configureEach {
    maxHeapSize = "3g"
    maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 4)
}

// The release's own lint reads the whole app again: what is published runs it, not a change to try.
tasks.configureEach {
    if (name.startsWith("lintVital") && name.endsWith("Day")) enabled = false
}
