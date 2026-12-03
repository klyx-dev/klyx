package com.klyx.ui.settings.pages

import com.klyx.runtime.settings.Settings
import com.klyx.runtime.settings.ThemeMode
import com.klyx.ui.settings.components.SettingsPageScope
import com.klyx.ui.theme.supportsDynamicColor

internal fun SettingsPageScope.appearanceSettings(s: Settings, update: ((Settings) -> Settings) -> Unit) {
    group("Theme") {
        dropdown("Theme mode", value = s.themeMode, options = ThemeMode.entries, label = { it.name }) { value ->
            update { it.copy(themeMode = value) }
        }
        if (supportsDynamicColor) {
            toggle("Dynamic color", "Use colors from your Android wallpaper", checked = s.dynamicColor) { value ->
                update { it.copy(dynamicColor = value) }
            }
        }
    }
}
