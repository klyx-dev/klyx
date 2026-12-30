package com.klyx.ui.settings.pages

import com.klyx.core.resources.FontOption
import com.klyx.runtime.settings.EditorPreferences
import com.klyx.runtime.settings.Settings
import com.klyx.ui.settings.components.EditorFontPreview
import com.klyx.ui.settings.components.SettingsPageScope
import io.github.lumkit.sweeteditor.CurrentLineRenderMode
import io.github.lumkit.sweeteditor.FoldArrowMode
import io.github.lumkit.sweeteditor.WhitespaceRenderMode
import kotlin.math.roundToInt

internal fun SettingsPageScope.editorSettings(s: Settings, update: ((Settings) -> Settings) -> Unit) {
    val editor = s.editor
    fun edit(transform: EditorPreferences.() -> EditorPreferences) {
        update { it.copy(editor = it.editor.transform()) }
    }

    group("Typography") {
        dropdown("Font family", value = FontOption.fromId(s.fontName), options = FontOption.entries, label = { it.label }) { value ->
            update { it.copy(fontName = value.id) }
        }
        slider("Font size", editor.fontSize.toFloat(), 8f..36f, suffix = " sp", steps = 27) {
            edit { copy(fontSize = it.roundToInt()) }
        }
        slider("Line height", editor.lineHeightPercent.toFloat(), 100f..200f, suffix = "%", steps = 19) {
            edit { copy(lineHeightPercent = it.roundToInt()) }
        }
        custom("Font preview") { EditorFontPreview(s) }
    }
    group("Display") {
        toggle("Word wrap", checked = editor.wordWrap) { edit { copy(wordWrap = it) } }
        toggle("Line numbers and gutter", checked = editor.showGutter) { edit { copy(showGutter = it) } }
        dropdown("Current line highlight", editor.currentLine, CurrentLineRenderMode.entries, label = ::label) {
            edit { copy(currentLine = it) }
        }
        dropdown("Folding controls", editor.foldArrows, FoldArrowMode.entries, label = ::label) {
            edit { copy(foldArrows = it) }
        }
        dropdown("Show whitespace", editor.whitespace, WhitespaceRenderMode.entries, label = ::label) {
            edit { copy(whitespace = it) }
        }
        toggle("Show line breaks", checked = editor.showLineBreaks) { edit { copy(showLineBreaks = it) } }
    }
    group("Indentation") {
        slider("Tab size", editor.tabSize.toFloat(), 1f..8f, steps = 6) { edit { copy(tabSize = it.roundToInt()) } }
        toggle("Insert spaces", checked = editor.insertSpaces) { edit { copy(insertSpaces = it) } }
        toggle("Auto indent", checked = editor.autoIndent) { edit { copy(autoIndent = it) } }
        toggle("Unindent on backspace", checked = editor.backspaceUnindent) { edit { copy(backspaceUnindent = it) } }
    }
    group("Editing") {
        toggle("Undo and redo buttons", checked = s.showUndoRedoButtons) { value -> update { it.copy(showUndoRedoButtons = value) } }
        toggle("Inlay hints", "Show inline information from language servers", s.showInlayHints) { value -> update { it.copy(showInlayHints = value) } }
    }
}

private fun label(mode: Enum<*>) = mode.name.lowercase().replaceFirstChar { it.uppercase() }
