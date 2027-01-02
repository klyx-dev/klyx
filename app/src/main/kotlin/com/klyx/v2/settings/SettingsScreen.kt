package com.klyx.v2.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardTab
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.klyx.BuildConfig
import com.klyx.core.resources.FontOption
import com.klyx.core.settings.Settings
import com.klyx.core.settings.SettingsStore
import com.klyx.v2.navigation.Route
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.math.roundToInt
import com.klyx.core.BuildConfig as CoreBuildConfig

@Composable
fun SettingsScreen(
    onClose: () -> Unit,
    onNavigate: (Route) -> Unit,
    onOpenSettingsFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settingsStore: SettingsStore = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var showResetSheet by remember { mutableStateOf(false) }

    val activeFont = FontOption.fromId(settings.editor.font.family)
    (
        val restorePreviousSession,
        val previewTabs,
        val autoSave,
        val autoSaveDelayMs
    ) = settings.workspace

    val indentSummary = if (settings.editor.indent.insertSpaces) {
        "${settings.editor.indent.tabSize} spaces"
    } else {
        "Tabs · ${settings.editor.indent.tabSize}"
    }
    val lspSummary = if (settings.lsp.customServers.isEmpty()) {
        if (settings.lsp.showInlayHints) "Hints on" else "Hints off"
    } else {
        "${settings.lsp.customServers.size} custom"
    }

    SettingsScaffold(
        title = "Settings",
        onClose = onClose,
        modifier = modifier,
    ) {
        item(key = "appearance", contentType = "card") {
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Outlined.Contrast,
                    title = "Appearance",
                    value = settings.appearance.themeMode.name,
                    onClick = { onNavigate(Route.SettingsAppearance) },
                )
            }
        }

        item(key = "editor_section_label", contentType = "label") {
            SettingsSectionLabel("Editor")
        }

        item(key = "editor_group", contentType = "card") {
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Outlined.TextFields,
                    title = "Font",
                    value = "${activeFont.label} · ${settings.editor.font.sizeSp.roundToInt()} sp",
                    onClick = { onNavigate(Route.SettingsFont) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.Visibility,
                    title = "Display",
                    value = if (settings.editor.display.wordWrap) "Wrap on" else "Wrap off",
                    onClick = { onNavigate(Route.SettingsDisplay) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.Edit,
                    title = "Cursor",
                    value = settings.editor.cursor.style.name,
                    onClick = { onNavigate(Route.SettingsCursor) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.Map,
                    title = "Minimap",
                    value = if (settings.editor.minimap.enabled) "On" else "Off",
                    onClick = { onNavigate(Route.SettingsMinimap) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.WarningAmber,
                    title = "Inline diagnostics",
                    value = if (settings.editor.inlineDiagnostics.enabled) "On" else "Off",
                    onClick = { onNavigate(Route.SettingsInlineDiagnostics) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.AutoMirrored.Outlined.KeyboardTab,
                    title = "Indentation",
                    value = indentSummary,
                    onClick = { onNavigate(Route.SettingsIndentation) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.Tune,
                    title = "Behavior & save",
                    onClick = { onNavigate(Route.SettingsBehavior) },
                )
            }
        }

        item(key = "workspace_section_label", contentType = "label") {
            SettingsSectionLabel("Workspace")
        }

        item(key = "workspace_group", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Restore previous session",
                    description = "Reopen folders, tabs, cursor, scroll position, and unsaved edits",
                    checked = restorePreviousSession,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateWorkspace {
                                it.copy(restorePreviousSession = enabled)
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Preview tabs",
                    description = "Reuse a single temporary tab when previewing files",
                    checked = previewTabs,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateWorkspace {
                                it.copy(previewTabs = enabled)
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Auto save",
                    description = "Automatically write modified files after a short pause",
                    checked = autoSave,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateWorkspace {
                                it.copy(autoSave = enabled)
                            }
                        }
                    },
                )
                if (autoSave) {
                    SettingsDivider()
                    SettingsSliderRow(
                        title = "Auto save delay",
                        valueLabel = "$autoSaveDelayMs ms",
                        value = autoSaveDelayMs.toFloat(),
                        valueRange = 200f..3000f,
                        stepSize = 100f,
                        steps = 27,
                        onValueChange = { raw ->
                            val rounded = (raw / 100f).roundToInt() * 100
                            if (rounded != autoSaveDelayMs) {
                                scope.launch {
                                    settingsStore.updateWorkspace {
                                        it.copy(autoSaveDelayMs = rounded)
                                    }
                                }
                            }
                        },
                    )
                }
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.Memory,
                    title = "Language servers",
                    value = lspSummary,
                    onClick = { onNavigate(Route.SettingsLsp) },
                )
            }
        }

        item(key = "general_section_label", contentType = "label") {
            SettingsSectionLabel("General")
        }

        item(key = "general_group", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Storage permission prompt",
                    description = "Ask for All files access on startup when not granted",
                    checked = !settings.general.hideStoragePermissionPrompt,
                    onCheckedChange = { showPrompt ->
                        scope.launch {
                            settingsStore.updateGeneral {
                                it.copy(hideStoragePermissionPrompt = !showPrompt)
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Termux permission prompt",
                    description = "Ask before running language servers in Termux",
                    checked = !settings.general.hideTermuxPermissionPrompt,
                    onCheckedChange = { showPrompt ->
                        scope.launch {
                            settingsStore.updateGeneral {
                                it.copy(hideTermuxPermissionPrompt = !showPrompt)
                            }
                        }
                    },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.DataObject,
                    title = "Edit settings.json",
                    value = "JSON",
                    onClick = onOpenSettingsFile,
                )
            }
        }

        item(key = "about_section_label", contentType = "label") {
            SettingsSectionLabel("About")
        }

        item(key = "about_group", contentType = "card") {
            SettingsCard {
                SettingsInfoRow(
                    icon = Icons.Outlined.Info,
                    title = "Version",
                    value = "${BuildConfig.VERSION_NAME} (${CoreBuildConfig.SHORT_COMMIT})",
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.Terminal,
                    title = "View logs",
                    onClick = { onNavigate(Route.SettingsLogs) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.BugReport,
                    title = "Crash reports",
                    onClick = { onNavigate(Route.SettingsCrashes) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.ContentCopy,
                    title = "Copy debug info",
                    showChevron = false,
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText(
                                "Klyx debug info",
                                buildDebugInfo(settings),
                            )
                        )
                        Toast.makeText(context, "Debug info copied", Toast.LENGTH_SHORT).show()
                    },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = "Open source licenses",
                    onClick = { onNavigate(Route.SettingsLicenses) },
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.RestartAlt,
                    title = "Reset all settings",
                    iconTint = colors.error,
                    titleColor = colors.error,
                    showChevron = false,
                    onClick = { showResetSheet = true },
                )
            }
        }
    }

    ResetSettingsSheet(
        visible = showResetSheet,
        onDismiss = { showResetSheet = false },
        onConfirm = {
            scope.launch {
                settingsStore.reset()
            }
        },
    )
}

private fun buildDebugInfo(settings: Settings): String = buildString {
    appendLine("Klyx ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})")
    appendLine("Commit: ${CoreBuildConfig.SHORT_COMMIT} (branch: ${CoreBuildConfig.BRANCH})")
    appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
    appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
    appendLine("Theme: ${settings.appearance.themeMode} (dynamicColor=${settings.appearance.dynamicColor})")
    appendLine(
        "Editor: font=${settings.editor.font.family} ${settings.editor.font.sizeSp}sp, " +
                "lineHeight=${settings.editor.font.lineHeightMultiplier}, " +
                "wrap=${settings.editor.display.wordWrap}, " +
                "tab=${settings.editor.indent.tabSize}, spaces=${settings.editor.indent.insertSpaces}"
    )
    appendLine(
        "Workspace: restore=${settings.workspace.restorePreviousSession}, " +
                "autoSave=${settings.workspace.autoSave} (${settings.workspace.autoSaveDelayMs}ms)"
    )
    appendLine("LSP: inlayHints=${settings.lsp.showInlayHints}, customServers=${settings.lsp.customServers.size}")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResetSettingsSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Reset all settings?",
                style = typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                text = "This restores appearance and editor preferences to their default values.",
                style = typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { dismissWithAnimation {} },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = { dismissWithAnimation(onConfirm) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.error,
                        contentColor = colors.onError,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Reset")
                }
            }
        }
    }
}
