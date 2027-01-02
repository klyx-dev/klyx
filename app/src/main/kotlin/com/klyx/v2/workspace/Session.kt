package com.klyx.v2.workspace

import com.itsvks.haumea.editor.snapshot.EditorSessionSnapshot
import com.klyx.core.App
import com.klyx.core.applicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import java.io.File

internal const val SessionFileName = "v2_session.json"

internal val sessionFile: File
    get() = App.global.applicationContext.filesDir.resolve(SessionFileName)

internal val sessionJson = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
    namingStrategy = JsonNamingStrategy.SnakeCase
    explicitNulls = false
}

@Serializable
data class SessionSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val projectRoots: List<String> = emptyList(),
    val activeProjectRoot: String? = null,
    val tabs: List<SavedTab> = emptyList(),
    val activeTabId: String? = null,
    val untitledCounter: Int = 1,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class SavedTab(
    val id: String,
    val title: String,
    val filePath: String? = null,
    val isReadOnly: Boolean = false,
    val isPreview: Boolean = false,
    val savedRevision: Int = 0,
    val isDirty: Boolean = false,
    val editor: EditorSessionSnapshot,
)
