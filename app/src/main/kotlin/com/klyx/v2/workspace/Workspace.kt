package com.klyx.v2.workspace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.itsvks.haumea.editor.EditorState
import com.itsvks.haumea.editor.settings.SaveOptions
import com.itsvks.haumea.language.Language
import com.klyx.core.io.FileRef
import com.klyx.core.io.SafDocument
import com.klyx.core.io.name
import com.klyx.core.io.path
import com.klyx.core.io.sink
import com.klyx.core.io.source
import com.klyx.core.warn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.asInputStream
import kotlinx.io.asOutputStream
import kotlinx.io.buffered
import org.koin.core.annotation.Single
import com.itsvks.haumea.editor.settings.EditorSettings as HaumeaEditorSettings

@Single
class Workspace : AutoCloseable {

    private val saveMutex = Mutex()
    private var untitledCounter = 1

    val tabs = mutableStateListOf<EditorTab>()
    val projects = mutableStateListOf<FileRef>()

    var activeTabId by mutableStateOf<String?>(null)
        private set

    var projectRoot by mutableStateOf<FileRef?>(null)
        private set

    var projectName by mutableStateOf<String?>(null)
        private set

    var showFindBar by mutableStateOf(false)
        private set

    var onTabSaved: ((EditorTab) -> Unit)? = null
    var onTabClosed: ((String) -> Unit)? = null

    fun openFindBar() {
        showFindBar = true
    }

    fun closeFindBar() {
        showFindBar = false
        tabs.forEach { it.state.clearSearch() }
    }

    fun toggleFindBar() {
        if (showFindBar) closeFindBar() else openFindBar()
    }

    var editorSettings by mutableStateOf(HaumeaEditorSettings())
        private set

    var saveOptions by mutableStateOf(SaveOptions())
        private set

    val activeTab: EditorTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    fun setProject(root: FileRef?) {
        if (root != null && projects.none { it.path == root.path }) {
            projects.add(root)
        }
        projectRoot = root
        projectName = root?.name
    }

    fun removeProject(root: FileRef) {
        projects.removeAll { it.path == root.path }
        if (projectRoot?.path == root.path) {
            val next = projects.lastOrNull()
            projectRoot = next
            projectName = next?.name
        }
    }

    fun applySettings(
        settings: HaumeaEditorSettings,
        saveOptions: SaveOptions = this.saveOptions,
    ) {
        this.saveOptions = saveOptions
        if (editorSettings == settings) return
        editorSettings = settings
        tabs.forEach { it.state.updateSettings(settings) }
    }

    @IgnorableReturnValue
    suspend fun openFile(
        file: FileRef,
        select: Boolean = true,
        readOnly: Boolean = false,
        preview: Boolean = false,
    ): EditorTab = withContext(Dispatchers.Main.immediate) {
        val tabId = file.path
        tabs.firstOrNull { it.id == tabId }?.let { existing ->
            if (!preview) existing.promote()
            if (select) activeTabId = existing.id
            return@withContext existing
        }

        val state = EditorState(
            language = Language.forFileName(file.name),
            settings = editorSettings,
            readOnly = readOnly,
        )
        try {
            loadFileIntoState(file, state)
        } catch (e: Throwable) {
            state.close()
            throw e
        }

        tabs.firstOrNull { it.id == tabId }?.let { raced ->
            state.close()
            if (!preview) raced.promote()
            if (select) activeTabId = raced.id
            return@withContext raced
        }

        val tab = EditorTab(
            id = tabId,
            title = file.name,
            file = file,
            state = state,
            isReadOnly = readOnly,
            isPreview = preview,
        )
        tab.commitBaseline()

        val replaceIndex = if (preview) {
            tabs.indexOfFirst { it.isPreview && !it.isDirty }
        } else {
            -1
        }
        if (replaceIndex >= 0) {
            val previous = tabs[replaceIndex]
            tabs[replaceIndex] = tab
            onTabClosed?.invoke(previous.id)
            previous.close()
        } else {
            tabs.add(tab)
        }

        if (select || activeTabId == null) activeTabId = tab.id
        tab
    }

    fun promoteTab(id: String) {
        tabs.firstOrNull { it.id == id }?.promote()
    }

    @IgnorableReturnValue
    fun newUntitledTab(
        title: String? = null,
        initialText: String = "",
        language: Language = Language.Kotlin,
        select: Boolean = true,
    ): EditorTab {
        val index = untitledCounter++
        val id = "untitled-$index"
        val tabTitle = title ?: "untitled_$index.kt"
        val state = EditorState(
            initialText = initialText,
            language = language,
            settings = editorSettings,
        )
        state.setVcsBaselineText(initialText)

        val tab = EditorTab(
            id = id,
            title = tabTitle,
            file = null,
            state = state,
            savedRevision = state.revision,
        )
        tabs.add(tab)
        if (select || activeTabId == null) activeTabId = tab.id
        return tab
    }

    fun selectTab(id: String) {
        if (tabs.any { it.id == id }) {
            activeTabId = id
        }
    }

    fun activateAdjacentTab(step: Int) {
        if (tabs.size <= 1) return
        val currentIndex = tabs.indexOfFirst { it.id == activeTabId }.coerceAtLeast(0)
        val nextIndex = (currentIndex + step).mod(tabs.size)
        activeTabId = tabs[nextIndex].id
    }

    @IgnorableReturnValue
    fun closeTab(id: String): Boolean {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return false

        val removed = tabs.removeAt(index)
        onTabClosed?.invoke(id)
        removed.close()

        if (activeTabId == id) {
            activeTabId = tabs.getOrNull((index - 1).coerceAtLeast(0))?.id
        }
        return true
    }

    @IgnorableReturnValue
    fun closeActiveTab(): Boolean {
        val current = activeTabId ?: return false
        return closeTab(current)
    }

    @IgnorableReturnValue
    suspend fun saveTab(tab: EditorTab): Boolean {
        val file = tab.file ?: return false
        if (tab.isReadOnly) return false

        return saveMutex.withLock {
            val savedRev = when (file) {
                is FileRef.Local -> withContext(Dispatchers.Main.immediate) {
                    tab.state.saveTo(
                        file = file.file,
                        options = saveOptions,
                    )
                }

                is FileRef.Saf -> {
                    val output = withContext(Dispatchers.IO) {
                        file.sink().buffered().asOutputStream()
                    }
                    try {
                        withContext(Dispatchers.Main.immediate) {
                            tab.state.writeToAsync(
                                output = output,
                                options = saveOptions,
                            )
                        }
                    } finally {
                        withContext(NonCancellable + Dispatchers.IO) {
                            output.close()
                        }
                    }.also {
                        SafDocument.invalidate(file.uri)
                    }
                }
            }
            withContext(Dispatchers.Main.immediate) {
                if (savedRev == tab.state.revision) {
                    tab.commitBaseline(savedRev)
                } else {
                    tab.markSaved(savedRev)
                }
            }
            onTabSaved?.invoke(tab)
            true
        }
    }

    @IgnorableReturnValue
    suspend fun saveActiveTab(): Boolean {
        val current = activeTab ?: return false
        return saveTab(current)
    }

    suspend fun saveAllTabs() {
        tabs.toList().forEach { tab ->
            if (tab.file != null && tab.isDirty) {
                saveTab(tab)
            }
        }
    }

    fun createSessionSnapshot(): SessionSnapshot = SessionSnapshot(
        projectRoots = projects.map { it.path },
        activeProjectRoot = projectRoot?.path,
        tabs = tabs.map { tab ->
            val includeText = tab.file == null || tab.isDirty
            SavedTab(
                id = tab.id,
                title = tab.title,
                filePath = tab.file?.path,
                isReadOnly = tab.isReadOnly,
                isPreview = tab.isPreview,
                savedRevision = tab.savedRevision,
                isDirty = tab.isDirty,
                editor = tab.state.captureSessionSnapshot(includeText = includeText),
            )
        },
        activeTabId = activeTabId,
        untitledCounter = untitledCounter,
    )

    suspend fun restoreSession(
        snapshot: SessionSnapshot,
        restoreCleanTabs: Boolean = true,
    ) = withContext(Dispatchers.Main.immediate) {
        if (snapshot.untitledCounter > untitledCounter) {
            untitledCounter = snapshot.untitledCounter
        }

        if (restoreCleanTabs) {
            snapshot.projectRoots.forEach { path ->
                if (projects.none { it.path == path }) {
                    projects.add(FileRef(path))
                }
            }
            if (projectRoot == null && snapshot.activeProjectRoot != null) {
                setProject(FileRef(snapshot.activeProjectRoot))
            }
        }

        val tabsToRestore = if (restoreCleanTabs) {
            snapshot.tabs
        } else {
            snapshot.tabs.filter { it.filePath == null || it.isDirty }
        }

        for (saved in tabsToRestore) {
            if (tabs.any { it.id == saved.id }) continue

            val file = saved.filePath?.let { FileRef(it) }
            val state = EditorState(
                language = Language(saved.editor.languageId),
                settings = editorSettings,
                readOnly = saved.isReadOnly,
            )
            try {
                if (file == null || saved.editor.text != null) {
                    state.restoreSessionSnapshot(
                        snapshot = saved.editor,
                        restoreSettings = false,
                        restoreHistory = true,
                    )
                    tabs.add(
                        EditorTab(
                            id = saved.id,
                            title = saved.title,
                            file = file,
                            state = state,
                            isReadOnly = saved.isReadOnly,
                            isPreview = false,
                            savedRevision = saved.savedRevision,
                        )
                    )
                } else {
                    loadFileIntoState(file, state)
                    state.restoreSessionSnapshot(
                        snapshot = saved.editor,
                        restoreSettings = false,
                        restoreHistory = false,
                    )
                    val tab = EditorTab(
                        id = saved.id,
                        title = saved.title,
                        file = file,
                        state = state,
                        isReadOnly = saved.isReadOnly,
                        isPreview = saved.isPreview,
                        savedRevision = state.revision,
                    )
                    tab.commitBaseline(state.revision)
                    tabs.add(tab)
                }
            } catch (e: CancellationException) {
                state.close()
                throw e
            } catch (e: Exception) {
                state.close()
                warn("Skipping tab ${saved.title} during session restore", e)
            }
        }

        if (activeTabId == null && tabs.isNotEmpty()) {
            val preferred = snapshot.activeTabId
            activeTabId = if (preferred != null && tabs.any { it.id == preferred }) {
                preferred
            } else {
                tabs.first().id
            }
        }
    }

    private suspend fun loadFileIntoState(file: FileRef, state: EditorState) {
        when (file) {
            is FileRef.Local -> state.loadFrom(file.file)
            is FileRef.Saf -> {
                val input = withContext(Dispatchers.IO) {
                    file.source().buffered().asInputStream()
                }
                try {
                    state.loadFrom(input)
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) {
                        input.close()
                    }
                }
            }
        }
    }

    override fun close() {
        tabs.forEach { it.close() }
        tabs.clear()
        activeTabId = null
    }
}
