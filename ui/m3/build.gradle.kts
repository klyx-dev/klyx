import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.koinCompiler)
    alias(libs.plugins.kotest)
}

kotlin {
    iosArm64()
    iosSimulatorArm64()
    jvm()

    android {
        androidResources.enable = true
        withDeviceTestBuilder {}.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
        namespace = "com.klyx.ui.m3"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_21
        }
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("nonAndroid") {
                withJvm()
                withIos()
            }
        }
    }

    sourceSets {
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
            implementation(libs.junit)
            implementation(libs.kotlinx.coroutines.test)
        }

        commonMain.dependencies {
            api(project(":app:shared"))
            implementation(libs.compose.components.resources)
            implementation(libs.compose.material3)
            implementation(libs.androidx.navigation3.ui)
            implementation(libs.androidx.lifecycle.viewmodelNavigation3)
            implementation(libs.kotlinx.collections.immutable)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.sonner)

            implementation(libs.sweeteditorCompose)
            implementation(libs.sweetlineCompose)

            implementation("org.jetbrains.compose.material:material-icons-core:1.5.12")
            implementation("org.jetbrains.compose.material:material-icons-extended:1.5.12")

            implementation("com.mikepenz:multiplatform-markdown-renderer:0.46.0")
            implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.46.0")
            implementation("com.mikepenz:multiplatform-markdown-renderer-code:0.46.0")
        }
    }
}

compose.resources {
    packageOfResClass = "com.klyx.ui.m3"
    nameOfResClass = "Resources"
}
