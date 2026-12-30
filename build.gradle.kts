import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask
import org.koin.compiler.plugin.KoinGradleExtension

plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.koinCompiler) apply false
}

subprojects {
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions {
            allWarningsAsErrors = true

            freeCompilerArgs.addAll(
                "-Wextra",
                "-Xcollection-literals",
                "-Xconsistent-data-class-copy-visibility", // generates copy() with the same visibility as the constructor
                "-Xexplicit-context-arguments",
                "-Xname-based-destructuring=complete",
                "-Xrender-internal-diagnostic-names",
                "-Xreturn-value-checker=full",
                "-Xwarning-level=OVERRIDE_DEPRECATION:error",
                "-Xwarning-level=REDUNDANT_ELSE_IN_WHEN:error",
                "-Xwarning-level=UNCHECKED_CAST:error", // At least suppress + explain why it's safe (where the check happened)
                "-Xwarning-level=UNUSED_VARIABLE:error",
                "-Xwarning-level=REDUNDANT_VISIBILITY_MODIFIER:disabled"
            )

            optIn.addAll(
                "kotlin.contracts.ExperimentalContracts",
                "kotlin.time.ExperimentalTime"
            )
        }
    }

    pluginManager.withPlugin("io.insert-koin.compiler.plugin") {
        extensions.configure<KoinGradleExtension> {
            versionCheckSeverity = "info"
            logSeverity = "info"
        }
    }

    pluginManager.withPlugin("com.android.library") {
        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
            filter {
                isFailOnNoMatchingTests = false
            }
        }
    }
}
