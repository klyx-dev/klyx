package com.klyx.ui.settings.pages

import com.klyx.platform.Platform
import com.klyx.platform.currentPlatform
import com.klyx.runtime.settings.Settings
import com.klyx.ui.settings.components.*

internal fun SettingsPageScope.languageServerSettings(s: Settings, update: ((Settings) -> Settings) -> Unit) {
    if (currentPlatform == Platform.ANDROID) {
        group("Termux") {
            toggle("Hide permission prompt", "Do not ask again for Termux command permission", s.hideTermuxPermissionPrompt) { value ->
                update { it.copy(hideTermuxPermissionPrompt = value) }
            }
        }
    }
    group("Custom servers") {
        custom("Manage custom language servers") {
            CustomServersEditor(s.customLspServers, update)
        }
    }
}
