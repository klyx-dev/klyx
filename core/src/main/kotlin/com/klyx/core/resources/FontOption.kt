package com.klyx.core.resources

import androidx.annotation.FontRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.klyx.core.R

enum class FontOption(
    val id: String,
    val label: String,
    @param:FontRes val resource: Int
) {
    JetBrainsMono("jetbrains_mono", "JetBrains Mono", R.font.jetbrains_mono_regular),
    FiraCode("fira_code", "Fira Code", R.font.fira_code_regular),
    Hack("hack", "Hack", R.font.hack_regular),
    GeistMono("geist_mono", "Geist Mono", R.font.geist_mono_regular);

    @Composable
    fun family(): FontFamily = FontFamily(
        Font(resource, FontWeight.Normal),
        Font(resource, FontWeight.Medium),
        Font(resource, FontWeight.SemiBold),
    )

    companion object {
        val Default = JetBrainsMono

        fun fromId(id: String?): FontOption {
            if (id.isNullOrBlank()) return Default
            return entries.firstOrNull { it.id == id } ?: Default
        }
    }
}
