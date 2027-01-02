package com.klyx.v2.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.klyx.core.settings.EditorCursorBlinking
import com.klyx.core.settings.EditorCursorEasing
import com.klyx.core.settings.EditorCursorMovementMode
import com.klyx.core.settings.EditorCursorStyle
import com.klyx.core.settings.EditorDiagnosticSeverity
import com.klyx.core.settings.EditorInlineDiagnosticsPosition
import com.klyx.core.settings.SettingsStore
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CursorSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val scope = rememberCoroutineScope()
    (
        val style,
        val blinking,
        val widthDp,
        val cornerRadiusDp,
        val verticalPaddingDp,
        val blinkIntervalMs,
        val fadeDurationMs,
        val showWhenUnfocused,
        val smoothMovement,
        val movementMode,
        val movementDurationMs,
        val movementEasing,
        val springStiffness,
        val springDampingRatio,
        val smoothWhileTyping,
        val smoothMaxDistanceLines,
        val smoothBlockWidth
    ) = settings.editor.cursor

    SettingsScaffold(
        title = "Cursor",
        onBack = onBack,
        modifier = modifier,
    ) {
        item(key = "style_label", contentType = "label") {
            SettingsSectionLabel("Shape")
        }

        item(key = "style_control", contentType = "segmented") {
            SettingsSegmentedControl(
                options = EditorCursorStyle.entries,
                selected = style,
                label = { it.name },
                onSelect = { style ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(cursor = it.cursor.copy(style = style))
                        }
                    }
                },
            )
        }

        item(key = "blink_label", contentType = "label") {
            SettingsSectionLabel("Blinking")
        }

        item(key = "blink_control", contentType = "segmented") {
            SettingsSegmentedControl(
                options = EditorCursorBlinking.entries,
                selected = blinking,
                label = { it.name },
                onSelect = { blinking ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(cursor = it.cursor.copy(blinking = blinking))
                        }
                    }
                },
            )
        }

        item(key = "geometry_card", contentType = "card") {
            SettingsCard {
                SettingsSliderRow(
                    title = "Width",
                    valueLabel = String.format(Locale.US, "%.1f dp", widthDp),
                    value = widthDp,
                    valueRange = 1f..6f,
                    stepSize = 0.5f,
                    steps = 9,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != widthDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(cursor = it.cursor.copy(widthDp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Corner radius",
                    valueLabel = String.format(Locale.US, "%.1f dp", cornerRadiusDp),
                    value = cornerRadiusDp,
                    valueRange = 0f..6f,
                    stepSize = 0.5f,
                    steps = 11,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != cornerRadiusDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(cursor = it.cursor.copy(cornerRadiusDp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Vertical padding",
                    valueLabel = String.format(Locale.US, "%.1f dp", verticalPaddingDp),
                    value = verticalPaddingDp,
                    valueRange = 0f..6f,
                    stepSize = 0.5f,
                    steps = 11,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != verticalPaddingDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(cursor = it.cursor.copy(verticalPaddingDp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Blink interval",
                    valueLabel = "$blinkIntervalMs ms",
                    value = blinkIntervalMs.toFloat(),
                    valueRange = 200f..1500f,
                    stepSize = 50f,
                    steps = 25,
                    onValueChange = { raw ->
                        val rounded = ((raw / 50f).roundToInt() * 50).toLong()
                        if (rounded != blinkIntervalMs) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(cursor = it.cursor.copy(blinkIntervalMs = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Fade duration",
                    valueLabel = "$fadeDurationMs ms",
                    value = fadeDurationMs.toFloat(),
                    valueRange = 50f..1000f,
                    stepSize = 50f,
                    steps = 18,
                    onValueChange = { raw ->
                        val rounded = (raw / 50f).roundToInt() * 50
                        if (rounded != fadeDurationMs) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(cursor = it.cursor.copy(fadeDurationMs = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show when unfocused",
                    description = "Keep caret visible when the editor loses focus",
                    checked = showWhenUnfocused,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(cursor = it.cursor.copy(showWhenUnfocused = enabled))
                            }
                        }
                    },
                )
            }
        }

        item(key = "motion_label", contentType = "label") {
            SettingsSectionLabel("Smooth movement")
        }

        item(key = "motion_mode", contentType = "segmented") {
            SettingsSegmentedControl(
                options = EditorCursorMovementMode.entries,
                selected = movementMode,
                label = { it.name },
                onSelect = { mode ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(cursor = it.cursor.copy(movementMode = mode))
                        }
                    }
                },
            )
        }

        item(key = "motion_easing", contentType = "segmented") {
            SettingsSegmentedControl(
                options = EditorCursorEasing.entries,
                selected = movementEasing,
                label = {
                    when (it) {
                        EditorCursorEasing.Linear -> "Linear"
                        EditorCursorEasing.EaseOutCubic -> "Out"
                        EditorCursorEasing.EaseInOutCubic -> "InOut"
                        EditorCursorEasing.EaseOutExpo -> "Expo"
                    }
                },
                onSelect = { easing ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(cursor = it.cursor.copy(movementEasing = easing))
                        }
                    }
                },
            )
        }

        item(key = "motion_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Smooth movement",
                    description = "Animate primary caret glides without redrawing text",
                    checked = smoothMovement,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(cursor = it.cursor.copy(smoothMovement = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Glide duration",
                    valueLabel = "$movementDurationMs ms",
                    value = movementDurationMs.toFloat(),
                    valueRange = 20f..300f,
                    stepSize = 10f,
                    steps = 27,
                    onValueChange = { raw ->
                        val rounded = (raw / 10f).roundToInt() * 10
                        if (rounded != movementDurationMs) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(cursor = it.cursor.copy(movementDurationMs = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Spring stiffness",
                    valueLabel = "${springStiffness.roundToInt()}",
                    value = springStiffness,
                    valueRange = 200f..2000f,
                    stepSize = 100f,
                    steps = 17,
                    onValueChange = { raw ->
                        val rounded = ((raw / 100f).roundToInt() * 100).toFloat()
                        if (rounded != springStiffness) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(cursor = it.cursor.copy(springStiffness = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Spring damping",
                    valueLabel = String.format(Locale.US, "%.2f", springDampingRatio),
                    value = springDampingRatio,
                    valueRange = 0.4f..1.0f,
                    stepSize = 0.05f,
                    steps = 11,
                    onValueChange = { raw ->
                        val rounded = (raw * 20f).roundToInt() / 20f
                        if (rounded != springDampingRatio) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(cursor = it.cursor.copy(springDampingRatio = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Max glide distance",
                    valueLabel = "$smoothMaxDistanceLines lines",
                    value = smoothMaxDistanceLines.toFloat(),
                    valueRange = 5f..120f,
                    stepSize = 5f,
                    steps = 22,
                    onValueChange = { raw ->
                        val rounded = (raw / 5f).roundToInt() * 5
                        if (rounded != smoothMaxDistanceLines) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(cursor = it.cursor.copy(smoothMaxDistanceLines = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Smooth while typing",
                    description = "Animate caret glides during fast text edits",
                    checked = smoothWhileTyping,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(cursor = it.cursor.copy(smoothWhileTyping = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Smooth block width",
                    description = "Interpolate block and underline caret width across glyphs",
                    checked = smoothBlockWidth,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(cursor = it.cursor.copy(smoothBlockWidth = enabled))
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun MinimapSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val scope = rememberCoroutineScope()
    (
        val enabled,
        val widthDp,
        val lineHeightDp,
        val lineGapDp,
        val maxSampledLines,
        val renderCharacters,
        val showDiagnostics,
        val showSearchMatches,
        val showVcsChanges,
        val showViewportBorder
    ) = settings.editor.minimap

    SettingsScaffold(
        title = "Minimap",
        onBack = onBack,
        modifier = modifier,
    ) {
        item(key = "minimap_enable", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Enable minimap",
                    description = "Show a compact overview scrollbar on the right edge",
                    checked = enabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(minimap = it.minimap.copy(enabled = enabled))
                            }
                        }
                    },
                )
            }
        }

        item(key = "minimap_layout_label", contentType = "label") {
            SettingsSectionLabel("Size & sampling")
        }

        item(key = "minimap_layout_card", contentType = "card") {
            SettingsCard {
                SettingsSliderRow(
                    title = "Width",
                    valueLabel = "${widthDp.roundToInt()} dp",
                    value = widthDp,
                    valueRange = 28f..120f,
                    stepSize = 4f,
                    steps = 22,
                    onValueChange = { raw ->
                        val rounded = ((raw / 4f).roundToInt() * 4).toFloat()
                        if (rounded != widthDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(minimap = it.minimap.copy(widthDp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Line height",
                    valueLabel = String.format(Locale.US, "%.1f dp", lineHeightDp),
                    value = lineHeightDp,
                    valueRange = 1f..6f,
                    stepSize = 0.5f,
                    steps = 9,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != lineHeightDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(minimap = it.minimap.copy(lineHeightDp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Line gap",
                    valueLabel = String.format(Locale.US, "%.1f dp", lineGapDp),
                    value = lineGapDp,
                    valueRange = 0f..4f,
                    stepSize = 0.5f,
                    steps = 7,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != lineGapDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(minimap = it.minimap.copy(lineGapDp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Max sampled lines",
                    valueLabel = "$maxSampledLines",
                    value = maxSampledLines.toFloat(),
                    valueRange = 500f..5000f,
                    stepSize = 250f,
                    steps = 17,
                    onValueChange = { raw ->
                        val rounded = (raw / 250f).roundToInt() * 250
                        if (rounded != maxSampledLines) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(minimap = it.minimap.copy(maxSampledLines = rounded))
                                }
                            }
                        }
                    },
                )
            }
        }

        item(key = "minimap_layers_label", contentType = "label") {
            SettingsSectionLabel("Layers")
        }

        item(key = "minimap_layers_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Render characters",
                    description = "Draw token bars for code characters",
                    checked = renderCharacters,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(minimap = it.minimap.copy(renderCharacters = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show diagnostics",
                    description = "Highlight errors and warnings on the minimap",
                    checked = showDiagnostics,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(minimap = it.minimap.copy(showDiagnostics = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show search matches",
                    description = "Mark active find results along the overview",
                    checked = showSearchMatches,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(minimap = it.minimap.copy(showSearchMatches = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show VCS changes",
                    description = "Indicate modified, added, and deleted hunks",
                    checked = showVcsChanges,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(minimap = it.minimap.copy(showVcsChanges = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show viewport border",
                    description = "Outline the currently visible region",
                    checked = showViewportBorder,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(minimap = it.minimap.copy(showViewportBorder = enabled))
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun InlineDiagnosticsSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val scope = rememberCoroutineScope()
    (
        val enabled,
        val position,
        val minSeverity,
        val maxMessageLength,
        val fontSizeScale,
        val textAlpha,
        val showPillBackground,
        val pillBackgroundAlpha,
        val showAccentBar,
        val accentBarWidthDp,
        val highlightLineBackground,
        val lineBackgroundAlpha,
        val showSource,
        val showCode,
        val onlyCurrentLine,
        val showMultiplePerLine
    ) = settings.editor.inlineDiagnostics

    SettingsScaffold(
        title = "Inline diagnostics",
        onBack = onBack,
        modifier = modifier,
    ) {
        item(key = "diag_enable", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Enable inline diagnostics",
                    description = "Render errors and warnings directly inside the editor",
                    checked = enabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(enabled = enabled))
                            }
                        }
                    },
                )
            }
        }

        item(key = "diag_pos_label", contentType = "label") {
            SettingsSectionLabel("Position")
        }

        item(key = "diag_pos_control", contentType = "segmented") {
            SettingsSegmentedControl(
                options = EditorInlineDiagnosticsPosition.entries,
                selected = position,
                label = {
                    when (it) {
                        EditorInlineDiagnosticsPosition.BelowLine -> "Below line"
                        EditorInlineDiagnosticsPosition.EndOfLine -> "End of line"
                    }
                },
                onSelect = { position ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(position = position))
                        }
                    }
                },
            )
        }

        item(key = "diag_sev_label", contentType = "label") {
            SettingsSectionLabel("Minimum severity")
        }

        item(key = "diag_sev_control", contentType = "segmented") {
            SettingsSegmentedControl(
                options = EditorDiagnosticSeverity.entries,
                selected = minSeverity,
                label = {
                    when (it) {
                        EditorDiagnosticSeverity.Error -> "Error"
                        EditorDiagnosticSeverity.Warning -> "Warn"
                        EditorDiagnosticSeverity.Information -> "Info"
                        EditorDiagnosticSeverity.Hint -> "Hint"
                    }
                },
                onSelect = { severity ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(minSeverity = severity))
                        }
                    }
                },
            )
        }

        item(key = "diag_display_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Only current line",
                    description = "Keep diagnostic pills focused on the active cursor line",
                    checked = onlyCurrentLine,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(onlyCurrentLine = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show multiple per line",
                    description = "Display all eligible diagnostics instead of only highest severity",
                    checked = showMultiplePerLine,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(showMultiplePerLine = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show source",
                    description = "Prepend the language server or linter name",
                    checked = showSource,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(showSource = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show code",
                    description = "Append diagnostic rule codes when available",
                    checked = showCode,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(showCode = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Max message length",
                    valueLabel = if (maxMessageLength == 0) "Unlimited" else "$maxMessageLength",
                    value = maxMessageLength.toFloat(),
                    valueRange = 0f..200f,
                    stepSize = 10f,
                    steps = 19,
                    onValueChange = { raw ->
                        val rounded = (raw / 10f).roundToInt() * 10
                        if (rounded != maxMessageLength) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(maxMessageLength = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Font size scale",
                    valueLabel = "${(fontSizeScale * 100).roundToInt()}%",
                    value = fontSizeScale,
                    valueRange = 0.6f..1.1f,
                    stepSize = 0.05f,
                    steps = 9,
                    onValueChange = { raw ->
                        val rounded = (raw * 20f).roundToInt() / 20f
                        if (rounded != fontSizeScale) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(fontSizeScale = rounded))
                                }
                            }
                        }
                    },
                )
            }
        }

        item(key = "diag_style_label", contentType = "label") {
            SettingsSectionLabel("Appearance")
        }

        item(key = "diag_style_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Pill background",
                    description = "Draw a tinted rounded pill behind messages",
                    checked = showPillBackground,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(showPillBackground = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Pill background opacity",
                    valueLabel = "${(pillBackgroundAlpha * 100).roundToInt()}%",
                    value = pillBackgroundAlpha,
                    valueRange = 0.05f..0.4f,
                    stepSize = 0.05f,
                    steps = 6,
                    onValueChange = { raw ->
                        val rounded = (raw * 20f).roundToInt() / 20f
                        if (rounded != pillBackgroundAlpha) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(pillBackgroundAlpha = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Accent bar",
                    description = "Draw a vertical severity bar on below-line pills",
                    checked = showAccentBar,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(showAccentBar = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Accent bar width",
                    valueLabel = String.format(Locale.US, "%.1f dp", accentBarWidthDp),
                    value = accentBarWidthDp,
                    valueRange = 1f..6f,
                    stepSize = 0.5f,
                    steps = 9,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != accentBarWidthDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(accentBarWidthDp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Highlight line background",
                    description = "Tint the full line containing the diagnostic",
                    checked = highlightLineBackground,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(highlightLineBackground = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Line tint opacity",
                    valueLabel = "${(lineBackgroundAlpha * 100).roundToInt()}%",
                    value = lineBackgroundAlpha,
                    valueRange = 0.02f..0.3f,
                    stepSize = 0.02f,
                    steps = 13,
                    onValueChange = { raw ->
                        val rounded = (raw * 50f).roundToInt() / 50f
                        if (rounded != lineBackgroundAlpha) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(lineBackgroundAlpha = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Text opacity",
                    valueLabel = "${(textAlpha * 100).roundToInt()}%",
                    value = textAlpha,
                    valueRange = 0.4f..1.0f,
                    stepSize = 0.05f,
                    steps = 11,
                    onValueChange = { raw ->
                        val rounded = (raw * 20f).roundToInt() / 20f
                        if (rounded != textAlpha) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(inlineDiagnostics = it.inlineDiagnostics.copy(textAlpha = rounded))
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}
