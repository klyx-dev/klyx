package com.klyx.ui.settings.pages

import com.klyx.runtime.settings.Settings
import com.klyx.ui.settings.components.SettingsPageScope

internal fun SettingsPageScope.workspaceSettings(s: Settings, update: ((Settings) -> Settings) -> Unit) {
    group("Editor tabs") {
        toggle("Show all projects' tabs", "Include tabs from other projects", s.showAllProjectsTabs) { value -> update { it.copy(showAllProjectsTabs = value) } }
    }
    group("Files") {
        toggle("Auto save", "Automatically save modified documents", s.autoSave) { value -> update { it.copy(autoSave = value) } }
    }
}
