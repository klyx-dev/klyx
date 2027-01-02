package com.klyx.core.settings

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Settings(
    val version: Int = CURRENT_VERSION,
    val general: GeneralSettings = GeneralSettings(),
    val appearance: AppearanceSettings = AppearanceSettings(),
    val editor: EditorSettings = EditorSettings(),
    val workspace: WorkspaceSettings = WorkspaceSettings(),
    val lsp: LspSettings = LspSettings(),
    val keybindings: Map<String, String> = emptyMap(),
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

@Serializable
data class GeneralSettings(
    val onboardingCompleted: Boolean = false,
    val hideTermuxPermissionPrompt: Boolean = false,
    val hideStoragePermissionPrompt: Boolean = false,
)

@Serializable
data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false
)

@Serializable
enum class ThemeMode {
    @SerialName("dark")
    Dark,

    @SerialName("light")
    Light,

    @SerialName("system")
    System,
}

@Serializable
data class WorkspaceSettings(
    val restorePreviousSession: Boolean = true,
    val previewTabs: Boolean = true,
    val autoSave: Boolean = false,
    val autoSaveDelayMs: Int = 500,
)

@Serializable
data class LspSettings(
    val showInlayHints: Boolean = true,
    val customServers: List<CustomLspServer> = emptyList(),
)

@Serializable
data class CustomLspServer(
    val languageId: String,
    val extensions: List<String> = emptyList(),
    val command: String = "",
    val args: List<String> = emptyList(),
    val port: Int = 0,
    val manualSocket: Boolean = false,
    val supportsContentOnly: Boolean = false,
)
