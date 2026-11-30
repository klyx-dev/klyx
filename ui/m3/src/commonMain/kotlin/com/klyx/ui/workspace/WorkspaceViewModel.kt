package com.klyx.ui.workspace

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokar.sonner.ToastType
import com.dokar.sonner.ToasterState
import com.klyx.core.Disposable
import com.klyx.core.action.executeAction
import com.klyx.core.resources.FontOption
import com.klyx.lsp.EditorLsp
import com.klyx.lsp.FormatDocument
import com.klyx.lsp.RestartLanguageServer
import com.klyx.lsp.bindEditor
import com.klyx.lsp.requestHover
import com.klyx.lsp.unbindEditor
import com.klyx.runtime.action.ActivateDocument
import com.klyx.runtime.action.CloseDocument
import com.klyx.runtime.action.OpenDocument
import com.klyx.runtime.action.OpenProject
import com.klyx.runtime.action.PinDocument
import com.klyx.runtime.action.PromotePreviewDocument
import com.klyx.runtime.action.SaveActiveDocument
import com.klyx.runtime.action.SaveAllDocuments
import com.klyx.runtime.action.UnpinDocument
import com.klyx.runtime.document.DocumentPersistence
import com.klyx.runtime.editor.EditorStore
import com.klyx.runtime.settings.SettingsStore
import com.klyx.runtime.workspace.Document
import com.klyx.runtime.workspace.DocumentId
import com.klyx.runtime.workspace.Workspace
import com.klyx.runtime.workspace.WorkspaceSessionManager
import com.klyx.ui.utils.derivedState
import io.github.lumkit.sweeteditor.SweetEditorController
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.openDirectoryPicker
import io.github.vinceglb.filekit.dialogs.openFilePicker
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@Immutable
internal data class WorkspaceEditorState(
    val documents: ImmutableList<Document> = persistentListOf(),
    val selectedId: DocumentId? = null,
    val dirty: ImmutableSet<DocumentId> = persistentSetOf(),
    val closing: ImmutableList<String> = persistentListOf(),
    val pinned: ImmutableSet<DocumentId> = persistentSetOf(),
    val previews: ImmutableSet<DocumentId> = persistentSetOf(),
)

internal expect fun retainWorkspaceFileAccess(file: PlatformFile)

@KoinViewModel
class WorkspaceViewModel(
    private val workspace: Workspace,
    private val editors: EditorStore,
    private val persistence: DocumentPersistence,
    private val toaster: ToasterState,
    private val sessions: WorkspaceSessionManager,
    private val lsp: EditorLsp,
    settingsStore: SettingsStore,
) : ViewModel() {

    internal val editorFont = derivedState(settingsStore.settings, FontOption.Default) {
        FontOption.fromId(it.fontName)
    }

    private val dirtyIds = workspace.buffers
        .map { buffers -> buffers.filterValues { it.isDirty }.keys }
        .distinctUntilChanged()

    internal val editorState = combine(
        workspace.documents,
        workspace.editorGroups,
        workspace.activeEditorGroupId,
        dirtyIds,
        workspace.pendingClose,
    ) { documents, groups, activeGroupId, dirty, pending ->
        val activeGroup = groups.find { it.id == activeGroupId }
        val allTabs = groups.flatMap { it.documents }
        val tabs = allTabs.map { it.documentId }.distinct()
        // prefer active-group metadata when a document appears in multiple groups.
        val metadata = (activeGroup?.documents.orEmpty() + allTabs).distinctBy { it.documentId }
        WorkspaceEditorState(
            documents = tabs.mapNotNull(documents::get).toImmutableList(),
            selectedId = activeGroup?.activeDocumentId,
            dirty = dirty.toImmutableSet(),
            closing = pending?.documentIds.orEmpty()
                .mapNotNull { documents[it]?.name }
                .toImmutableList(),
            pinned = metadata
                .filter { it.pinned }
                .map { it.documentId }
                .toImmutableSet(),
            previews = metadata
                .filter { it.preview && !it.pinned && it.documentId !in dirty }
                .map { it.documentId }
                .toImmutableSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorkspaceEditorState())

    val editorError: StateFlow<String?> = persistence.error

    init {
        viewModelScope.launch {
            lsp.lspErrors.collect { toaster.show(it, type = ToastType.Error) }
        }
    }

    fun dismissError() {
        persistence.error.value = null
    }

    private var closeJob: Job? = null

    fun resolveClose(discard: Boolean) {
        if (closeJob?.isActive == true) return
        closeJob = viewModelScope.launch { persistence.resolveClose(discard) }
    }

    fun cancelClose() {
        if (closeJob?.isActive != true) workspace.cancelClose()
    }

    fun selectDocument(id: DocumentId) = runWorkspaceAction { executeAction(ActivateDocument(id)) }

    fun closeDocument(id: DocumentId) = runWorkspaceAction { executeAction(CloseDocument(id)) }

    fun pinDocument(id: DocumentId) = runWorkspaceAction { executeAction(PinDocument(id)) }

    fun unpinDocument(id: DocumentId) = runWorkspaceAction { executeAction(UnpinDocument(id)) }

    fun promotePreviewDocument(id: DocumentId) = runWorkspaceAction { executeAction(PromotePreviewDocument(id)) }

    fun saveActive() = runWorkspaceAction { executeAction(SaveActiveDocument) }

    fun saveAll() = runWorkspaceAction { executeAction(SaveAllDocuments) }

    fun formatDocument() = runWorkspaceAction { executeAction(FormatDocument) }

    fun restartLanguageServer() = runWorkspaceAction { executeAction(RestartLanguageServer) }

    fun showHoverDocumentation() = runWorkspaceAction {
        val document = editors.activeDocumentId.value?.let(workspace::document) ?: return@runWorkspaceAction
        val cursor = editors.activeCursor.value ?: return@runWorkspaceAction
        lsp.dismissCompletionPopup()
        lsp.dismissHover()
        if (lsp.requestHover(document, cursor.line, cursor.column) == null) {
            toaster.show("No documentation at the cursor.")
        }
    }

    fun openFile(file: PlatformFile, preview: Boolean = true) = runWorkspaceAction {
        executeAction(OpenDocument(file, preview = preview))
    }

    fun openProjectPicker() = runWorkspaceAction {
        val root = FileKit.openDirectoryPicker() ?: return@runWorkspaceAction
        retainWorkspaceFileAccess(root)
        executeAction(OpenProject(root))
    }

    fun openFilePicker() = runWorkspaceAction {
        val file = FileKit.openFilePicker() ?: return@runWorkspaceAction
        retainWorkspaceFileAccess(file)
        executeAction(OpenDocument(file))
    }

    private fun runWorkspaceAction(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                sessions.awaitRestored()
                action()
            } catch (e: Exception) {
                if (e is CancellationException) ensureActive()
                toaster.show(e.message ?: "Workspace operation failed.", type = ToastType.Error)
            }
        }
    }

    internal fun isReadOnly(document: Document) = persistence.isReadOnly(document)

    internal suspend fun load(
        document: Document,
        controller: SweetEditorController,
        onLoaded: () -> Unit
    ) {
        persistence.loadDocument(document, controller, onLoaded)
    }

    internal fun bind(document: Document, controller: SweetEditorController): Disposable {
        editors.register(document.id, controller)
        persistence.bindEditor(document, controller)
        lsp.bindEditor(document, controller)
        return Disposable {
            lsp.unbindEditor(document)
            persistence.unbindEditor(controller)
            editors.unregister(document.id, controller)
        }
    }

    internal fun activate(document: Document, controller: SweetEditorController): Disposable {
        editors.setActive(document.id, controller)
        val stopCursor = controller.onCursorChanged {
            editors.updateCursor(it.cursorPosition.line, it.cursorPosition.column)
        }
        val stopChanges = controller.onTextChanged { editors.refreshUndoState() }
        return Disposable {
            stopCursor()
            stopChanges()
            editors.clearActive(controller)
        }
    }
}
