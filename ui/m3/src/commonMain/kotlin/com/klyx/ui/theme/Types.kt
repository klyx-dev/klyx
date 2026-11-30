package com.klyx.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.klyx.ui.m3.Resources
import com.klyx.ui.m3.inter
import com.klyx.ui.m3.manrope
import org.jetbrains.compose.resources.Font

@Composable
fun rememberAppTypography(): Typography {
    val display = displayFontFamily()
    val body = bodyFontFamily()

    val baseline = Typography()

    return remember {
        Typography(
            displayLarge = baseline.displayLarge.copy(fontFamily = display),
            displayMedium = baseline.displayMedium.copy(fontFamily = display),
            displaySmall = baseline.displaySmall.copy(fontFamily = display),
            headlineLarge = baseline.headlineLarge.copy(fontFamily = display),
            headlineMedium = baseline.headlineMedium.copy(fontFamily = display),
            headlineSmall = baseline.headlineSmall.copy(fontFamily = display),
            titleLarge = baseline.titleLarge.copy(fontFamily = display),
            titleMedium = baseline.titleMedium.copy(fontFamily = display),
            titleSmall = baseline.titleSmall.copy(fontFamily = display),
            bodyLarge = baseline.bodyLarge.copy(fontFamily = body),
            bodyMedium = baseline.bodyMedium.copy(fontFamily = body),
            bodySmall = baseline.bodySmall.copy(fontFamily = body),
        )
    }
}

@Composable
fun bodyFontFamily(): FontFamily = FontFamily(
    Font(Resources.font.inter, FontWeight.W100),
    Font(Resources.font.inter, FontWeight.W200),
    Font(Resources.font.inter, FontWeight.W300),
    Font(Resources.font.inter, FontWeight.W400),
    Font(Resources.font.inter, FontWeight.W500),
    Font(Resources.font.inter, FontWeight.W600),
    Font(Resources.font.inter, FontWeight.W700),
    Font(Resources.font.inter, FontWeight.W800),
    Font(Resources.font.inter, FontWeight.W900),
)

@Composable
fun displayFontFamily(): FontFamily = FontFamily(
    Font(Resources.font.manrope, FontWeight.W100),
    Font(Resources.font.manrope, FontWeight.W200),
    Font(Resources.font.manrope, FontWeight.W300),
    Font(Resources.font.manrope, FontWeight.W400),
    Font(Resources.font.manrope, FontWeight.W500),
    Font(Resources.font.manrope, FontWeight.W600),
    Font(Resources.font.manrope, FontWeight.W700),
    Font(Resources.font.manrope, FontWeight.W800),
    Font(Resources.font.manrope, FontWeight.W900),
)
