package com.klyx.core.settings

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.FileStorage
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.klyx.core.App
import com.klyx.core.settingsFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import org.koin.core.annotation.Single
import org.koin.core.annotation.Singleton
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

@Singleton
fun settingsDataStore(): DataStore<Settings> = DataStoreFactory.create(
    storage = FileStorage(
        serializer = SettingsSerializer,
        produceFile = { App.global.settingsFile }
    ),
    corruptionHandler = ReplaceFileCorruptionHandler { Settings() }
)

@Single
class SettingsStore(val store: DataStore<Settings>) {

    val data: Flow<Settings> = store.data.catch { e ->
        if (e is IOException) emit(Settings()) else throw e
    }

    val settings: StateFlow<Settings> = data.stateIn(
        scope = App.global.backgroundScope,
        initialValue = Settings(),
        started = SharingStarted.Eagerly,
    )

    val appearance: Flow<AppearanceSettings> = data.map { it.appearance }.distinctUntilChanged()
    val editor: Flow<EditorSettings> = data.map { it.editor }.distinctUntilChanged()
    val workspace: Flow<WorkspaceSettings> = data.map { it.workspace }.distinctUntilChanged()
    val lsp: Flow<LspSettings> = data.map { it.lsp }.distinctUntilChanged()

    suspend fun update(transform: suspend (Settings) -> Settings) {
        store.updateData(transform)
    }

    suspend fun updateGeneral(
        transform: (GeneralSettings) -> GeneralSettings
    ) = update { it.copy(general = transform(it.general)) }

    suspend fun updateAppearance(
        transform: (AppearanceSettings) -> AppearanceSettings
    ) = update { it.copy(appearance = transform(it.appearance)) }

    suspend fun updateEditor(
        transform: (EditorSettings) -> EditorSettings
    ) = update { it.copy(editor = transform(it.editor)) }

    suspend fun updateWorkspace(
        transform: (WorkspaceSettings) -> WorkspaceSettings
    ) = update { it.copy(workspace = transform(it.workspace)) }

    suspend fun updateLsp(
        transform: (LspSettings) -> LspSettings
    ) = update { it.copy(lsp = transform(it.lsp)) }

    suspend fun reset() = update { Settings() }

    suspend fun read(): Settings = data.first()

    suspend fun readJson(): String = settingsJson.encodeToString(Settings.serializer(), read())

    suspend fun writeJson(text: String) {
        val parsed = settingsJson.decodeFromString(Settings.serializer(), text)
        store.updateData { parsed }
    }
}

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

@OptIn(ExperimentalSerializationApi::class)
internal object SettingsSerializer : Serializer<Settings> {

    override val defaultValue: Settings get() = Settings()

    override suspend fun readFrom(input: InputStream): Settings {
        return try {
            settingsJson.decodeFromStream(Settings.serializer(), input)
        } catch (e: Exception) {
            throw CorruptionException("Cannot read settings.json", e)
        }
    }

    override suspend fun writeTo(t: Settings, output: OutputStream) {
        settingsJson.encodeToStream(Settings.serializer(), t, output)
    }
}
