package com.klyx.ui.settings.pages

import com.klyx.runtime.settings.Settings
import com.klyx.ui.settings.components.SettingsPageScope

internal fun SettingsPageScope.generalSettings(s: Settings, update: ((Settings) -> Settings) -> Unit) {
    group("Startup") {
        toggle("Restore previous session", "Reopen your previous workspace and documents", s.restorePreviousSession) { value ->
            update { it.copy(restorePreviousSession = value) }
        }
    }
}
