package com.klyx.ui.settings.pages

import com.klyx.ui.settings.components.SettingsPageScope

internal fun SettingsPageScope.aboutSettings(version: String) {
    group("Application") {
        info("Klyx", "A multiplatform code editor", version)
        info("Source code", value = "github.com/klyx-dev/klyx")
    }
}
