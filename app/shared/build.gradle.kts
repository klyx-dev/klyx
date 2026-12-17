import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotest)
    alias(libs.plugins.koinCompiler)
}

kotlin {
    iosArm64()
    iosSimulatorArm64()
    jvm()

    android {
        namespace = "com.klyx.app.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_21
        }
        withHostTest {}
    }

    sourceSets {
        androidMain {
            kotlin.srcDir("src/previewServer/kotlin")

            dependencies {
                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.browser)
                implementation(libs.ktor.serverCio)
            }
        }

        jvmTest {
            kotlin.srcDir("src/previewServer/kotlin")
            dependencies { implementation(libs.ktor.serverCio) }
        }

        commonMain.dependencies {
            api(project(":core"))
            api(project(":runtime"))
            api(project(":lsp"))
            api(libs.sweetlineCompose)
            implementation(libs.compose.material3)
            implementation(libs.kotlinx.serialization.json)
        }
    }
}
