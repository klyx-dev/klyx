package com.klyx.ui.settings.pages

import com.klyx.runtime.settings.Settings
import com.klyx.ui.settings.components.SettingsPageScope
import kotlin.math.roundToInt

internal fun SettingsPageScope.workspaceSettings(s: Settings, update: ((Settings) -> Settings) -> Unit) {
    group("Editor tabs") {
        toggle("Preview tabs", "Reuse an unmodified tab when opening files from the explorer", s.previewTabs) { value ->
            update { it.copy(previewTabs = value) }
        }
        toggle("Show all projects' tabs", "Include tabs from other projects", s.showAllProjectsTabs) { value -> update { it.copy(showAllProjectsTabs = value) } }
    }
    group("Files") {
        toggle("Auto save", "Automatically save modified documents", s.autoSave) { value -> update { it.copy(autoSave = value) } }
        if (s.autoSave) {
            slider("Auto save delay", s.autoSaveDelayMs.toFloat(), 100f..10000f, suffix = " ms", steps = 98) { value ->
                update { it.copy(autoSaveDelayMs = value.roundToInt()) }
            }
        }
    }
}
