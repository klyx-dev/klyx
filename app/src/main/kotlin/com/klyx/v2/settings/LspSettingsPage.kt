package com.klyx.v2.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.klyx.core.settings.SettingsStore
import com.klyx.v2.lsp.LspHost
import com.klyx.v2.lsp.LspStatus
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun LspSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsStore: SettingsStore = koinInject()
    val lspHost: LspHost = koinInject()
    val settings by settingsStore.settings.collectAsState()
    val statuses by lspHost.statuses.collectAsState()
    val scope = rememberCoroutineScope()
    (val showInlayHints, val customServers) = settings.lsp

    SettingsScaffold(
        title = "Language servers",
        onBack = onBack,
        modifier = modifier,
    ) {
        item(key = "lsp_features_label", contentType = "label") {
            SettingsSectionLabel("Features")
        }

        item(key = "lsp_features_card", contentType = "card") {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Show inlay hints",
                    description = "Display inline type and parameter hints from language servers",
                    checked = showInlayHints,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            settingsStore.updateLsp {
                                it.copy(showInlayHints = enabled)
                            }
                        }
                    },
                )
            }
        }

        item(key = "lsp_active_label", contentType = "label") {
            SettingsSectionLabel("Active servers")
        }

        item(key = "lsp_active_card", contentType = "card") {
            SettingsCard {
                if (statuses.isEmpty()) {
                    SettingsInfoRow(
                        title = "Running sessions",
                        value = "None",
                    )
                } else {
                    val entries = statuses.entries.toList()
                    entries.forEachIndexed { index, (val key, val value) ->
                        val label = when (value) {
                            is LspStatus.Running -> value.serverName ?: "Running"
                            LspStatus.Starting -> "Starting"
                            is LspStatus.Failed -> "Failed"
                            LspStatus.Stopped -> "Stopped"
                        }
                        SettingsNavRow(
                            title = key,
                            value = label,
                            onClick = { lspHost.restartServer(key) },
                        )
                        if (index < entries.lastIndex) {
                            SettingsDivider()
                        }
                    }
                }
            }
        }

        item(key = "lsp_custom_label", contentType = "label") {
            SettingsSectionLabel("Custom servers")
        }

        item(key = "lsp_custom_card", contentType = "card") {
            SettingsCard {
                if (customServers.isEmpty()) {
                    SettingsInfoRow(
                        title = "Configured servers",
                        value = "None",
                    )
                } else {
                    customServers.forEachIndexed { index, (val languageId, val command, val port, val manualSocket) ->
                        SettingsInfoRow(
                            title = languageId,
                            value = if (manualSocket) {
                                "127.0.0.1:$port"
                            } else {
                                command.ifBlank { "Auto" }
                            },
                        )
                        if (index < customServers.lastIndex) {
                            SettingsDivider()
                        }
                    }
                }
            }
        }
    }
}
