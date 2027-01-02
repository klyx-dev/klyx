import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.koinCompiler)
}

fun git(vararg args: String) = providers.exec {
    workingDir = rootProject.projectDir
    commandLine("git", *args)
}.standardOutput.asText.get().trim().takeIf { it.isNotBlank() }

fun escape(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"")

val gitCommit = git("rev-parse", "HEAD")
    ?: System.getenv("GITHUB_SHA")
    ?: System.getenv("CI_COMMIT_SHA")
    ?: "unknown"

val gitShortCommit = git("rev-parse", "--short", "HEAD") ?: "unknown"

val gitBranch = git("branch", "--show-current")
    ?: System.getenv("GITHUB_REF_NAME")
    ?: System.getenv("CI_COMMIT_REF_NAME")
    ?: "unknown"

android {
    namespace = "com.klyx.core"

    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()

        buildConfigField("String", "COMMIT", "\"${escape(gitCommit)}\"")
        buildConfigField("String", "SHORT_COMMIT", "\"${escape(gitShortCommit)}\"")
        buildConfigField("String", "BRANCH", "\"${escape(gitBranch)}\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    api(libs.androidx.compose.material3.adaptive)

    api(platform(libs.koin.bom))
    api(libs.koin.core)
    api(libs.koin.annotations)
    api(libs.koin.compose)
    api(libs.koin.composeViewmodel)

    api(libs.kotlinx.io.core)
    api(libs.androidx.activity.compose)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.core)

    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
}
