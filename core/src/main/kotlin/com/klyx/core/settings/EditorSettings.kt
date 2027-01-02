package com.klyx.core.settings

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EditorSettings(
    val font: EditorFontSettings = EditorFontSettings(),
    val indent: EditorIndentSettings = EditorIndentSettings(),
    val display: EditorDisplaySettings = EditorDisplaySettings(),
    val behavior: EditorBehaviorSettings = EditorBehaviorSettings(),
    val cursor: EditorCursorSettings = EditorCursorSettings(),
    val minimap: EditorMinimapSettings = EditorMinimapSettings(),
    val inlineDiagnostics: EditorInlineDiagnosticsSettings = EditorInlineDiagnosticsSettings(),
)

@Serializable
data class EditorFontSettings(
    val family: String = "jetbrains_mono",
    val sizeSp: Float = 14f,
    val minSizeSp: Float = 8f,
    val maxSizeSp: Float = 40f,
    val lineHeightMultiplier: Float = 1.45f,
    val ligatures: Boolean = true,
)

@Serializable
data class EditorIndentSettings(
    val tabSize: Int = 4,
    val insertSpaces: Boolean = true,
    val autoIndent: Boolean = true,
    val softWrapIndent: Boolean = true,
    val matchBrackets: Boolean = true,
)

@Serializable
data class EditorDisplaySettings(
    val wordWrap: Boolean = false,
    val lineNumbers: Boolean = true,
    val relativeLineNumbers: Boolean = false,
    val pinLineNumbers: Boolean = true,
    val highlightCurrentLine: Boolean = true,
    val whitespaceMode: EditorWhitespaceMode = EditorWhitespaceMode.None,
    val showEndOfLine: Boolean = false,
    val indentGuides: Boolean = true,
    val indentGuideWidthDp: Float = 1f,
    val activeIndentGuideWidthDp: Float = 1.5f,
    val rainbowBrackets: Boolean = true,
    val codeFolding: Boolean = true,
    val autoFoldEnabled: Boolean = true,
    val stickyScroll: Boolean = false,
    val maxStickyLines: Int = 5,
    val showScrollbars: Boolean = true,
    val showSymbolBar: Boolean = true,
    val rightMarginColumn: Int = 0,
    val rightMarginWidthDp: Float = 1f,
    val scrollBeyondLastLine: Boolean = true,
    val extraBottomLines: Int = 0,
    val scrollBeyondLastColumn: Int = 6,
    val selectionCornerRadiusDp: Float = 3f,
    val textDirection: EditorTextDirection = EditorTextDirection.Ltr,
)

@Serializable
data class EditorBehaviorSettings(
    val autoCloseBrackets: Boolean = true,
    val autoDetectUrls: Boolean = true,
    val pinchZoomEnabled: Boolean = true,
    val linkClickMode: EditorLinkClickMode = EditorLinkClickMode.LongPress,
    val hoverDwellMillis: Long = 450L,
    val showDocsInTextMenu: Boolean = true,
    val showMagnifier: Boolean = true,
    val trimTrailingWhitespaceOnSave: Boolean = false,
    val ensureFinalNewlineOnSave: Boolean = false,
)

@Serializable
data class EditorCursorSettings(
    val style: EditorCursorStyle = EditorCursorStyle.Line,
    val blinking: EditorCursorBlinking = EditorCursorBlinking.Smooth,
    val widthDp: Float = 2f,
    val cornerRadiusDp: Float = 1.5f,
    val verticalPaddingDp: Float = 1f,
    val blinkIntervalMs: Long = 530L,
    val fadeDurationMs: Int = 360,
    val showWhenUnfocused: Boolean = false,
    val smoothMovement: Boolean = true,
    val movementMode: EditorCursorMovementMode = EditorCursorMovementMode.Tween,
    val movementDurationMs: Int = 90,
    val movementEasing: EditorCursorEasing = EditorCursorEasing.EaseOutCubic,
    val springStiffness: Float = 900f,
    val springDampingRatio: Float = 0.85f,
    val smoothWhileTyping: Boolean = false,
    val smoothMaxDistanceLines: Int = 40,
    val smoothBlockWidth: Boolean = true,
)

@Serializable
data class EditorMinimapSettings(
    val enabled: Boolean = false,
    val widthDp: Float = 56f,
    val lineHeightDp: Float = 2f,
    val lineGapDp: Float = 1f,
    val maxSampledLines: Int = 2_000,
    val renderCharacters: Boolean = true,
    val showDiagnostics: Boolean = true,
    val showSearchMatches: Boolean = true,
    val showVcsChanges: Boolean = true,
    val showViewportBorder: Boolean = true,
)

@Serializable
data class EditorInlineDiagnosticsSettings(
    val enabled: Boolean = false,
    val position: EditorInlineDiagnosticsPosition = EditorInlineDiagnosticsPosition.BelowLine,
    val minSeverity: EditorDiagnosticSeverity = EditorDiagnosticSeverity.Warning,
    val maxMessageLength: Int = 0,
    val paddingChars: Float = 2.5f,
    val pillGapChars: Float = 0.8f,
    val fontSizeScale: Float = 0.85f,
    val textAlpha: Float = 0.92f,
    val showPillBackground: Boolean = true,
    val pillBackgroundAlpha: Float = 0.14f,
    val showAccentBar: Boolean = true,
    val accentBarWidthDp: Float = 2f,
    val highlightLineBackground: Boolean = false,
    val lineBackgroundAlpha: Float = 0.10f,
    val showSource: Boolean = false,
    val showCode: Boolean = false,
    val onlyCurrentLine: Boolean = true,
    val showMultiplePerLine: Boolean = false,
)

@Serializable
enum class EditorWhitespaceMode {
    @SerialName("none")
    None,

    @SerialName("trailing")
    Trailing,

    @SerialName("selection")
    Selection,

    @SerialName("all")
    All,
}

@Serializable
enum class EditorTextDirection {
    @SerialName("ltr")
    Ltr,

    @SerialName("content")
    Content,

    @SerialName("rtl")
    Rtl,
}

@Serializable
enum class EditorLinkClickMode {
    @SerialName("long_press")
    LongPress,

    @SerialName("single_tap")
    SingleTap,

    @SerialName("ctrl_tap")
    CtrlTap,
}

@Serializable
enum class EditorCursorStyle {
    @SerialName("line")
    Line,

    @SerialName("block")
    Block,

    @SerialName("underline")
    Underline,
}

@Serializable
enum class EditorCursorBlinking {
    @SerialName("blink")
    Blink,

    @SerialName("smooth")
    Smooth,

    @SerialName("solid")
    Solid,

    @SerialName("phase")
    Phase,
}

@Serializable
enum class EditorCursorMovementMode {
    @SerialName("instant")
    Instant,

    @SerialName("tween")
    Tween,

    @SerialName("spring")
    Spring,
}

@Serializable
enum class EditorCursorEasing {
    @SerialName("linear")
    Linear,

    @SerialName("ease_out_cubic")
    EaseOutCubic,

    @SerialName("ease_in_out_cubic")
    EaseInOutCubic,

    @SerialName("ease_out_expo")
    EaseOutExpo,
}

@Serializable
enum class EditorInlineDiagnosticsPosition {
    @SerialName("below_line")
    BelowLine,

    @SerialName("end_of_line")
    EndOfLine,
}

@Serializable
enum class EditorDiagnosticSeverity {
    @SerialName("error")
    Error,

    @SerialName("warning")
    Warning,

    @SerialName("information")
    Information,

    @SerialName("hint")
    Hint,
}
