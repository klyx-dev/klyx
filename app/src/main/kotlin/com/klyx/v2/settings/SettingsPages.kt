package com.klyx.v2.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.klyx.core.resources.FontOption
import com.klyx.core.settings.EditorLinkClickMode
import com.klyx.core.settings.EditorTextDirection
import com.klyx.core.settings.EditorWhitespaceMode
import com.klyx.core.settings.SettingsStore
import com.klyx.core.settings.ThemeMode
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.Locale
import kotlin.math.roundToInt

private val TabSizeOptions = listOf(2, 4, 8)

@Composable
fun AppearanceSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val scope = rememberCoroutineScope()
    (val themeMode, val dynamicColor) = settings.appearance

    SettingsScaffold(
        title = "Appearance",
        onBack = onBack,
        modifier = modifier,
    ) {
        item(key = "scheme_label", contentType = "label") {
            SettingsSectionLabel("Color scheme")
        }

        item(key = "scheme_control", contentType = "segmented") {
            SettingsSegmentedControl(
                options = ThemeMode.entries,
                selected = themeMode,
                label = { it.name },
                onSelect = { mode ->
                    scope.launch {
                        settingsStore.updateAppearance { it.copy(themeMode = mode) }
                    }
                },
            )
        }

        item(key = "dynamic_color", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Dynamic color",
                    description = "Adapt interface and editor accent colors to your device wallpaper.",
                    checked = dynamicColor,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateAppearance { it.copy(dynamicColor = enabled) }
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun FontSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val scope = rememberCoroutineScope()
    (
        val family,
        val sizeSp,
        val minSizeSp,
        val maxSizeSp,
        val lineHeightMultiplier,
        val ligatures
    ) = settings.editor.font

    val activeFont = FontOption.fromId(family)

    var showFontSheet by remember { mutableStateOf(false) }

    SettingsScaffold(
        title = "Font",
        onBack = onBack,
        modifier = modifier,
    ) {
        item(key = "font_card", contentType = "card") {
            SettingsCard {
                SettingsNavRow(
                    title = "Font family",
                    value = activeFont.label,
                    onClick = { showFontSheet = true },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Font size",
                    valueLabel = "${sizeSp.roundToInt()} sp",
                    value = sizeSp,
                    valueRange = 8f..32f,
                    stepSize = 1f,
                    steps = 23,
                    onValueChange = { size ->
                        val rounded = size.roundToInt().toFloat()
                        if (rounded != sizeSp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(font = it.font.copy(sizeSp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Line height",
                    valueLabel = String.format(Locale.US, "%.2f×", lineHeightMultiplier),
                    value = lineHeightMultiplier,
                    valueRange = 1.0f..2.2f,
                    stepSize = 0.1f,
                    steps = 11,
                    onValueChange = { mult ->
                        val rounded = (mult * 10f).roundToInt() / 10f
                        if (rounded != lineHeightMultiplier) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(font = it.font.copy(lineHeightMultiplier = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Font ligatures",
                    description = "Combine sequences like => and !=",
                    checked = ligatures,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(font = it.font.copy(ligatures = enabled))
                            }
                        }
                    },
                )
            }
        }

        item(key = "zoom_label", contentType = "label") {
            SettingsSectionLabel("Pinch zoom limits")
        }

        item(key = "zoom_card", contentType = "card") {
            SettingsCard {
                SettingsSliderRow(
                    title = "Minimum size",
                    valueLabel = "${minSizeSp.roundToInt()} sp",
                    value = minSizeSp,
                    valueRange = 6f..18f,
                    stepSize = 1f,
                    steps = 11,
                    onValueChange = { raw ->
                        val rounded = raw.roundToInt().toFloat()
                        if (rounded != minSizeSp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(font = it.font.copy(minSizeSp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Maximum size",
                    valueLabel = "${maxSizeSp.roundToInt()} sp",
                    value = maxSizeSp,
                    valueRange = 20f..64f,
                    stepSize = 2f,
                    steps = 21,
                    onValueChange = { raw ->
                        val rounded = ((raw / 2f).roundToInt() * 2).toFloat()
                        if (rounded != maxSizeSp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(font = it.font.copy(maxSizeSp = rounded))
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    FontPickerSheet(
        visible = showFontSheet,
        selected = activeFont,
        onDismiss = { showFontSheet = false },
        onSelect = { selectedFont ->
            scope.launch {
                settingsStore.updateEditor {
                    it.copy(font = it.font.copy(family = selectedFont.id))
                }
            }
        },
    )
}

@Composable
fun DisplaySettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val scope = rememberCoroutineScope()
    (
        val wordWrap,
        val lineNumbers,
        val relativeLineNumbers,
        val pinLineNumbers,
        val whitespaceMode,
        val showEndOfLine,
        val indentGuides,
        val indentGuideWidthDp,
        val activeIndentGuideWidthDp,
        val rainbowBrackets,
        val codeFolding,
        val autoFoldEnabled,
        val stickyScroll,
        val maxStickyLines,
        val showScrollbars,
        val showSymbolBar,
        val rightMarginColumn,
        val rightMarginWidthDp,
        val scrollBeyondLastLine,
        val extraBottomLines,
        val scrollBeyondLastColumn,
        val selectionCornerRadiusDp,
        val textDirection
    ) = settings.editor.display

    SettingsScaffold(
        title = "Display",
        onBack = onBack,
        modifier = modifier,
    ) {
        item(key = "layout_label", contentType = "label") {
            SettingsSectionLabel("Editor view")
        }

        item(key = "layout_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Word wrap",
                    description = "Soft-wrap long lines inside the viewport",
                    checked = wordWrap,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(wordWrap = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Sticky scroll",
                    description = "Pin enclosing scopes while scrolling",
                    checked = stickyScroll,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(stickyScroll = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Max sticky lines",
                    valueLabel = "$maxStickyLines",
                    value = maxStickyLines.toFloat(),
                    valueRange = 1f..10f,
                    stepSize = 1f,
                    steps = 8,
                    onValueChange = { raw ->
                        val rounded = raw.roundToInt()
                        if (rounded != maxStickyLines) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(display = it.display.copy(maxStickyLines = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show scrollbars",
                    description = "Display vertical and horizontal scrollbars",
                    checked = showScrollbars,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(showScrollbars = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Symbol bar",
                    description = "Show quick symbol and Tab keys above the status bar",
                    checked = showSymbolBar,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(showSymbolBar = enabled))
                            }
                        }
                    },
                )
            }
        }

        item(key = "dir_label", contentType = "label") {
            SettingsSectionLabel("Text direction")
        }

        item(key = "dir_control", contentType = "segmented") {
            SettingsSegmentedControl(
                options = EditorTextDirection.entries,
                selected = textDirection,
                label = { it.name },
                onSelect = { direction ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(display = it.display.copy(textDirection = direction))
                        }
                    }
                },
            )
        }

        item(key = "gutter_label", contentType = "label") {
            SettingsSectionLabel("Gutter & folding")
        }

        item(key = "gutter_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Line numbers",
                    description = "Show line numbers in the gutter",
                    checked = lineNumbers,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(lineNumbers = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Relative line numbers",
                    description = "Show line distances relative to the cursor line",
                    checked = relativeLineNumbers,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(relativeLineNumbers = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Pin line numbers",
                    description = "Keep line numbers visible while scrolling horizontally",
                    checked = pinLineNumbers,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(pinLineNumbers = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Code folding",
                    description = "Show folding chevrons on collapsible blocks",
                    checked = codeFolding,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(codeFolding = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Auto fold",
                    description = "Automatically collapse foldable regions when opening files",
                    checked = autoFoldEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(autoFoldEnabled = enabled))
                            }
                        }
                    },
                )
            }
        }

        item(key = "ws_label", contentType = "label") {
            SettingsSectionLabel("Render whitespace")
        }

        item(key = "ws_control", contentType = "segmented") {
            SettingsSegmentedControl(
                options = EditorWhitespaceMode.entries,
                selected = whitespaceMode,
                label = { it.name },
                onSelect = { mode ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(display = it.display.copy(whitespaceMode = mode))
                        }
                    }
                },
            )
        }

        item(key = "guides_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Show end of line",
                    description = "Draw line-ending markers at the end of each line",
                    checked = showEndOfLine,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(showEndOfLine = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Rainbow brackets",
                    description = "Color-code nested bracket pairs",
                    checked = rainbowBrackets,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(rainbowBrackets = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Indent guides",
                    description = "Draw vertical guides along indentation levels",
                    checked = indentGuides,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(indentGuides = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Indent guide width",
                    valueLabel = String.format(Locale.US, "%.1f dp", indentGuideWidthDp),
                    value = indentGuideWidthDp,
                    valueRange = 0.5f..4f,
                    stepSize = 0.5f,
                    steps = 6,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != indentGuideWidthDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(display = it.display.copy(indentGuideWidthDp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Active guide width",
                    valueLabel = String.format(Locale.US, "%.1f dp", activeIndentGuideWidthDp),
                    value = activeIndentGuideWidthDp,
                    valueRange = 0.5f..4f,
                    stepSize = 0.5f,
                    steps = 6,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != activeIndentGuideWidthDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(display = it.display.copy(activeIndentGuideWidthDp = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Right margin column",
                    valueLabel = if (rightMarginColumn == 0) "Off" else "$rightMarginColumn",
                    value = rightMarginColumn.toFloat(),
                    valueRange = 0f..160f,
                    stepSize = 10f,
                    steps = 15,
                    onValueChange = { raw ->
                        val rounded = (raw / 10f).roundToInt() * 10
                        if (rounded != rightMarginColumn) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(display = it.display.copy(rightMarginColumn = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Right margin width",
                    valueLabel = String.format(Locale.US, "%.1f dp", rightMarginWidthDp),
                    value = rightMarginWidthDp,
                    valueRange = 0.5f..4f,
                    stepSize = 0.5f,
                    steps = 6,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != rightMarginWidthDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(display = it.display.copy(rightMarginWidthDp = rounded))
                                }
                            }
                        }
                    },
                )
            }
        }

        item(key = "viewport_label", contentType = "label") {
            SettingsSectionLabel("Viewport & selection")
        }

        item(key = "viewport_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Scroll beyond last line",
                    description = "Leave extra room below the end of the file above the keyboard",
                    checked = scrollBeyondLastLine,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(display = it.display.copy(scrollBeyondLastLine = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Extra bottom lines",
                    valueLabel = if (extraBottomLines == 0) "Auto" else "$extraBottomLines",
                    value = extraBottomLines.toFloat(),
                    valueRange = 0f..30f,
                    stepSize = 2f,
                    steps = 14,
                    onValueChange = { raw ->
                        val rounded = (raw / 2f).roundToInt() * 2
                        if (rounded != extraBottomLines) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(display = it.display.copy(extraBottomLines = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Scroll beyond last column",
                    valueLabel = "$scrollBeyondLastColumn cols",
                    value = scrollBeyondLastColumn.toFloat(),
                    valueRange = 0f..24f,
                    stepSize = 2f,
                    steps = 11,
                    onValueChange = { raw ->
                        val rounded = (raw / 2f).roundToInt() * 2
                        if (rounded != scrollBeyondLastColumn) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(display = it.display.copy(scrollBeyondLastColumn = rounded))
                                }
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Selection corner radius",
                    valueLabel = String.format(Locale.US, "%.1f dp", selectionCornerRadiusDp),
                    value = selectionCornerRadiusDp,
                    valueRange = 0f..8f,
                    stepSize = 0.5f,
                    steps = 15,
                    onValueChange = { raw ->
                        val rounded = (raw * 2f).roundToInt() / 2f
                        if (rounded != selectionCornerRadiusDp) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(display = it.display.copy(selectionCornerRadiusDp = rounded))
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun IndentationSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val scope = rememberCoroutineScope()
    (
        val tabSize,
        val insertSpaces,
        val autoIndent,
        val softWrapIndent,
        val matchBrackets
    ) = settings.editor.indent

    SettingsScaffold(
        title = "Indentation",
        onBack = onBack,
        modifier = modifier,
    ) {
        item(key = "tab_size_label", contentType = "label") {
            SettingsSectionLabel("Tab size")
        }

        item(key = "tab_size_control", contentType = "segmented") {
            SettingsSegmentedControl(
                options = TabSizeOptions,
                selected = tabSize,
                label = { "$it spaces" },
                onSelect = { size ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(indent = it.indent.copy(tabSize = size))
                        }
                    }
                },
            )
        }

        item(key = "indent_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Insert spaces",
                    description = "Insert space characters when pressing Tab.",
                    checked = insertSpaces,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(indent = it.indent.copy(insertSpaces = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Auto indent",
                    description = "Carry indentation forward automatically on new lines.",
                    checked = autoIndent,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(indent = it.indent.copy(autoIndent = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Soft wrap indent",
                    description = "Indent wrapped continuation lines to match the block.",
                    checked = softWrapIndent,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(indent = it.indent.copy(softWrapIndent = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Match brackets",
                    description = "Highlight the matching bracket next to the cursor.",
                    checked = matchBrackets,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(indent = it.indent.copy(matchBrackets = enabled))
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun BehaviorSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val scope = rememberCoroutineScope()
    (
        val autoCloseBrackets,
        val autoDetectUrls,
        val pinchZoomEnabled,
        val linkClickMode,
        val hoverDwellMillis,
        val showDocsInTextMenu,
        val showMagnifier,
        val trimTrailingWhitespaceOnSave,
        val ensureFinalNewlineOnSave
    ) = settings.editor.behavior

    SettingsScaffold(
        title = "Behavior & save",
        onBack = onBack,
        modifier = modifier,
    ) {
        item(key = "editing_label", contentType = "label") {
            SettingsSectionLabel("Editing")
        }

        item(key = "editing_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Auto-close brackets",
                    description = "Automatically insert matching quotes and brackets.",
                    checked = autoCloseBrackets,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(behavior = it.behavior.copy(autoCloseBrackets = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Auto-detect URLs",
                    description = "Highlight and activate links inside comments and strings.",
                    checked = autoDetectUrls,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(behavior = it.behavior.copy(autoDetectUrls = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Pinch to zoom",
                    description = "Resize editor font using a two-finger pinch gesture.",
                    checked = pinchZoomEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(behavior = it.behavior.copy(pinchZoomEnabled = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Docs in text menu",
                    description = "Show a documentation lookup item in the selection toolbar.",
                    checked = showDocsInTextMenu,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(behavior = it.behavior.copy(showDocsInTextMenu = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Selection magnifier",
                    description = "Show a loupe while dragging selection handles.",
                    checked = showMagnifier,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(behavior = it.behavior.copy(showMagnifier = enabled))
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSliderRow(
                    title = "Hover dwell delay",
                    valueLabel = "$hoverDwellMillis ms",
                    value = hoverDwellMillis.toFloat(),
                    valueRange = 150f..1200f,
                    stepSize = 50f,
                    steps = 20,
                    onValueChange = { raw ->
                        val rounded = ((raw / 50f).roundToInt() * 50).toLong()
                        if (rounded != hoverDwellMillis) {
                            scope.launch {
                                settingsStore.updateEditor {
                                    it.copy(behavior = it.behavior.copy(hoverDwellMillis = rounded))
                                }
                            }
                        }
                    },
                )
            }
        }

        item(key = "link_label", contentType = "label") {
            SettingsSectionLabel("Link click mode")
        }

        item(key = "link_control", contentType = "segmented") {
            SettingsSegmentedControl(
                options = EditorLinkClickMode.entries,
                selected = linkClickMode,
                label = {
                    when (it) {
                        EditorLinkClickMode.LongPress -> "Long press"
                        EditorLinkClickMode.SingleTap -> "Single tap"
                        EditorLinkClickMode.CtrlTap -> "Ctrl+tap"
                    }
                },
                onSelect = { mode ->
                    scope.launch {
                        settingsStore.updateEditor {
                            it.copy(behavior = it.behavior.copy(linkClickMode = mode))
                        }
                    }
                },
            )
        }

        item(key = "save_label", contentType = "label") {
            SettingsSectionLabel("On save")
        }

        item(key = "save_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Trim trailing whitespace",
                    description = "Strip extra spaces and tabs at the end of lines when saving.",
                    checked = trimTrailingWhitespaceOnSave,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(
                                    behavior = it.behavior.copy(
                                        trimTrailingWhitespaceOnSave = enabled,
                                    )
                                )
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Ensure final newline",
                    description = "Append a newline at the end of non-empty files when saving.",
                    checked = ensureFinalNewlineOnSave,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateEditor {
                                it.copy(
                                    behavior = it.behavior.copy(
                                        ensureFinalNewlineOnSave = enabled,
                                    )
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontPickerSheet(
    visible: Boolean,
    selected: FontOption,
    onDismiss: () -> Unit,
    onSelect: (FontOption) -> Unit,
) {
    if (!visible) return

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
    )
    val scope = rememberCoroutineScope()
    val dismissWithAnimation: (() -> Unit) -> Unit = { afterDismiss ->
        if (sheetState.targetValue != SheetValue.Hidden) {
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                if (!sheetState.isVisible) {
                    onDismiss()
                    afterDismiss()
                }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Font family",
                    style = typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    modifier = Modifier.align(Alignment.Center),
                )
                CircleHeaderButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = "Close",
                    onClick = { dismissWithAnimation {} },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            Surface(
                shape = SettingsCardShape,
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    FontOption.entries.forEachIndexed { index, font ->
                        val isSelected = font == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { dismissWithAnimation { onSelect(font) } }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = font.label,
                                    style = typography.bodyLarge.copy(
                                        fontFamily = font.family(),
                                        fontWeight = if (isSelected) {
                                            FontWeight.SemiBold
                                        } else {
                                            FontWeight.Normal
                                        },
                                    ),
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = "fun hello() => 42 != 0",
                                    style = typography.bodySmall.copy(fontFamily = font.family()),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (index < FontOption.entries.lastIndex) {
                            SettingsDivider()
                        }
                    }
                }
            }
        }
    }
}
