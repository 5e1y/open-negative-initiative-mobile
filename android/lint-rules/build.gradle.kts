// The app's own Lint checks, run by `lintDebug` through the app's `lintChecks`.
plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    // The Lint API of AGP 8.7.3: Lint loads the checks into its own runtime, so nothing of it is packaged.
    compileOnly("com.android.tools.lint:lint-api:31.7.3")
    testImplementation("com.android.tools.lint:lint-api:31.7.3")
    testImplementation("com.android.tools.lint:lint-tests:31.7.3")
    testImplementation("junit:junit:4.13.2")
}

tasks.jar {
    manifest { attributes("Lint-Registry-v2" to "fr.courtillon.onimobile.lint.Registry") }
}
