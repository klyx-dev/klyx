package com.klyx.v2.workspace

import com.klyx.core.App
import com.klyx.core.info
import com.klyx.core.settings.SettingsStore
import com.klyx.core.warn
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

@Single
class SessionManager(
    private val workspace: Workspace,
    private val settingsStore: SettingsStore,
) {
    private val restoreStarted = AtomicBoolean(false)
    private val restored = CompletableDeferred<Unit>()
    private val writeMutex = Mutex()

    suspend fun restoreIfNeeded() {
        if (restoreStarted.compareAndSet(false, true)) {
            App.global.backgroundScope.launch {
                try {
                    val snapshot = readSnapshot(sessionFile)
                    if (snapshot != null) {
                        val restoreCleanTabs = settingsStore.read().workspace.restorePreviousSession
                        workspace.restoreSession(
                            snapshot = snapshot,
                            restoreCleanTabs = restoreCleanTabs,
                        )
                        info("[Session] Restored ${workspace.tabs.size} tab(s), root=${workspace.projectRoot}")
                    }
                } catch (e: Exception) {
                    warn("Could not restore editor session", e)
                } finally {
                    restored.complete(Unit)
                }
            }
        }
        restored.await()
    }

    suspend fun saveNow() {
        if (!restored.isCompleted) return

        writeMutex.withLock {
            val snapshot = withContext(Dispatchers.Main.immediate) {
                workspace.createSessionSnapshot()
            }
            val encoded = withContext(Dispatchers.Default) {
                sessionJson.encodeToString(SessionSnapshot.serializer(), snapshot)
            }
            withContext(Dispatchers.IO) {
                writeAtomically(sessionFile, encoded)
            }
        }
    }

    private suspend fun readSnapshot(file: File): SessionSnapshot? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        try {
            val raw = file.readText()
            if (raw.isBlank()) return@withContext null
            sessionJson.decodeFromString(SessionSnapshot.serializer(), raw)
        } catch (e: Exception) {
            warn("Ignoring unreadable v2 session snapshot", e)
            null
        }
    }

    private fun writeAtomically(file: File, content: String) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(parent, "${file.name}.tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(file)) {
            file.writeText(content)
            tmp.delete()
        }
    }
}
