package com.klyx.core.resources

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.klyx.resources.Resources
import com.klyx.resources.fira_code_regular
import com.klyx.resources.geist_mono_regular
import com.klyx.resources.hack_regular
import com.klyx.resources.jetbrains_mono_regular
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource

enum class FontOption(
    val id: String,
    val label: String,
    val resource: FontResource
) {
    JetBrainsMono("jetbrains_mono", "JetBrains Mono", Resources.font.jetbrains_mono_regular),
    FiraCode("fira_code", "Fira Code", Resources.font.fira_code_regular),
    Hack("hack", "Hack", Resources.font.hack_regular),
    GeistMono("geist_mono", "Geist Mono", Resources.font.geist_mono_regular);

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
