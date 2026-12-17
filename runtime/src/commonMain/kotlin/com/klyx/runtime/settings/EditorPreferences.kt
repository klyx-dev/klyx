package com.klyx.runtime.settings

import io.github.lumkit.sweeteditor.AutoIndentMode
import io.github.lumkit.sweeteditor.CurrentLineRenderMode
import io.github.lumkit.sweeteditor.EditorSettings
import io.github.lumkit.sweeteditor.FoldArrowMode
import io.github.lumkit.sweeteditor.WhitespaceRenderMode
import io.github.lumkit.sweeteditor.WrapMode
import kotlinx.serialization.Serializable

@Serializable
data class EditorPreferences(
    val fontSize: Int = 14,
    val lineHeightPercent: Int = 120,
    val wordWrap: Boolean = false,
    val tabSize: Int = 4,
    val insertSpaces: Boolean = true,
    val autoIndent: Boolean = true,
    val backspaceUnindent: Boolean = true,
    val showGutter: Boolean = true,
    val currentLine: CurrentLineRenderMode = CurrentLineRenderMode.BACKGROUND,
    val foldArrows: FoldArrowMode = FoldArrowMode.ALWAYS,
    val whitespace: WhitespaceRenderMode = WhitespaceRenderMode.NONE,
    val showLineBreaks: Boolean = false,
) {
    fun toEditorSettings(readOnly: Boolean) = EditorSettings(
        readOnly = readOnly,
        fontSizeSp = fontSize.coerceIn(8, 36).toFloat(),
        lineSpacingMult = lineHeightPercent.coerceIn(100, 200) / 100f,
        wrapMode = if (wordWrap) WrapMode.WORD_BREAK else WrapMode.NONE,
        tabSize = tabSize.coerceIn(1, 8),
        insertSpaces = insertSpaces,
        autoIndentMode = if (autoIndent) AutoIndentMode.KEEP_INDENT else AutoIndentMode.NONE,
        backspaceUnindent = backspaceUnindent,
        gutterVisible = showGutter,
        currentLineRenderMode = currentLine,
        foldArrowMode = foldArrows,
        renderWhitespace = whitespace,
        renderLineBreaks = showLineBreaks,
    )
}
