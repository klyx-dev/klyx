package com.klyx.runtime.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Storage
import com.klyx.core.App
import com.klyx.platform.Platform
import com.klyx.platform.currentPlatform
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import okio.Path

@Serializable
data class Settings(
    val onboardingCompleted: Boolean = false,
    val showAllProjectsTabs: Boolean = false,
    val showUndoRedoButtons: Boolean = currentPlatform != Platform.JVM,
    val showInlayHints: Boolean = true,
    val autoSave: Boolean = false,
    val autoSaveDelayMs: Int = 500,
    val previewTabs: Boolean = true,
    val editor: EditorPreferences = EditorPreferences(),
    val hideTermuxPermissionPrompt: Boolean = false,
    val roundedUi: Boolean = false,
    val cornerRadius: Int = 8,
    val fontName: String = "jetbrains_mono",
    val themeName: String = "Catppuccin Mocha",
    val lightThemeName: String = "Catppuccin Latte",
    val themeMode: ThemeMode = ThemeMode.System,
    val customLspServers: List<CustomLspServer> = emptyList(),
    val restorePreviousSession: Boolean = true,
    val keybindings: Map<String, String> = emptyMap(),
    val dynamicColor: Boolean = false,
)

/**
 * A user-defined language server, configured from Settings.
 *
 * When [manualSocket] is false the server is launched automatically
 * (on Android via a Termux bridge, on desktop as a local stdio process).
 * When true the app instead connects to `127.0.0.1:[port]` and the user
 * runs a socat listener inside Termux themselves.
 */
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

fun createDataStore(storage: Storage<Settings>): DataStore<Settings> =
    DataStoreFactory.create(storage = storage)

expect fun createDataStore(): DataStore<Settings>

expect val App.settingsFilePath: Path

val App.settingsFile: PlatformFile
    get() = PlatformFile(settingsFilePath.toString())

internal const val dataStoreFileName = "settings.json"

internal val settingsJson = Json {
    encodeDefaults = true
    prettyPrint = true
    prettyPrintIndent = "  "
    ignoreUnknownKeys = true
    namingStrategy = JsonNamingStrategy.SnakeCase
    allowComments = true
    explicitNulls = false
    isLenient = true
}
