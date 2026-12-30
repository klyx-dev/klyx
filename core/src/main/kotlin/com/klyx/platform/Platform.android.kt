package com.klyx.platform

import android.os.Build
import java.io.File

val currentOperatingSystem = OperatingSystem.Android

val currentPlatform = Platform.ANDROID

val currentArchitecture: Architecture
    get() = when (Build.SUPPORTED_ABIS.firstOrNull()) {
        "arm64-v8a" -> Architecture.Arm64
        "armeabi-v7a" -> Architecture.Arm32
        "x86_64" -> Architecture.X64
        "x86" -> Architecture.X86
        else -> Architecture.Unknown
    }

fun getenv(name: String): String? = System.getenv(name)

val systemPathSeparator: Char = File.pathSeparatorChar
