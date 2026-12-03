package com.klyx.ui.theme

import androidx.compose.material3.ColorScheme
import com.klyx.platform.PlatformContext

internal expect val supportsDynamicColor: Boolean

expect fun dynamicDarkColorScheme(context: PlatformContext, fallback: ColorScheme): ColorScheme

expect fun dynamicLightColorScheme(context: PlatformContext, fallback: ColorScheme): ColorScheme
