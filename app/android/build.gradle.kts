import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.koinCompiler)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.koin.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.serialization.protobuf)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlin.testJunit)

    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

val signingProperties = project.file("sign.properties").takeIf { it.isFile }?.let { file ->
    Properties().apply { file.inputStream().use(::load) }
}

android {
    namespace = "com.klyx"

    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    flavorDimensions += "design"

    productFlavors {
        create("classic") {
            dimension = "design"
            versionNameSuffix = "-classic"
            manifestPlaceholders["predictiveBackEnabled"] = "false"
        }

        create("m3") {
            dimension = "design"
            applicationIdSuffix = ".m3"
            versionNameSuffix = "-m3"
            manifestPlaceholders["predictiveBackEnabled"] = "true"
        }
    }

    defaultConfig {
        applicationId = "com.klyx"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = providers.gradleProperty("klyxVersionCode").map { it.toInt() }.getOrElse(1)
        versionName = providers.gradleProperty("klyxVersionName").getOrElse("0.1.0-alpha.1")

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    signingConfigs {
        create("release") {
            if (signingProperties != null) {
                storeFile = File(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

fun DependencyHandler.classicImplementation(dependencyNotation: Any): Dependency? =
    add("classicImplementation", dependencyNotation)

fun DependencyHandler.m3Implementation(dependencyNotation: Any): Dependency? =
    add("m3Implementation", dependencyNotation)

dependencies {
    classicImplementation(project(":ui:classic"))
    m3Implementation(project(":ui:m3"))
}
