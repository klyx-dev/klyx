package com.klyx.v2.editor

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.itsvks.haumea.style.EditorColors

fun ColorScheme.toEditorColors(
    isDark: Boolean,
    highlightCurrentLine: Boolean = true,
): EditorColors {
    val base = if (isDark) EditorColors.dark() else EditorColors.light()

    return base.copy(
        background = surfaceContainerLowest,
        text = onSurface,
        gutterBackground = surfaceContainerLowest,
        gutterText = onSurfaceVariant.copy(alpha = 0.65f),
        currentLine = if (highlightCurrentLine) surfaceContainerLow else Color.Transparent,
        selection = primary.copy(alpha = 0.28f),
        cursor = primary,
        selectionHandle = primary,
        gutterDivider = outlineVariant.copy(alpha = 0.35f),
        foldChevron = onSurfaceVariant.copy(alpha = 0.75f),
        foldPlaceholderBg = surfaceContainerHigh,
        foldPlaceholderText = onSurfaceVariant,
        inlayBg = surfaceContainer,
        inlayText = onSurfaceVariant,
        inlayParameterText = onSurfaceVariant,
        linkColor = primary,
        diagnosticError = error,
        highlightTextBg = onSurfaceVariant.copy(alpha = 0.16f),
        highlightReadBg = primary.copy(alpha = 0.16f),
        highlightWriteBg = tertiary.copy(alpha = 0.18f),
        bracketMatchBg = secondaryContainer.copy(alpha = 0.45f),
        bracketMatchBorder = secondary.copy(alpha = 0.7f),
        indentGuide = outlineVariant.copy(alpha = 0.35f),
        activeIndentGuide = outline.copy(alpha = 0.7f),
        rightMarginLine = outlineVariant.copy(alpha = 0.35f),
        whitespaceGlyph = onSurfaceVariant.copy(alpha = 0.28f),
        codeLensText = onSurfaceVariant.copy(alpha = 0.75f),
        ghostText = onSurfaceVariant.copy(alpha = 0.55f),
        scrollbarThumb = onSurfaceVariant.copy(alpha = 0.35f),
        scrollbarThumbActive = onSurfaceVariant.copy(alpha = 0.65f),
        scrollbarTrack = surfaceContainerHigh.copy(alpha = 0.25f),
        popupBg = surfaceContainerHigh,
        popupBorder = outlineVariant.copy(alpha = 0.6f),
        popupText = onSurface,
        popupMutedText = onSurfaceVariant,
        popupSelectedBg = secondaryContainer,
        diffHunkHeaderBg = surfaceContainer,
        diffHunkHeaderText = onSurfaceVariant,
        minimapBackground = surfaceContainerLow,
        minimapDivider = outlineVariant.copy(alpha = 0.35f),
        minimapViewportBg = onSurface.copy(alpha = 0.08f),
        minimapViewportBorder = onSurface.copy(alpha = 0.2f),
    )
}
