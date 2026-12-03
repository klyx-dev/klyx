package com.klyx.ui.theme

import androidx.compose.material3.ColorScheme
import com.klyx.platform.PlatformContext

internal actual val supportsDynamicColor = false

actual fun dynamicDarkColorScheme(context: PlatformContext, fallback: ColorScheme) = fallback

actual fun dynamicLightColorScheme(context: PlatformContext, fallback: ColorScheme) = fallback
