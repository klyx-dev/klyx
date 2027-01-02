package com.klyx.v2.lsp

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.itsvks.haumea.event.CodeActionSelect
import com.itsvks.haumea.event.CodeLensClick
import com.itsvks.haumea.event.DocumentColorClick
import com.itsvks.haumea.event.Event
import com.itsvks.haumea.event.EventListener
import com.itsvks.haumea.event.HoverExit
import com.itsvks.haumea.event.HoverRequest
import com.itsvks.haumea.event.LinkClick
import com.itsvks.haumea.event.SelectionChanged
import com.itsvks.haumea.event.TextChanged
import com.klyx.core.App
import com.klyx.core.applicationContext
import com.klyx.core.info
import com.klyx.core.io.FileRef
import com.klyx.core.io.name
import com.klyx.core.settings.SettingsStore
import com.klyx.core.warn
import com.klyx.lsp.CodeAction
import com.klyx.lsp.CodeLens
import com.klyx.lsp.Diagnostic
import com.klyx.lsp.Position
import com.klyx.lsp.Range
import com.klyx.lsp.ShowDocumentParams
import com.klyx.lsp.TextEdit
import com.klyx.lsp.WorkspaceEdit
import com.klyx.lsp.hasRunCommandPermission
import com.klyx.lsp.isTermuxInstalled
import com.klyx.lsp.types.OneOf
import com.klyx.v2.workspace.EditorTab
import com.klyx.v2.workspace.Workspace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import java.io.File
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Single
class LspHost(
    private val workspace: Workspace,
    private val settingsStore: SettingsStore,
) : AutoCloseable {

    private class TabAttachment(
        val tab: EditorTab,
        val uri: String,
        val languageId: String,
        val listener: EventListener,
        var changeJob: Job? = null,
        var diagJob: Job? = null,
        var highlightJob: Job? = null,
        var completionJob: Job? = null,
        var signatureJob: Job? = null,
        var inlineCompletionJob: Job? = null,
        @Volatile
        var lastSyncedRevision: Int = -1,
        @Volatile
        var openedOn: LspConnection? = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sessionMutex = Mutex()
    private val connections = ConcurrentHashMap<String, LspConnection>()
    private val attachments = ConcurrentHashMap<String, TabAttachment>()
    private val progressByServer = ConcurrentHashMap<String, Map<String, LspProgress>>()
    private val publishedDiagnostics = ConcurrentHashMap<String, List<Diagnostic>>()
    private val pulledDiagnostics = ConcurrentHashMap<String, List<Diagnostic>>()
    private var termuxPromptDismissedThisSession = false

    private val _statuses = MutableStateFlow<Map<String, LspStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, LspStatus>> = _statuses.asStateFlow()

    private val _progress = MutableStateFlow<Map<String, LspProgress>>(emptyMap())
    val progress: StateFlow<Map<String, LspProgress>> = _progress.asStateFlow()

    private val _diagnostics = MutableStateFlow<Map<String, List<Diagnostic>>>(emptyMap())
    val diagnostics: StateFlow<Map<String, List<Diagnostic>>> = _diagnostics.asStateFlow()

    private val _termuxPermissionNeeded = MutableStateFlow(false)
    val termuxPermissionNeeded: StateFlow<Boolean> = _termuxPermissionNeeded.asStateFlow()

    private val _locationListSheet = MutableStateFlow<LspLocationListState?>(null)
    val locationListSheet: StateFlow<LspLocationListState?> = _locationListSheet.asStateFlow()

    private val _symbolSheet = MutableStateFlow<LspSymbolSheetState?>(null)
    val symbolSheet: StateFlow<LspSymbolSheetState?> = _symbolSheet.asStateFlow()

    private val _renameSheet = MutableStateFlow<LspRenameSheetState?>(null)
    val renameSheet: StateFlow<LspRenameSheetState?> = _renameSheet.asStateFlow()

    init {
        scope.launch {
            settingsStore.lsp
                .map { it.customServers }
                .distinctUntilChanged()
                .collect { servers ->
                    LspRegistry.replaceCustomServers(servers)
                }
        }
        scope.launch {
            settingsStore.lsp
                .map { it.showInlayHints }
                .distinctUntilChanged()
                .collect { show ->
                    if (!show) {
                        withContext(Dispatchers.Main.immediate) {
                            attachments.values.forEach { it.tab.state.clearInlayHints() }
                        }
                    } else {
                        attachments.values.forEach { attachment ->
                            val conn = connections[attachment.languageId] ?: return@forEach
                            refreshInlayHints(conn, attachment)
                        }
                    }
                }
        }
    }

    fun dismissTermuxPrompt(dontAskAgain: Boolean) {
        termuxPromptDismissedThisSession = true
        _termuxPermissionNeeded.value = false
        if (dontAskAgain) {
            scope.launch {
                settingsStore.updateGeneral { it.copy(hideTermuxPermissionPrompt = true) }
            }
        }
    }

    fun requestTermuxPermissionPrompt() {
        if (isTermuxInstalled() && !hasRunCommandPermission()) {
            termuxPromptDismissedThisSession = false
            _termuxPermissionNeeded.value = true
        }
    }

    fun retryWaitingConnectionsIfPermitted() {
        if (!hasRunCommandPermission()) return
        _termuxPermissionNeeded.value = false

        val waitingByLanguage = attachments.values
            .filter { attachment ->
                val conn = connections[attachment.languageId]
                conn == null ||
                        conn.status.value !is LspStatus.Running &&
                        conn.status.value != LspStatus.Starting ||
                        attachment.openedOn !== conn
            }
            .groupBy { it.languageId }
        if (waitingByLanguage.isEmpty()) return

        scope.launch {
            waitingByLanguage.forEach { [languageId, targets] ->
                val spec = LspRegistry.specForLanguage(languageId) ?: return@forEach
                val conn = ensureConnection(spec, targets.firstOrNull()?.tab?.file) ?: return@forEach
                targets.forEach { attachment ->
                    openAttachmentOnConnection(conn, attachment)
                }
            }
        }
    }

    fun dismissLocationSheet() {
        _locationListSheet.value = null
    }

    fun dismissSymbolSheet() {
        _symbolSheet.value = null
    }

    fun dismissRenameSheet() {
        _renameSheet.value = null
    }

    fun statusForTab(tab: EditorTab?): LspStatus? {
        if (tab == null) return null
        val file = tab.file ?: return null
        val spec = LspRegistry.specForFileName(file.name) ?: return null
        return _statuses.value[spec.languageId] ?: LspStatus.Stopped
    }

    fun diagnosticsForTab(tab: EditorTab?): List<Diagnostic> {
        val file = tab?.file ?: return emptyList()
        val key = normalizeLspUri(fileToLspUri(file))
        return _diagnostics.value[key].orEmpty()
    }

    fun attachTab(tab: EditorTab) {
        val file = tab.file ?: return
        val spec = LspRegistry.specForFileName(file.name) ?: return
        if (attachments.containsKey(tab.id)) return

        val uri = fileToLspUri(file)
        info("[LSP:${spec.languageId}] attachTab name=${file.name} uri=$uri")
        var attachmentRef: TabAttachment? = null
        val listener = EventListener { event ->
            attachmentRef?.let { handleEditorEvent(it, event) }
        }
        val attachment = TabAttachment(
            tab = tab,
            uri = uri,
            languageId = spec.languageId,
            listener = listener,
        )
        attachmentRef = attachment
        attachments[tab.id] = attachment
        tab.state.addEventListener(listener)

        scope.launch {
            val conn = ensureConnection(spec, file) ?: return@launch
            openAttachmentOnConnection(conn, attachment)
        }
    }

    private suspend fun openAttachmentOnConnection(
        conn: LspConnection,
        attachment: TabAttachment,
    ) {
        if (attachment.openedOn === conn) return
        val [text, rev] = withContext(Dispatchers.Main.immediate) {
            attachment.tab.state.text to attachment.tab.state.revision
        }
        attachment.openedOn = conn
        attachment.lastSyncedRevision = rev
        conn.didOpen(attachment.uri, attachment.languageId, text)
        refreshTabDecorations(conn, attachment, pullDiagnostics = true)
    }

    fun detachTab(tabId: String) {
        val removed = attachments.remove(tabId) ?: return
        removed.changeJob?.cancel()
        removed.diagJob?.cancel()
        removed.highlightJob?.cancel()
        removed.completionJob?.cancel()
        removed.signatureJob?.cancel()
        removed.inlineCompletionJob?.cancel()
        removed.tab.state.removeEventListener(removed.listener)
        val conn = connections[removed.languageId] ?: return
        scope.launch {
            conn.didClose(removed.uri)
        }
    }

    fun notifyTabSaved(tab: EditorTab) {
        val attachment = attachments[tab.id] ?: return
        val conn = connections[attachment.languageId] ?: return
        scope.launch {
            val text = withContext(Dispatchers.Main.immediate) { tab.state.text }
            conn.didSave(attachment.uri, text)
            refreshTabDecorations(conn, attachment, pullDiagnostics = true)
        }
    }

    fun requestCompletion(tab: EditorTab) {
        val attachment = attachments[tab.id] ?: return
        val conn = connections[attachment.languageId] ?: return
        scope.launch {
            syncDocumentIfNeeded(conn, attachment)
            val [pos, text] = withContext(Dispatchers.Main.immediate) {
                tab.state.cursorPosition() to tab.state.text
            }
            val prefix = extractIdentifierPrefix(text, pos.line, pos.column)
            val raw = conn.completion(attachment.uri, pos.line, pos.column)
            val items = rankLspCompletions(raw, prefix).map { it.toHaumea() }
            withContext(Dispatchers.Main.immediate) {
                tab.state.showCompletions(items)
            }
        }
    }

    fun requestInlineCompletion(tab: EditorTab, automatic: Boolean = false) {
        val attachment = attachments[tab.id] ?: return
        val conn = connections[attachment.languageId] ?: return
        attachment.inlineCompletionJob?.cancel()
        attachment.inlineCompletionJob = scope.launch {
            if (automatic) delay(280.milliseconds)
            syncDocumentIfNeeded(conn, attachment)
            val pos = withContext(Dispatchers.Main.immediate) { tab.state.cursorPosition() }
            val items = conn.inlineCompletion(attachment.uri, pos.line, pos.column, automatic)
            val mapped = items.firstOrNull()?.toHaumea(pos.line, pos.column)
            withContext(Dispatchers.Main.immediate) {
                tab.state.showInlineCompletion(mapped)
            }
        }
    }

    fun requestSignatureHelp(tab: EditorTab, triggerCharacter: String? = null) {
        val attachment = attachments[tab.id] ?: return
        val conn = connections[attachment.languageId] ?: return
        attachment.signatureJob?.cancel()
        attachment.signatureJob = scope.launch {
            syncDocumentIfNeeded(conn, attachment)
            val pos = withContext(Dispatchers.Main.immediate) { tab.state.cursorPosition() }
            val help = conn.signatureHelp(attachment.uri, pos.line, pos.column, triggerCharacter)?.toHaumea()
            withContext(Dispatchers.Main.immediate) {
                tab.state.showSignatureHelp(help)
            }
        }
    }

    fun requestHover(tab: EditorTab) {
        val attachment = attachments[tab.id] ?: return
        val conn = connections[attachment.languageId] ?: return
        scope.launch {
            syncDocumentIfNeeded(conn, attachment)
            val pos = withContext(Dispatchers.Main.immediate) { tab.state.cursorPosition() }
            val info = conn.hover(attachment.uri, pos.line, pos.column)?.toHaumea()
            withContext(Dispatchers.Main.immediate) {
                tab.state.showHover(info)
            }
        }
    }

    fun requestCodeActions(tab: EditorTab) {
        val attachment = attachments[tab.id] ?: return
        val conn = connections[attachment.languageId] ?: return
        scope.launch {
            syncDocumentIfNeeded(conn, attachment)
            val range = withContext(Dispatchers.Main.immediate) { selectionLspRange(tab) }
            val overlappingDiagnostics = diagnosticsForTab(tab).filter { diag ->
                rangesOverlap(diag.range, range)
            }
            val actions = conn.codeActions(attachment.uri, range, overlappingDiagnostics)
                .map { it.toHaumea() }
            withContext(Dispatchers.Main.immediate) {
                if (actions.isNotEmpty()) {
                    tab.state.showCodeActions(actions, showPopup = true)
                } else {
                    tab.state.showCodeActions(emptyList(), showPopup = false)
                    showToast("No code actions available")
                }
            }
        }
    }

    @IgnorableReturnValue
    suspend fun formatTab(tab: EditorTab): Boolean {
        val attachment = attachments[tab.id] ?: return false
        val conn = connections[attachment.languageId] ?: return false
        syncDocumentIfNeeded(conn, attachment)
        val [tabSize, insertSpaces] = withContext(Dispatchers.Main.immediate) {
            tab.state.settings.indentSize to !tab.state.settings.useTabs
        }
        val edits = conn.formatting(attachment.uri, tabSize, insertSpaces)
            .map { it.toHaumea() }
        if (edits.isEmpty()) return false
        return withContext(Dispatchers.Main.immediate) {
            tab.state.applyTextEdits(edits) > 0
        }
    }

    @IgnorableReturnValue
    suspend fun formatSelection(tab: EditorTab): Boolean {
        val attachment = attachments[tab.id] ?: return false
        val conn = connections[attachment.languageId] ?: return false
        syncDocumentIfNeeded(conn, attachment)
        val [hasSelection, range, tabSize, insertSpaces] = withContext(Dispatchers.Main.immediate) {
            Triple(
                tab.state.selStart != tab.state.selEnd,
                selectionLspRange(tab),
                tab.state.settings.indentSize to !tab.state.settings.useTabs,
            ).let { [has, r, indent] ->
                SelectionFormatInfo(has, r, indent.first, indent.second)
            }
        }
        if (!hasSelection) return formatTab(tab)
        val edits = conn.rangeFormatting(attachment.uri, range, tabSize, insertSpaces)
            .map { it.toHaumea() }
        if (edits.isEmpty()) return false
        return withContext(Dispatchers.Main.immediate) {
            tab.state.applyTextEdits(edits) > 0
        }
    }

    fun goToDefinition(tab: EditorTab) {
        navigateLocations(tab, "Definitions") { conn, uri, line, col ->
            extractLocations(conn.definition(uri, line, col))
        }
    }

    fun goToTypeDefinition(tab: EditorTab) {
        navigateLocations(tab, "Type Definitions") { conn, uri, line, col ->
            extractLocations(conn.typeDefinition(uri, line, col))
        }
    }

    fun goToImplementation(tab: EditorTab) {
        navigateLocations(tab, "Implementations") { conn, uri, line, col ->
            extractLocations(conn.implementation(uri, line, col))
        }
    }

    fun findReferences(tab: EditorTab) {
        navigateLocations(tab, "References") { conn, uri, line, col ->
            conn.references(uri, line, col).map { loc ->
                LspLocation(
                    uri = loc.uri,
                    line = loc.range.start.line.toInt(),
                    column = loc.range.start.character.toInt(),
                )
            }
        }
    }

    private fun navigateLocations(
        tab: EditorTab,
        title: String,
        fetcher: suspend (LspConnection, String, Int, Int) -> List<LspLocation>,
    ) {
        val attachment = attachments[tab.id] ?: return
        val conn = connections[attachment.languageId] ?: return
        scope.launch {
            syncDocumentIfNeeded(conn, attachment)
            val pos = withContext(Dispatchers.Main.immediate) { tab.state.cursorPosition() }
            val locations = fetcher(conn, attachment.uri, pos.line, pos.column)
            when (locations.size) {
                0 -> showToast("No $title found")
                1 -> openLocation(locations.first())
                else -> _locationListSheet.value = LspLocationListState(title = title, locations = locations)
            }
        }
    }

    fun openDocumentSymbols(tab: EditorTab) {
        val attachment = attachments[tab.id] ?: return
        val conn = connections[attachment.languageId] ?: return
        scope.launch {
            syncDocumentIfNeeded(conn, attachment)
            val result = conn.documentSymbols(attachment.uri)
            val items = flattenDocumentSymbols(result)
            if (items.isEmpty()) {
                showToast("No symbols found")
            } else {
                _symbolSheet.value = LspSymbolSheetState(
                    fileTitle = tab.title,
                    symbols = items,
                )
            }
        }
    }

    fun beginRenameSymbol(tab: EditorTab) {
        val attachment = attachments[tab.id] ?: return
        val conn = connections[attachment.languageId] ?: return
        scope.launch {
            syncDocumentIfNeeded(conn, attachment)
            val [pos, text] = withContext(Dispatchers.Main.immediate) {
                tab.state.cursorPosition() to tab.state.text
            }
            val prepared = conn.prepareRename(attachment.uri, pos.line, pos.column)
            val currentName = prepared?.second?.takeIf { it.isNotBlank() }
                ?: extractIdentifierAtPosition(text, pos.line, pos.column)
            _renameSheet.value = LspRenameSheetState(
                uri = attachment.uri,
                line = pos.line,
                column = pos.column,
                currentName = currentName,
            )
        }
    }

    fun submitRename(newName: String) {
        (val uri, val line, val column, val currentName) = _renameSheet.value ?: return
        _renameSheet.value = null
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed == currentName) return

        val key = normalizeLspUri(uri)
        val attachment = attachments.values.firstOrNull { normalizeLspUri(it.uri) == key } ?: return
        val conn = connections[attachment.languageId] ?: return

        scope.launch {
            val edit = conn.rename(uri, line, column, trimmed)
            if (edit == null) {
                showToast("Rename returned no edits")
                return@launch
            }
            val applied = applyWorkspaceEdit(edit)
            if (!applied) {
                showToast("Could not apply rename edits")
            }
        }
    }

    fun openLocation(location: LspLocation) {
        _locationListSheet.value = null
        scope.launch {
            try {
                val targetKey = normalizeLspUri(location.uri)
                val existing = workspace.tabs.firstOrNull { tab ->
                    val file = tab.file ?: return@firstOrNull false
                    normalizeLspUri(fileToLspUri(file)) == targetKey
                }
                val tab = existing ?: workspace.openFile(
                    file = FileRef(location.uri),
                    select = true,
                    preview = false,
                )
                withContext(Dispatchers.Main.immediate) {
                    workspace.selectTab(tab.id)
                    tab.state.goToPosition(
                        line = location.line + 1,
                        column = location.column + 1,
                        oneBased = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                warn("Could not open location ${location.uri}", e)
                showToast("Could not open ${location.uri.substringAfterLast('/')}")
            }
        }
    }

    @IgnorableReturnValue
    suspend fun applyWorkspaceEdit(edit: WorkspaceEdit): Boolean {
        val editsByUri = LinkedHashMap<String, MutableList<TextEdit>>()
        edit.changes?.forEach { [uri, list] ->
            editsByUri.getOrPut(uri) { mutableListOf() }.addAll(list)
        }
        edit.documentChanges?.forEach { entry ->
            (val textDocument, val edits) = (entry as? OneOf.Left)?.value ?: return@forEach

            editsByUri.getOrPut(textDocument.uri) { mutableListOf() }
                .addAll(
                    edits.map { textEdit ->
                        when (textEdit) {
                            is OneOf.Left -> textEdit.value
                            is OneOf.Right -> TextEdit(
                                range = textEdit.value.range,
                                newText = textEdit.value.snippet.value,
                            )
                        }
                    },
                )
        }
        if (editsByUri.isEmpty()) return false

        var anyApplied = false
        for ([uri, edits] in editsByUri) {
            if (edits.isEmpty()) continue
            val key = normalizeLspUri(uri)
            val existingTab = workspace.tabs.firstOrNull { tab ->
                val f = tab.file ?: return@firstOrNull false
                normalizeLspUri(fileToLspUri(f)) == key
            }
            val tab = existingTab ?: runCatching {
                workspace.openFile(
                    file = FileRef(uri),
                    select = false,
                    preview = false,
                )
            }.onFailure {
                if (it is CancellationException) {
                    currentCoroutineContext().ensureActive()
                }
            }.getOrNull() ?: continue

            val haumeaEdits = edits.map { it.toHaumea() }
            val appliedCount = withContext(Dispatchers.Main.immediate) {
                tab.state.applyTextEdits(haumeaEdits)
            }
            if (appliedCount > 0) anyApplied = true
        }
        return anyApplied
    }

    fun restartServer(languageId: String) {
        val spec = LspRegistry.specForLanguage(languageId) ?: return
        scope.launch {
            stopServerInternal(languageId)
            val targets = attachments.values.filter { it.languageId == languageId }
            targets.forEach { it.openedOn = null }
            val conn = ensureConnection(
                spec = spec,
                sourceFile = targets.firstOrNull()?.tab?.file,
                forcePermissionPrompt = true,
            ) ?: return@launch
            targets.forEach { attachment ->
                openAttachmentOnConnection(conn, attachment)
            }
        }
    }

    fun stopServer(languageId: String) {
        scope.launch {
            stopServerInternal(languageId)
        }
    }

    private suspend fun stopServerInternal(languageId: String) {
        sessionMutex.withLock {
            val old = connections.remove(languageId) ?: return@withLock
            old.close()
            progressByServer.remove(languageId)
            rebuildProgress()
        }
    }

    private suspend fun ensureConnection(
        spec: LspServerSpec,
        sourceFile: FileRef?,
        forcePermissionPrompt: Boolean = false,
    ): LspConnection? = sessionMutex.withLock {
        val existing = connections[spec.languageId]
        if (existing != null) {
            return@withLock when (existing.status.value) {
                is LspStatus.Running, LspStatus.Starting -> existing
                else -> null
            }
        }

        val usesTermux = spec.transport == LspTransport.Termux ||
                (spec.transport == LspTransport.Auto && isTermuxInstalled())

        if (usesTermux && !hasRunCommandPermission()) {
            info("[LSP:${spec.languageId}] Waiting for Termux RUN_COMMAND permission")
            _statuses.update {
                it + (spec.languageId to LspStatus.Failed("Termux RUN_COMMAND permission required"))
            }
            val hide = settingsStore.read().general.hideTermuxPermissionPrompt
            if (forcePermissionPrompt || (!hide && !termuxPromptDismissedThisSession)) {
                _termuxPermissionNeeded.value = true
            }
            return@withLock null
        }
        _termuxPermissionNeeded.value = false

        val rootDir = resolveWorkspaceRoot(spec, sourceFile)
        val rootUri = rootDir?.first
        val rootName = rootDir?.second

        val connection = LspConnection(
            spec = spec,
            rootUri = rootUri,
            rootName = rootName,
            onDiagnosticsPublished = { uri, items ->
                applyDiagnostics(uri, items, fromPull = false)
            },
            onInlayHintsRefresh = {
                attachmentsFor(spec.languageId).forEach { att ->
                    connections[spec.languageId]?.let { refreshInlayHints(it, att) }
                }
            },
            onDiagnosticsRefresh = {
                attachmentsFor(spec.languageId).forEach { att ->
                    connections[spec.languageId]?.let { conn ->
                        att.diagJob?.cancel()
                        att.diagJob = scope.launch {
                            conn.pullDiagnostics(att.uri)?.let {
                                applyDiagnostics(att.uri, it, fromPull = true)
                            }
                        }
                    }
                }
            },
            onCodeLensesRefresh = {
                attachmentsFor(spec.languageId).forEach { att ->
                    connections[spec.languageId]?.let { refreshCodeLenses(it, att) }
                }
            },
            onFoldingRangesRefresh = {
                attachmentsFor(spec.languageId).forEach { att ->
                    connections[spec.languageId]?.let { refreshFoldingRanges(it, att) }
                }
            },
            onSemanticTokensRefresh = {
                attachmentsFor(spec.languageId).forEach { att ->
                    connections[spec.languageId]?.let { refreshSemanticTokens(it, att) }
                }
            },
            onApplyWorkspaceEdit = { edit ->
                applyWorkspaceEdit(edit)
            },
            onShowDocument = { params ->
                handleShowDocument(params)
            },
            onProgressChanged = { map ->
                progressByServer[spec.languageId] = map
                rebuildProgress()
            },
            onStatusChanged = { st ->
                _statuses.update { it + (spec.languageId to st) }
            },
        )
        connections[spec.languageId] = connection
        val ok = connection.start()
        if (!ok) {
            return@withLock null
        }
        connection
    }

    private fun attachmentsFor(languageId: String): List<TabAttachment> =
        attachments.values.filter { it.languageId == languageId }

    private fun resolveWorkspaceRoot(
        spec: LspServerSpec,
        sourceFile: FileRef?,
    ): Pair<String, String>? {
        workspace.projectRoot?.let { root ->
            val rootUri = fileToLspUri(root)
            if (rootUri.startsWith("file:")) {
                return rootUri to (workspace.projectName ?: root.name)
            }
        }
        val sourceUri = sourceFile?.let(::fileToLspUri)?.takeIf { it.startsWith("file:") } ?: return null
        val local = runCatching { File(URI(sourceUri)) }.getOrNull() ?: return null
        val markers = when (spec.languageId) {
            "rust" -> listOf("Cargo.toml")
            "kotlin" -> listOf("settings.gradle.kts", "settings.gradle", "build.gradle.kts", "build.gradle")
            "go" -> listOf("go.mod")
            "typescript", "javascript" -> listOf("tsconfig.json", "package.json")
            "python" -> listOf("pyproject.toml", "setup.py")
            else -> emptyList()
        } + ".git"

        var dir: File? = local.parentFile
        var depth = 0
        while (dir != null && depth < 12) {
            if (markers.any { dir.resolve(it).exists() }) {
                return fileToRfcUri(dir) to dir.name
            }
            dir = dir.parentFile
            depth++
        }
        val parent = local.parentFile ?: return null
        return fileToRfcUri(parent) to parent.name
    }

    private suspend fun syncDocumentIfNeeded(
        conn: LspConnection,
        attachment: TabAttachment,
    ) {
        val [text, rev] = withContext(Dispatchers.Main.immediate) {
            attachment.tab.state.text to attachment.tab.state.revision
        }
        if (rev == attachment.lastSyncedRevision) return
        attachment.lastSyncedRevision = rev
        conn.didChange(attachment.uri, text)
    }

    private fun handleEditorEvent(attachment: TabAttachment, event: Event) {
        when (event) {
            is TextChanged -> {
                attachment.changeJob?.cancel()
                attachment.diagJob?.cancel()
                attachment.changeJob = scope.launch {
                    delay(180.milliseconds)
                    val conn = connections[attachment.languageId] ?: return@launch
                    syncDocumentIfNeeded(conn, attachment)
                    refreshTabDecorations(conn, attachment, pullDiagnostics = true)
                }

                attachment.completionJob?.cancel()
                val inserted = event.inserted
                if (inserted.isEmpty()) {
                    return
                }
                val lastChar = inserted.last()
                val conn = connections[attachment.languageId] ?: return
                val lastCharStr = lastChar.toString()

                if (lastCharStr in conn.signatureHelpTriggerCharacters) {
                    requestSignatureHelp(attachment.tab, triggerCharacter = lastCharStr)
                } else if (lastChar == ')') {
                    attachment.tab.state.showSignatureHelp(null)
                }

                val isTriggerChar = lastCharStr in conn.completionTriggerCharacters
                val isIdentChar = lastChar.isLetterOrDigit() || lastChar == '_'

                if (isTriggerChar || isIdentChar) {
                    val triggerArg = if (isTriggerChar) lastCharStr else null
                    attachment.completionJob = scope.launch {
                        delay(if (isTriggerChar) 60.milliseconds else 140.milliseconds)
                        syncDocumentIfNeeded(conn, attachment)
                        val [pos, requestText] = withContext(Dispatchers.Main.immediate) {
                            attachment.tab.state.cursorPosition() to attachment.tab.state.text
                        }
                        val requestPrefix = extractIdentifierPrefix(requestText, pos.line, pos.column)
                        val raw = conn.completion(attachment.uri, pos.line, pos.column, triggerArg)
                        withContext(Dispatchers.Main.immediate) {
                            (val line, val column) = attachment.tab.state.cursorPosition()
                            if (line != pos.line || column < pos.column) {
                                return@withContext
                            }
                            val currentPrefix = extractIdentifierPrefix(
                                attachment.tab.state.text,
                                line,
                                column,
                            )
                            val items = rankLspCompletions(raw, currentPrefix.ifEmpty { requestPrefix })
                                .map { it.toHaumea() }
                            if (items.isNotEmpty()) {
                                attachment.tab.state.showCompletions(items)
                            } else {
                                attachment.tab.state.dismissCompletions()
                            }
                        }
                    }
                    requestInlineCompletion(attachment.tab, automatic = true)
                } else if (lastChar.isWhitespace() || lastChar in ";{}(),") {
                    attachment.tab.state.dismissCompletions()
                }
            }

            is SelectionChanged -> {
                attachment.highlightJob?.cancel()
                attachment.highlightJob = scope.launch {
                    delay(180.milliseconds)
                    val conn = connections[attachment.languageId] ?: return@launch
                    val highlights = conn.highlights(attachment.uri, event.line, event.column)
                        .map { it.toHaumea() }
                    val linked = conn.linkedEditingRanges(attachment.uri, event.line, event.column)
                        ?.toHaumea()
                    withContext(Dispatchers.Main.immediate) {
                        attachment.tab.state.setDocumentHighlights(highlights)
                        attachment.tab.state.setLinkedEditingRanges(linked)
                    }
                }
            }

            is HoverRequest -> {
                val conn = connections[attachment.languageId] ?: return
                scope.launch {
                    syncDocumentIfNeeded(conn, attachment)
                    val info = conn.hover(attachment.uri, event.position.line, event.position.column)?.toHaumea()
                    withContext(Dispatchers.Main.immediate) {
                        attachment.tab.state.showHover(info)
                    }
                }
            }

            HoverExit -> {
                attachment.tab.state.showHover(null)
            }

            is CodeActionSelect -> {
                val rawAction = event.action.data as? CodeAction ?: return
                val conn = connections[attachment.languageId] ?: return
                scope.launch {
                    (val edit, val command) = conn.resolveCodeAction(rawAction)
                    edit?.let { applyWorkspaceEdit(it) }
                    command?.let { (val command, val arguments) ->
                        conn.executeCommand(command, arguments)
                    }
                }
            }

            is CodeLensClick -> {
                val rawLens = event.codeLens.data as? CodeLens ?: return
                val conn = connections[attachment.languageId] ?: return
                scope.launch {
                    val resolved = conn.resolveCodeLens(rawLens)
                    (val command, val arguments) = resolved.command ?: return@launch
                    conn.executeCommand(command, arguments)
                }
            }

            is DocumentColorClick -> {
                val c = event.documentColor.color
                val hex = "#%02X%02X%02X%02X".format(
                    (c.alpha * 255f).roundToInt().coerceIn(0, 255),
                    (c.red * 255f).roundToInt().coerceIn(0, 255),
                    (c.green * 255f).roundToInt().coerceIn(0, 255),
                    (c.blue * 255f).roundToInt().coerceIn(0, 255),
                )
                showToast("Color $hex")
            }

            is LinkClick -> {
                val rawTarget = event.link.target
                if (rawTarget.startsWith("http://", ignoreCase = true) ||
                    rawTarget.startsWith("https://", ignoreCase = true)
                ) {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawTarget))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    App.global.applicationContext.startActivity(intent)
                } else if (rawTarget.startsWith("file:", ignoreCase = true)) {
                    openLocation(LspLocation(uri = rawTarget, line = 0, column = 0))
                }
            }

            else -> Unit
        }
    }

    private fun handleShowDocument(params: ShowDocumentParams): Boolean {
        val uri = params.uri
        if (params.external == true) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                App.global.applicationContext.startActivity(intent)
                true
            }.getOrDefault(false)
        }
        val line = params.selection?.start?.line?.toInt() ?: 0
        val col = params.selection?.start?.character?.toInt() ?: 0
        openLocation(LspLocation(uri = uri, line = line, column = col))
        return true
    }

    private fun refreshTabDecorations(
        conn: LspConnection,
        attachment: TabAttachment,
        pullDiagnostics: Boolean,
    ) {
        if (pullDiagnostics) {
            attachment.diagJob?.cancel()
            attachment.diagJob = scope.launch {
                try {
                    conn.pullDiagnostics(attachment.uri)?.let {
                        applyDiagnostics(attachment.uri, it, fromPull = true)
                    }
                } catch (e: CancellationException) {
                    throw e
                }
            }
        }
        refreshInlayHints(conn, attachment)
        refreshCodeLenses(conn, attachment)
        refreshFoldingRanges(conn, attachment)
        refreshSemanticTokens(conn, attachment)
        scope.launch {
            try {
                val links = conn.links(attachment.uri).mapNotNull { link ->
                    val resolved = if (link.target == null) conn.resolveDocumentLink(link) else link
                    resolved.toHaumea()
                }
                val colors = conn.documentColors(attachment.uri).map { it.toHaumea() }
                withContext(Dispatchers.Main.immediate) {
                    attachment.tab.state.setDocumentLinks(links)
                    attachment.tab.state.setDocumentColors(colors)
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun refreshInlayHints(conn: LspConnection, attachment: TabAttachment) {
        scope.launch {
            if (!settingsStore.read().lsp.showInlayHints) return@launch
            val lineCount = withContext(Dispatchers.Main.immediate) { attachment.tab.state.lineCount }
            val hints = conn.inlayHints(attachment.uri, lineCount).map { it.toHaumea() }
            withContext(Dispatchers.Main.immediate) {
                attachment.tab.state.setInlayHints(hints)
            }
        }
    }

    private fun refreshCodeLenses(conn: LspConnection, attachment: TabAttachment) {
        scope.launch {
            val raw = conn.codeLenses(attachment.uri)
            val resolved = raw.map { lens ->
                if (lens.command == null) conn.resolveCodeLens(lens) else lens
            }.mapNotNull { it.toHaumea() }
            withContext(Dispatchers.Main.immediate) {
                attachment.tab.state.setCodeLenses(resolved)
            }
        }
    }

    private fun refreshFoldingRanges(conn: LspConnection, attachment: TabAttachment) {
        scope.launch {
            val folds = conn.foldingRanges(attachment.uri).map { it.toHaumea() }
            if (folds.isNotEmpty()) {
                withContext(Dispatchers.Main.immediate) {
                    attachment.tab.state.setFoldRanges(folds)
                }
            }
        }
    }

    private fun refreshSemanticTokens(conn: LspConnection, attachment: TabAttachment) {
        scope.launch {
            val [data, legend] = conn.semanticTokens(attachment.uri) ?: return@launch
            val mapped = decodeSemanticTokens(data, legend)
            withContext(Dispatchers.Main.immediate) {
                attachment.tab.state.setSemanticTokens(mapped)
            }
        }
    }

    private fun applyDiagnostics(
        uri: String,
        items: List<Diagnostic>,
        fromPull: Boolean,
    ) {
        val key = normalizeLspUri(uri)
        if (fromPull) {
            pulledDiagnostics[key] = items
        } else {
            publishedDiagnostics[key] = items
        }
        val merged = (publishedDiagnostics[key].orEmpty() + pulledDiagnostics[key].orEmpty())
            .distinctBy { Triple(it.range, it.severity, it.messageText()) }
        _diagnostics.update { it + (key to merged) }

        val mapped = merged.map { it.toHaumea() }
        val matching = attachments.values.filter { normalizeLspUri(it.uri) == key }
        if (matching.isEmpty()) return

        scope.launch(Dispatchers.Main.immediate) {
            matching.forEach { it.tab.state.setDiagnostics(mapped) }
        }
    }

    private fun showToast(message: String) {
        scope.launch(Dispatchers.Main.immediate) {
            Toast.makeText(App.global.applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun rebuildProgress() {
        val merged = LinkedHashMap<String, LspProgress>()
        progressByServer.values.forEach { merged.putAll(it) }
        _progress.value = merged
    }

    override fun close() {
        attachments.values.forEach { att ->
            att.changeJob?.cancel()
            att.diagJob?.cancel()
            att.highlightJob?.cancel()
            att.completionJob?.cancel()
            att.signatureJob?.cancel()
            att.inlineCompletionJob?.cancel()
            att.tab.state.removeEventListener(att.listener)
        }
        attachments.clear()
        connections.values.forEach { it.close() }
        connections.clear()
        publishedDiagnostics.clear()
        pulledDiagnostics.clear()
        progressByServer.clear()
        scope.cancel()
    }
}

private data class SelectionFormatInfo(
    val hasSelection: Boolean,
    val range: Range,
    val tabSize: Int,
    val insertSpaces: Boolean,
)

private fun selectionLspRange(tab: EditorTab): Range {
    val state = tab.state
    val text = state.text
    val startPos = offsetToPosition(text, state.selStart)
    val endPos = offsetToPosition(text, state.selEnd)
    return Range(startPos, endPos)
}

private fun offsetToPosition(text: String, offset: Int): Position {
    val clamped = offset.coerceIn(0, text.length)
    var line = 0
    var lineStart = 0
    for (i in 0 until clamped) {
        if (text[i] == '\n') {
            line++
            lineStart = i + 1
        }
    }
    return Position(line, clamped - lineStart)
}

private fun rangesOverlap(a: Range, b: Range): Boolean {
    if (a.end.line < b.start.line || (a.end.line == b.start.line && a.end.character < b.start.character)) {
        return false
    }
    if (b.end.line < a.start.line || (b.end.line == a.start.line && b.end.character < a.start.character)) {
        return false
    }
    return true
}

private fun extractIdentifierAtPosition(text: String, line: Int, column: Int): String {
    if (text.isEmpty() || line < 0) return ""
    var lineStart = 0
    var curLine = 0
    while (curLine < line && lineStart < text.length) {
        val nl = text.indexOf('\n', lineStart)
        if (nl < 0) return ""
        lineStart = nl + 1
        curLine++
    }
    val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
    val pos = (lineStart + column).coerceIn(lineStart, lineEnd)
    var start = pos
    while (start > lineStart && (text[start - 1].isLetterOrDigit() || text[start - 1] == '_')) {
        start--
    }
    var end = pos
    while (end < lineEnd && (text[end].isLetterOrDigit() || text[end] == '_')) {
        end++
    }
    return text.substring(start, end)
}
