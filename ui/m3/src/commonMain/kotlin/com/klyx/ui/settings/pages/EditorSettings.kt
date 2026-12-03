package com.klyx.ui.settings.pages

import com.klyx.core.resources.FontOption
import com.klyx.runtime.settings.Settings
import com.klyx.ui.settings.components.EditorFontPreview
import com.klyx.ui.settings.components.SettingsPageScope

internal fun SettingsPageScope.editorSettings(s: Settings, update: ((Settings) -> Settings) -> Unit) {
    group("Typography") {
        dropdown("Font family", value = FontOption.fromId(s.fontName), options = FontOption.entries, label = { it.label }) { value ->
            update { it.copy(fontName = value.id) }
        }
        custom("Font preview") { EditorFontPreview(s) }
    }
    group("Editing") {
        toggle("Undo and redo buttons", checked = s.showUndoRedoButtons) { value -> update { it.copy(showUndoRedoButtons = value) } }
        toggle("Inlay hints", "Show inline information from language servers", s.showInlayHints) { value -> update { it.copy(showInlayHints = value) } }
    }
}
