package com.klyx.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.klyx.R

private fun googleSansFlex(
    weight: FontWeight,
    grade: Float = 0f,
    roundness: Float = 0f
): Font = Font(
    resId = R.font.google_sans_flex,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("GRAD", grade),
        FontVariation.Setting("ROND", roundness),
    )
)

val GoogleSansFlexFontFamily = FontFamily(
    googleSansFlex(FontWeight.Normal),
    googleSansFlex(FontWeight.Medium),
    googleSansFlex(FontWeight.SemiBold),
    googleSansFlex(FontWeight.Bold),
)

private fun jetBrainsMono(weight: FontWeight, style: FontStyle = FontStyle.Normal): Font {
    val resId = if (style == FontStyle.Italic) {
        R.font.jetbrains_mono_italic
    } else {
        R.font.jetbrains_mono
    }
    return Font(
        resId = resId,
        weight = weight,
        style = style,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight.weight),
        ),
    )
}

val JetBrainsMonoFontFamily = FontFamily(
    jetBrainsMono(FontWeight.Normal),
    jetBrainsMono(FontWeight.Medium),
    jetBrainsMono(FontWeight.SemiBold),
    jetBrainsMono(FontWeight.Bold),
    jetBrainsMono(FontWeight.Normal, FontStyle.Italic),
    jetBrainsMono(FontWeight.Bold, FontStyle.Italic),
)

private val defaultTypography = Typography()

val AppTypography = Typography(
    displayLarge = defaultTypography.displayLarge.copy(fontFamily = GoogleSansFlexFontFamily),
    displayMedium = defaultTypography.displayMedium.copy(fontFamily = GoogleSansFlexFontFamily),
    displaySmall = defaultTypography.displaySmall.copy(fontFamily = GoogleSansFlexFontFamily),
    headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = GoogleSansFlexFontFamily),
    headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = GoogleSansFlexFontFamily),
    headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = GoogleSansFlexFontFamily),
    titleLarge = defaultTypography.titleLarge.copy(fontFamily = GoogleSansFlexFontFamily),
    titleMedium = defaultTypography.titleMedium.copy(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
    ),
    titleSmall = defaultTypography.titleSmall.copy(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
    ),
    bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = GoogleSansFlexFontFamily),
    bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = GoogleSansFlexFontFamily),
    bodySmall = defaultTypography.bodySmall.copy(fontFamily = GoogleSansFlexFontFamily),
    labelLarge = defaultTypography.labelLarge.copy(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = defaultTypography.labelMedium.copy(fontFamily = GoogleSansFlexFontFamily),
    labelSmall = defaultTypography.labelSmall.copy(fontFamily = GoogleSansFlexFontFamily),
)
