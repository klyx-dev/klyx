package com.klyx.ui.theme

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import com.klyx.platform.PlatformContext

@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
internal actual val supportsDynamicColor: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

actual fun dynamicDarkColorScheme(
    context: PlatformContext,
    fallback: ColorScheme
): ColorScheme {
    return if (supportsDynamicColor) {
        dynamicDarkColorScheme(context)
    } else {
        fallback
    }
}

actual fun dynamicLightColorScheme(
    context: PlatformContext,
    fallback: ColorScheme
): ColorScheme {
    return if (supportsDynamicColor) {
        dynamicLightColorScheme(context)
    } else {
        fallback
    }
}
