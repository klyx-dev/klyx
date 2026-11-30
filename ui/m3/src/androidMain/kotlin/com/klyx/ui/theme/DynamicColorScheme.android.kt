package com.klyx.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import com.klyx.platform.PlatformContext

actual fun dynamicDarkColorScheme(
    context: PlatformContext,
    fallback: ColorScheme
): ColorScheme {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        fallback
    }
}

actual fun dynamicLightColorScheme(
    context: PlatformContext,
    fallback: ColorScheme
): ColorScheme {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicLightColorScheme(context)
    } else {
        fallback
    }
}
