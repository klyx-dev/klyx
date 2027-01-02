package com.klyx.v2.editor

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itsvks.haumea.editor.LinkClickMode
import com.itsvks.haumea.editor.settings.InlineDiagnosticsOptions
import com.itsvks.haumea.editor.settings.InlineDiagnosticsPosition
import com.itsvks.haumea.editor.settings.MinimapOptions
import com.itsvks.haumea.editor.settings.SaveOptions
import com.itsvks.haumea.language.diagnostic.DiagnosticSeverity
import com.itsvks.haumea.style.RenderWhitespace
import com.itsvks.haumea.style.cursor.CursorBlinking
import com.itsvks.haumea.style.cursor.CursorEasing
import com.itsvks.haumea.style.cursor.CursorMovementMode
import com.itsvks.haumea.style.cursor.CursorOptions
import com.itsvks.haumea.style.cursor.CursorStyle
import com.itsvks.haumea.text.TextDirection
import com.klyx.core.settings.EditorBehaviorSettings
import com.klyx.core.settings.EditorCursorBlinking
import com.klyx.core.settings.EditorCursorEasing
import com.klyx.core.settings.EditorCursorMovementMode
import com.klyx.core.settings.EditorCursorSettings
import com.klyx.core.settings.EditorCursorStyle
import com.klyx.core.settings.EditorDiagnosticSeverity
import com.klyx.core.settings.EditorInlineDiagnosticsPosition
import com.klyx.core.settings.EditorInlineDiagnosticsSettings
import com.klyx.core.settings.EditorLinkClickMode
import com.klyx.core.settings.EditorMinimapSettings
import com.klyx.core.settings.EditorTextDirection
import com.klyx.core.settings.EditorWhitespaceMode
import com.itsvks.haumea.editor.settings.EditorSettings as HaumeaEditorSettings
import com.klyx.core.settings.EditorSettings as CoreEditorSettings

fun CoreEditorSettings.toHaumeaSettings(
    fontFamily: FontFamily,
): HaumeaEditorSettings {
    val minSp = font.minSizeSp.coerceIn(6f, 24f)
    val maxSp = font.maxSizeSp.coerceIn(minSp, 64f)
    return HaumeaEditorSettings(
        fontSize = font.sizeSp.coerceIn(minSp, maxSp).sp,
        fontFamily = fontFamily,
        fontFeatureSettings = if (font.ligatures) null else "\"liga\" 0, \"calt\" 0",
        lineHeightMultiplier = font.lineHeightMultiplier.coerceIn(1.0f, 2.5f),
        minFontSize = minSp.sp,
        maxFontSize = maxSp.sp,
        indentSize = indent.tabSize.coerceIn(1, 8),
        useTabs = !indent.insertSpaces,
        autoClosePairs = behavior.autoCloseBrackets,
        smartIndent = indent.autoIndent,
        matchBrackets = indent.matchBrackets,
        softWrapIndent = indent.softWrapIndent,
        textDirection = display.textDirection.toHaumea(),
        wordWrap = display.wordWrap,
        autoFoldEnabled = display.autoFoldEnabled,
        autoDetectUrls = behavior.autoDetectUrls,
        stickyLines = display.stickyScroll,
        maxStickyLines = display.maxStickyLines.coerceIn(1, 12),
        pinLineNumbers = display.pinLineNumbers,
        scrollBeyondLastLine = display.scrollBeyondLastLine,
        extraBottomLines = display.extraBottomLines.coerceIn(0, 40),
        scrollBeyondLastColumn = display.scrollBeyondLastColumn.coerceIn(0, 40),
        showLineNumbers = display.lineNumbers,
        relativeLineNumbers = display.relativeLineNumbers,
        showFoldingControls = display.codeFolding,
        showIndentGuides = display.indentGuides,
        rainbowBrackets = display.rainbowBrackets,
        showScrollbars = display.showScrollbars,
        rightMarginColumn = display.rightMarginColumn.coerceIn(0, 200),
        rightMarginWidth = display.rightMarginWidthDp.coerceIn(0.5f, 4f).dp,
        indentGuideWidth = display.indentGuideWidthDp.coerceIn(0.5f, 4f).dp,
        activeIndentGuideWidth = display.activeIndentGuideWidthDp.coerceIn(0.5f, 4f).dp,
        renderWhitespace = display.whitespaceMode.toHaumea(),
        showEndOfLine = display.showEndOfLine,
        selectionCornerRadius = display.selectionCornerRadiusDp.coerceIn(0f, 12f).dp,
        minimap = minimap.toHaumea(),
        inlineDiagnostics = inlineDiagnostics.toHaumea(),
        cursorOptions = cursor.toHaumea(),
        pinchZoomEnabled = behavior.pinchZoomEnabled,
        linkClickMode = behavior.linkClickMode.toHaumea(),
        hoverDwellMillis = behavior.hoverDwellMillis.coerceIn(100L, 2000L),
        showDocsInTextMenu = behavior.showDocsInTextMenu,
        showMagnifier = behavior.showMagnifier,
    )
}

fun EditorBehaviorSettings.toSaveOptions(): SaveOptions = SaveOptions(
    trimTrailingWhitespace = trimTrailingWhitespaceOnSave,
    ensureFinalNewline = ensureFinalNewlineOnSave,
)

private fun EditorWhitespaceMode.toHaumea(): RenderWhitespace = when (this) {
    EditorWhitespaceMode.None -> RenderWhitespace.None
    EditorWhitespaceMode.Trailing -> RenderWhitespace.Trailing
    EditorWhitespaceMode.Selection -> RenderWhitespace.Selection
    EditorWhitespaceMode.All -> RenderWhitespace.All
}

private fun EditorTextDirection.toHaumea(): TextDirection = when (this) {
    EditorTextDirection.Ltr -> TextDirection.Ltr
    EditorTextDirection.Content -> TextDirection.Content
    EditorTextDirection.Rtl -> TextDirection.Rtl
}

private fun EditorLinkClickMode.toHaumea(): LinkClickMode = when (this) {
    EditorLinkClickMode.LongPress -> LinkClickMode.LongPress
    EditorLinkClickMode.SingleTap -> LinkClickMode.SingleTap
    EditorLinkClickMode.CtrlTap -> LinkClickMode.CtrlTap
}

private fun EditorCursorSettings.toHaumea(): CursorOptions = CursorOptions(
    style = when (style) {
        EditorCursorStyle.Line -> CursorStyle.Line
        EditorCursorStyle.Block -> CursorStyle.Block
        EditorCursorStyle.Underline -> CursorStyle.Underline
    },
    blinking = when (blinking) {
        EditorCursorBlinking.Blink -> CursorBlinking.Blink
        EditorCursorBlinking.Smooth -> CursorBlinking.Smooth
        EditorCursorBlinking.Solid -> CursorBlinking.Solid
        EditorCursorBlinking.Phase -> CursorBlinking.Phase
    },
    width = widthDp.coerceIn(1f, 6f).dp,
    cornerRadius = cornerRadiusDp.coerceIn(0f, 6f).dp,
    verticalPadding = verticalPaddingDp.coerceIn(0f, 6f).dp,
    blinkIntervalMs = blinkIntervalMs.coerceIn(200L, 1500L),
    fadeDurationMs = fadeDurationMs.coerceIn(50, 1000),
    showWhenUnfocused = showWhenUnfocused,
    smoothMovement = smoothMovement,
    movementMode = when (movementMode) {
        EditorCursorMovementMode.Instant -> CursorMovementMode.Instant
        EditorCursorMovementMode.Tween -> CursorMovementMode.Tween
        EditorCursorMovementMode.Spring -> CursorMovementMode.Spring
    },
    movementDurationMs = movementDurationMs.coerceIn(20, 300),
    movementEasing = when (movementEasing) {
        EditorCursorEasing.Linear -> CursorEasing.Linear
        EditorCursorEasing.EaseOutCubic -> CursorEasing.EaseOutCubic
        EditorCursorEasing.EaseInOutCubic -> CursorEasing.EaseInOutCubic
        EditorCursorEasing.EaseOutExpo -> CursorEasing.EaseOutExpo
    },
    springStiffness = springStiffness.coerceIn(200f, 2000f),
    springDampingRatio = springDampingRatio.coerceIn(0.4f, 1.0f),
    smoothWhileTyping = smoothWhileTyping,
    smoothMaxDistanceLines = smoothMaxDistanceLines.coerceIn(1, 200),
    smoothBlockWidth = smoothBlockWidth,
)

private fun EditorMinimapSettings.toHaumea(): MinimapOptions = MinimapOptions(
    enabled = enabled,
    width = widthDp.coerceIn(28f, 120f).dp,
    lineHeight = lineHeightDp.coerceIn(1f, 6f).dp,
    lineGap = lineGapDp.coerceIn(0f, 4f).dp,
    maxSampledLines = maxSampledLines.coerceIn(200, 10_000),
    renderCharacters = renderCharacters,
    showDiagnostics = showDiagnostics,
    showSearchMatches = showSearchMatches,
    showVcsChanges = showVcsChanges,
    showViewportBorder = showViewportBorder,
)

private fun EditorInlineDiagnosticsSettings.toHaumea(): InlineDiagnosticsOptions = InlineDiagnosticsOptions(
    enabled = enabled,
    position = when (position) {
        EditorInlineDiagnosticsPosition.BelowLine -> InlineDiagnosticsPosition.BelowLine
        EditorInlineDiagnosticsPosition.EndOfLine -> InlineDiagnosticsPosition.EndOfLine
    },
    minSeverity = when (minSeverity) {
        EditorDiagnosticSeverity.Error -> DiagnosticSeverity.Error
        EditorDiagnosticSeverity.Warning -> DiagnosticSeverity.Warning
        EditorDiagnosticSeverity.Information -> DiagnosticSeverity.Information
        EditorDiagnosticSeverity.Hint -> DiagnosticSeverity.Hint
    },
    maxMessageLength = maxMessageLength.coerceIn(0, 300),
    paddingChars = paddingChars.coerceIn(0f, 10f),
    pillGapChars = pillGapChars.coerceIn(0f, 4f),
    fontSizeScale = fontSizeScale.coerceIn(0.5f, 1.2f),
    textAlpha = textAlpha.coerceIn(0.3f, 1.0f),
    showPillBackground = showPillBackground,
    pillBackgroundAlpha = pillBackgroundAlpha.coerceIn(0.0f, 0.5f),
    showAccentBar = showAccentBar,
    accentBarWidth = accentBarWidthDp.coerceIn(1f, 6f).dp,
    highlightLineBackground = highlightLineBackground,
    lineBackgroundAlpha = lineBackgroundAlpha.coerceIn(0.0f, 0.4f),
    showSource = showSource,
    showCode = showCode,
    onlyCurrentLine = onlyCurrentLine,
    showMultiplePerLine = showMultiplePerLine,
)
