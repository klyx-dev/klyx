package com.klyx.v2.lsp

import com.klyx.core.info
import com.klyx.core.warn
import com.klyx.lsp.ApplyWorkspaceEditParams
import com.klyx.lsp.ApplyWorkspaceEditResult
import com.klyx.lsp.ClientInfo
import com.klyx.lsp.CodeAction
import com.klyx.lsp.CodeActionContext
import com.klyx.lsp.CodeActionParams
import com.klyx.lsp.CodeLens
import com.klyx.lsp.CodeLensParams
import com.klyx.lsp.ColorInformation
import com.klyx.lsp.CompletionContext
import com.klyx.lsp.CompletionItem
import com.klyx.lsp.CompletionParams
import com.klyx.lsp.CompletionTriggerKind
import com.klyx.lsp.ConfigurationParams
import com.klyx.lsp.DefinitionParams
import com.klyx.lsp.Diagnostic
import com.klyx.lsp.DidChangeTextDocumentParams
import com.klyx.lsp.DidCloseTextDocumentParams
import com.klyx.lsp.DidOpenTextDocumentParams
import com.klyx.lsp.DidSaveTextDocumentParams
import com.klyx.lsp.DocumentColorParams
import com.klyx.lsp.DocumentDiagnosticParams
import com.klyx.lsp.DocumentFormattingParams
import com.klyx.lsp.DocumentHighlight
import com.klyx.lsp.DocumentHighlightParams
import com.klyx.lsp.DocumentLink
import com.klyx.lsp.DocumentLinkParams
import com.klyx.lsp.DocumentRangeFormattingParams
import com.klyx.lsp.DocumentSymbol
import com.klyx.lsp.DocumentSymbolParams
import com.klyx.lsp.ExecuteCommandParams
import com.klyx.lsp.FoldingRange
import com.klyx.lsp.FoldingRangeParams
import com.klyx.lsp.FormattingOptions
import com.klyx.lsp.Hover
import com.klyx.lsp.HoverParams
import com.klyx.lsp.ImplementationParams
import com.klyx.lsp.InitializeParams
import com.klyx.lsp.InitializedParams
import com.klyx.lsp.InlayHint
import com.klyx.lsp.InlayHintParams
import com.klyx.lsp.InlineCompletionContext
import com.klyx.lsp.InlineCompletionItem
import com.klyx.lsp.InlineCompletionParams
import com.klyx.lsp.InlineCompletionTriggerKind
import com.klyx.lsp.LinkedEditingRangeParams
import com.klyx.lsp.LinkedEditingRanges
import com.klyx.lsp.Location
import com.klyx.lsp.LocationLink
import com.klyx.lsp.LogMessageParams
import com.klyx.lsp.MessageActionItem
import com.klyx.lsp.Position
import com.klyx.lsp.PrepareRenameParams
import com.klyx.lsp.ProgressParams
import com.klyx.lsp.PublishDiagnosticsParams
import com.klyx.lsp.Range
import com.klyx.lsp.ReferenceContext
import com.klyx.lsp.ReferenceParams
import com.klyx.lsp.RenameParams
import com.klyx.lsp.SemanticTokensLegend
import com.klyx.lsp.SemanticTokensParams
import com.klyx.lsp.ShowDocumentParams
import com.klyx.lsp.ShowDocumentResult
import com.klyx.lsp.ShowMessageParams
import com.klyx.lsp.ShowMessageRequestParams
import com.klyx.lsp.SignatureHelp
import com.klyx.lsp.SignatureHelpContext
import com.klyx.lsp.SignatureHelpParams
import com.klyx.lsp.SignatureHelpTriggerKind
import com.klyx.lsp.SymbolInformation
import com.klyx.lsp.TermuxBridge
import com.klyx.lsp.TextDocumentContentChangeEvent
import com.klyx.lsp.TextDocumentIdentifier
import com.klyx.lsp.TextDocumentItem
import com.klyx.lsp.TextDocumentSyncKind
import com.klyx.lsp.TextEdit
import com.klyx.lsp.TypeDefinitionParams
import com.klyx.lsp.VersionedTextDocumentIdentifier
import com.klyx.lsp.WorkDoneProgressBegin
import com.klyx.lsp.WorkDoneProgressCreateParams
import com.klyx.lsp.WorkDoneProgressEnd
import com.klyx.lsp.WorkDoneProgressReport
import com.klyx.lsp.WorkspaceEdit
import com.klyx.lsp.WorkspaceFolder
import com.klyx.lsp.capabilities.defaultClientCapabilities
import com.klyx.lsp.hasRunCommandPermission
import com.klyx.lsp.isTermuxInstalled
import com.klyx.lsp.server.LanguageClient
import com.klyx.lsp.transport.LspServerConnection
import com.klyx.lsp.transport.connectLspSocket
import com.klyx.lsp.transport.listenLspSocket
import com.klyx.lsp.types.LSPAny
import com.klyx.lsp.types.LSPArray
import com.klyx.lsp.types.LSPObject
import com.klyx.lsp.types.OneOf
import com.klyx.lsp.types.OneOfThree
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal class LspConnection(
    val spec: LspServerSpec,
    private val rootUri: String?,
    private val rootName: String?,
    private val onDiagnosticsPublished: (uri: String, items: List<Diagnostic>) -> Unit,
    private val onInlayHintsRefresh: () -> Unit,
    private val onDiagnosticsRefresh: () -> Unit,
    private val onCodeLensesRefresh: () -> Unit,
    private val onFoldingRangesRefresh: () -> Unit,
    private val onSemanticTokensRefresh: () -> Unit,
    private val onApplyWorkspaceEdit: suspend (WorkspaceEdit) -> Boolean,
    private val onShowDocument: suspend (ShowDocumentParams) -> Boolean,
    private val onProgressChanged: (Map<String, LspProgress>) -> Unit,
    private val onStatusChanged: (LspStatus) -> Unit,
) : AutoCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: LspServerConnection? = null
    private val documentVersions = ConcurrentHashMap<String, AtomicInteger>()
    private val progressMap = ConcurrentHashMap<String, LspProgress>()

    private var syncKind: TextDocumentSyncKind = TextDocumentSyncKind.Full
    private var supportsPullDiagnostics: Boolean = false
    private var supportsInlayHints: Boolean = false
    private var supportsCompletion: Boolean = false
    private var supportsHover: Boolean = false
    private var supportsHighlight: Boolean = false
    private var supportsLinks: Boolean = false
    private var supportsLinkResolve: Boolean = false
    private var supportsFolding: Boolean = false
    private var supportsFormatting: Boolean = false
    private var supportsRangeFormatting: Boolean = false
    private var supportsCodeAction: Boolean = false
    private var supportsCodeActionResolve: Boolean = false
    private var supportsCodeLens: Boolean = false
    private var supportsCodeLensResolve: Boolean = false
    private var supportsSignatureHelp: Boolean = false
    private var supportsDocumentColor: Boolean = false
    private var supportsSemanticTokens: Boolean = false
    private var semanticTokensLegend: SemanticTokensLegend? = null
    private var supportsLinkedEditing: Boolean = false
    private var supportsInlineCompletion: Boolean = false
    private var supportsDefinition: Boolean = false
    private var supportsTypeDefinition: Boolean = false
    private var supportsImplementation: Boolean = false
    private var supportsReferences: Boolean = false
    private var supportsDocumentSymbol: Boolean = false
    private var supportsRename: Boolean = false
    private var supportsPrepareRename: Boolean = false

    @Volatile
    var completionTriggerCharacters: Set<String> = setOf(".", ":")
        private set

    @Volatile
    var signatureHelpTriggerCharacters: Set<String> = setOf("(", ",")
        private set

    private val _status = MutableStateFlow<LspStatus>(LspStatus.Stopped)
    val status: StateFlow<LspStatus> = _status.asStateFlow()

    private val client = object : LanguageClient {
        override suspend fun publishDiagnostics(params: PublishDiagnosticsParams) {
            info("[LSP:${spec.languageId}] publishDiagnostics ${params.uri} (${params.diagnostics.size})")
            onDiagnosticsPublished(params.uri, params.diagnostics)
        }

        override suspend fun refreshInlayHints() {
            onInlayHintsRefresh()
        }

        override suspend fun refreshDiagnostics() {
            onDiagnosticsRefresh()
        }

        override suspend fun refreshCodeLenses() {
            onCodeLensesRefresh()
        }

        override suspend fun refreshFoldingRanges() {
            onFoldingRangesRefresh()
        }

        override suspend fun refreshSemanticTokens() {
            onSemanticTokensRefresh()
        }

        override suspend fun applyEdit(params: ApplyWorkspaceEditParams): ApplyWorkspaceEditResult {
            val applied = onApplyWorkspaceEdit(params.edit)
            return ApplyWorkspaceEditResult(applied = applied)
        }

        override suspend fun showDocument(params: ShowDocumentParams): ShowDocumentResult {
            val success = onShowDocument(params)
            return ShowDocumentResult(success = success)
        }

        override suspend fun configuration(params: ConfigurationParams): List<LSPAny> {
            return params.items.map { item ->
                val section = item.section.orEmpty()
                when {
                    spec.languageId == "rust" && (section.isEmpty() || section.startsWith("rust-analyzer")) -> {
                        rustAnalyzerConfig()
                    }

                    else -> JsonNull
                }
            }
        }

        override suspend fun createProgress(params: WorkDoneProgressCreateParams) = Unit

        override suspend fun notifyProgress(params: ProgressParams) {
            val tokenKey = when (val t = params.token) {
                is OneOf.Left -> t.value.toString()
                is OneOf.Right -> t.value
            }
            val payload = (params.value as? OneOf.Left)?.value ?: return
            when (payload) {
                is WorkDoneProgressBegin -> {
                    progressMap[tokenKey] = LspProgress(
                        token = tokenKey,
                        title = payload.title,
                        message = payload.message,
                        percentage = payload.percentage?.toInt(),
                    )
                }

                is WorkDoneProgressReport -> {
                    val prev = progressMap[tokenKey]
                    progressMap[tokenKey] = LspProgress(
                        token = tokenKey,
                        title = prev?.title ?: spec.languageId,
                        message = payload.message ?: prev?.message,
                        percentage = payload.percentage?.toInt() ?: prev?.percentage,
                    )
                }

                is WorkDoneProgressEnd -> {
                    progressMap.remove(tokenKey)
                }
            }
            onProgressChanged(progressMap.toMap())
        }

        override suspend fun showMessage(params: ShowMessageParams) {
            info("[LSP:${spec.languageId}] ${params.message}")
        }

        override suspend fun showMessageRequest(params: ShowMessageRequestParams): MessageActionItem? {
            info("[LSP:${spec.languageId}] ${params.message}")
            return null
        }

        override suspend fun logMessage(params: LogMessageParams) {
            info("[LSP:${spec.languageId}] ${params.message}")
        }

        override suspend fun workspaceFolders(): List<WorkspaceFolder>? {
            val uri = rootUri ?: return null
            return listOf(WorkspaceFolder(uri = uri, name = rootName ?: "workspace"))
        }

        override suspend fun telemetryEvent(params: OneOf<LSPObject, LSPArray>) = Unit
    }

    private fun setStatus(next: LspStatus) {
        _status.value = next
        onStatusChanged(next)
    }

    suspend fun start(): Boolean {
        setStatus(LspStatus.Starting)

        val connection: LspServerConnection = try {
            val transport = when (spec.transport) {
                LspTransport.Auto -> {
                    if (isTermuxInstalled() && hasRunCommandPermission()) {
                        LspTransport.Termux
                    } else {
                        LspTransport.TcpSocket
                    }
                }

                LspTransport.TcpSocket -> LspTransport.TcpSocket
                LspTransport.Termux -> LspTransport.Termux
            }

            info("[LSP:${spec.languageId}] Starting via $transport (root=$rootUri, cmd=${spec.command})")

            when (transport) {
                LspTransport.Termux -> {
                    val workDir = rootUri?.let { runCatching { File(URI(it)).path }.getOrNull() }
                    var bridgeConnection: LspServerConnection? = null
                    try {
                        bridgeConnection = listenLspSocket(
                            host = spec.host,
                            port = 0,
                            client = client,
                            timeoutMs = 10_000,
                            onListening = { port ->
                                info("[LSP:${spec.languageId}] Listening on ${spec.host}:$port, launching Termux bridge (workDir=$workDir)")
                                val dispatched = TermuxBridge.launchLspBridge(
                                    command = spec.command,
                                    args = spec.args,
                                    connectPort = port,
                                    workDir = workDir,
                                )
                                if (!dispatched) {
                                    warn("Failed to dispatch Termux RUN_COMMAND for ${spec.languageId}")
                                }
                            },
                            scope = scope,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        warn("Termux bridge listen failed for ${spec.languageId}: ${e.message}")
                    }

                    bridgeConnection ?: run {
                        info("[LSP:${spec.languageId}] Falling back to TCP ${spec.host}:${spec.effectivePort()}")
                        connectLspSocket(
                            host = spec.host,
                            port = spec.effectivePort(),
                            client = client,
                            timeoutMs = 4_000,
                            retryIntervalMs = 400,
                        )
                    }
                }

                LspTransport.TcpSocket, LspTransport.Auto -> {
                    connectLspSocket(
                        host = spec.host,
                        port = spec.effectivePort(),
                        client = client,
                        timeoutMs = 8_000,
                        retryIntervalMs = 400,
                    )
                }
            }
        } catch (e: CancellationException) {
            setStatus(LspStatus.Stopped)
            throw e
        } catch (e: Exception) {
            setStatus(LspStatus.Failed(e.message ?: "Connection failed"))
            warn("LSP ${spec.languageId} failed to connect", e)
            return false
        }

        server = connection
        return try {
            val folders = rootUri?.let {
                listOf(WorkspaceFolder(uri = it, name = rootName ?: "workspace"))
            }
            val initOptions = if (spec.languageId == "rust") {
                val rustConfig = rustAnalyzerConfig()
                buildJsonObject {
                    put("rust-analyzer", rustConfig)
                    rustConfig.forEach { (val key, val value) -> put(key, value) }
                }
            } else {
                null
            }

            @Suppress("DEPRECATION")
            val initParams = InitializeParams(
                clientInfo = ClientInfo(name = "Klyx", version = "2.0"),
                rootUri = rootUri,
                workspaceFolders = folders,
                initializationOptions = initOptions,
                capabilities = defaultClientCapabilities(),
            )
            (val caps = capabilities, val serverInfo) = withTimeoutOrNull(25.seconds) {
                connection.initialize(initParams)
            } ?: error("Initialize timed out")

            syncKind = when (val sync = caps.textDocumentSync) {
                is OneOf.Left -> sync.value.change ?: TextDocumentSyncKind.Full
                is OneOf.Right -> sync.value
                null -> TextDocumentSyncKind.Full
            }
            supportsPullDiagnostics = caps.diagnosticProvider != null
            supportsInlayHints = caps.inlayHintProvider != null
            supportsCompletion = caps.completionProvider != null
            supportsHover = caps.hoverProvider != null
            supportsHighlight = caps.documentHighlightProvider != null
            supportsLinks = caps.documentLinkProvider != null
            supportsLinkResolve = caps.documentLinkProvider?.resolveProvider == true
            supportsFolding = caps.foldingRangeProvider != null
            supportsFormatting = caps.documentFormattingProvider != null
            supportsRangeFormatting = caps.documentRangeFormattingProvider != null
            supportsCodeAction = caps.codeActionProvider != null
            supportsCodeActionResolve = (caps.codeActionProvider as? OneOf.Right)?.value?.resolveProvider == true
            supportsCodeLens = caps.codeLensProvider != null
            supportsCodeLensResolve = caps.codeLensProvider?.resolveProvider == true
            supportsSignatureHelp = caps.signatureHelpProvider != null
            supportsDocumentColor = caps.colorProvider != null
            semanticTokensLegend = when (val st = caps.semanticTokensProvider) {
                is OneOf.Left -> st.value.legend
                is OneOf.Right -> st.value.legend
                null -> null
            }
            supportsSemanticTokens = semanticTokensLegend != null
            supportsLinkedEditing = caps.linkedEditingRangeProvider != null
            supportsInlineCompletion = caps.inlineCompletionProvider != null
            supportsDefinition = caps.definitionProvider != null
            supportsTypeDefinition = caps.typeDefinitionProvider != null
            supportsImplementation = caps.implementationProvider != null
            supportsReferences = caps.referencesProvider != null
            supportsDocumentSymbol = caps.documentSymbolProvider != null
            supportsRename = caps.renameProvider != null
            supportsPrepareRename = (caps.renameProvider as? OneOf.Right)?.value?.prepareProvider == true

            val triggers = caps.completionProvider?.triggerCharacters.orEmpty()
            if (triggers.isNotEmpty()) {
                completionTriggerCharacters = triggers.toSet()
            }
            val sigTriggers = caps.signatureHelpProvider?.triggerCharacters.orEmpty()
            if (sigTriggers.isNotEmpty()) {
                signatureHelpTriggerCharacters = sigTriggers.toSet()
            }

            connection.initialized(InitializedParams)
            val serverLabel = serverInfo?.name ?: spec.command

            info(
                "[LSP:${spec.languageId}] Initialized $serverLabel " +
                        "(sync=$syncKind, pullDiag=$supportsPullDiagnostics, comp=$supportsCompletion, " +
                        "triggers=$completionTriggerCharacters, inlay=$supportsInlayHints, hover=$supportsHover)"
            )
            setStatus(LspStatus.Running(serverLabel))
            true
        } catch (e: CancellationException) {
            setStatus(LspStatus.Stopped)
            withContext(NonCancellable) { connection.close() }
            server = null
            throw e
        } catch (e: Exception) {
            setStatus(LspStatus.Failed(e.message ?: "Initialize failed"))
            warn("LSP ${spec.languageId} initialize failed", e)
            withContext(NonCancellable) { connection.close() }
            server = null
            false
        }
    }

    suspend fun didOpen(uri: String, languageId: String, text: String) {
        val srv = server ?: return
        val ver = documentVersions.getOrPut(uri) { AtomicInteger(1) }.get()
        runCatching {
            srv.textDocument.didOpen(
                DidOpenTextDocumentParams(
                    textDocument = TextDocumentItem(
                        uri = uri,
                        languageId = languageId,
                        version = ver,
                        text = text,
                    ),
                ),
            )
            info("[LSP:${spec.languageId}] didOpen $uri (${text.length} chars)")
        }.onFailure {
            if (it is CancellationException) throw it
            warn("didOpen failed for $uri", it)
        }
    }

    suspend fun didChange(uri: String, text: String) {
        val srv = server ?: return
        val ver = documentVersions.getOrPut(uri) { AtomicInteger(1) }.incrementAndGet()
        runCatching {
            srv.textDocument.didChange(
                DidChangeTextDocumentParams(
                    textDocument = VersionedTextDocumentIdentifier(uri = uri, version = ver),
                    contentChanges = listOf(TextDocumentContentChangeEvent(text = text)),
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
            warn("didChange failed for $uri", it)
        }
    }

    suspend fun didSave(uri: String, text: String) {
        val srv = server ?: return
        runCatching {
            srv.textDocument.didSave(
                DidSaveTextDocumentParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    text = text,
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
            warn("didSave failed for $uri", it)
        }
    }

    suspend fun didClose(uri: String) {
        val srv = server ?: return
        documentVersions.remove(uri)
        srv.textDocument.didClose(DidCloseTextDocumentParams(textDocument = TextDocumentIdentifier(uri = uri)))
    }

    suspend fun pullDiagnostics(uri: String): List<Diagnostic>? {
        if (!supportsPullDiagnostics) return null
        val srv = server ?: return null
        repeat(2) { attempt ->
            var shouldRetry = false
            val result = runCatching {
                val report = srv.textDocument.diagnostic(
                    DocumentDiagnosticParams(
                        textDocument = TextDocumentIdentifier(uri = uri),
                        identifier = null,
                    ),
                )
                when (report) {
                    is OneOf.Left -> {
                        val items = report.value.items
                        info("[LSP:${spec.languageId}] pullDiagnostics $uri (${items.size})")
                        items
                    }

                    is OneOf.Right -> null
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error

                val msg = error.message.orEmpty()
                if (msg.contains("content modified", ignoreCase = true) && attempt == 0) {
                    shouldRetry = true
                } else if (!msg.contains("cancel", ignoreCase = true) && !msg.contains(
                        "content modified",
                        ignoreCase = true
                    )
                ) {
                    warn("pullDiagnostics failed for $uri: $msg")
                }
            }.getOrNull()

            if (!shouldRetry) return result
            delay(150.milliseconds)
        }
        return null
    }

    suspend fun inlayHints(uri: String, lineCount: Int): List<InlayHint> {
        if (!supportsInlayHints) return emptyList()
        val srv = server ?: return emptyList()
        val endLine = (lineCount - 1).coerceAtLeast(0)
        return runCatching {
            srv.textDocument.inlayHint(
                InlayHintParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    range = Range(Position(0, 0), Position(endLine, 0)),
                ),
            ).orEmpty()
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    suspend fun completion(
        uri: String,
        line: Int,
        column: Int,
        triggerCharacter: String? = null,
    ): List<CompletionItem> {
        if (!supportsCompletion) return emptyList()
        val srv = server ?: return emptyList()
        val context = if (triggerCharacter != null) {
            CompletionContext(
                triggerKind = CompletionTriggerKind.TriggerCharacter,
                triggerCharacter = triggerCharacter,
            )
        } else {
            CompletionContext(triggerKind = CompletionTriggerKind.Invoked)
        }
        return runCatching {
            val items = when (
                val res = srv.textDocument.completion(
                    CompletionParams(
                        textDocument = TextDocumentIdentifier(uri = uri),
                        position = Position(line, column),
                        context = context,
                    ),
                )
            ) {
                is OneOf.Left -> res.value
                is OneOf.Right -> res.value.items
                null -> emptyList()
            }
            info("[LSP:${spec.languageId}] completion ($line:$column) -> ${items.size}")
            items
        }.onFailure { error ->
            if (error is CancellationException) throw error

            val msg = error.message.orEmpty()
            if (!msg.contains("cancel", ignoreCase = true)) {
                warn("completion failed for $uri: $msg")
            }
        }.getOrDefault(emptyList())
    }

    suspend fun hover(uri: String, line: Int, column: Int): Hover? {
        if (!supportsHover) return null
        val srv = server ?: return null
        return runCatching {
            srv.textDocument.hover(
                HoverParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    position = Position(line, column),
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrNull()
    }

    suspend fun highlights(uri: String, line: Int, column: Int): List<DocumentHighlight> {
        if (!supportsHighlight) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            srv.textDocument.documentHighlight(
                DocumentHighlightParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    position = Position(line, column),
                ),
            ).orEmpty()
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    suspend fun links(uri: String): List<DocumentLink> {
        if (!supportsLinks) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            srv.textDocument.documentLink(
                DocumentLinkParams(textDocument = TextDocumentIdentifier(uri = uri)),
            ).orEmpty()
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    suspend fun foldingRanges(uri: String): List<FoldingRange> {
        if (!supportsFolding) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            srv.textDocument.foldingRange(
                FoldingRangeParams(textDocument = TextDocumentIdentifier(uri = uri)),
            ).orEmpty()
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    suspend fun formatting(uri: String, tabSize: Int, insertSpaces: Boolean): List<TextEdit> {
        if (!supportsFormatting) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            srv.textDocument.formatting(
                DocumentFormattingParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    options = FormattingOptions(
                        tabSize = tabSize.coerceAtLeast(1).toUInt(),
                        insertSpaces = insertSpaces,
                    ),
                ),
            ).orEmpty()
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    suspend fun codeActions(
        uri: String,
        range: Range,
        diagnostics: List<Diagnostic>,
    ): List<CodeAction> {
        if (!supportsCodeAction) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            srv.textDocument.codeAction(
                CodeActionParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    range = range,
                    context = CodeActionContext(diagnostics = diagnostics),
                ),
            ).orEmpty().map { entry ->
                when (entry) {
                    is OneOf.Left -> CodeAction(
                        title = entry.value.title,
                        command = entry.value,
                    )

                    is OneOf.Right -> entry.value
                }
            }
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    suspend fun resolveCodeAction(action: CodeAction): CodeAction {
        if (!supportsCodeActionResolve) return action
        val srv = server ?: return action
        return runCatching {
            srv.textDocument.resolveCodeAction(action)
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(action)
    }

    suspend fun codeLenses(uri: String): List<CodeLens> {
        if (!supportsCodeLens) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            srv.textDocument.codeLens(
                CodeLensParams(textDocument = TextDocumentIdentifier(uri = uri)),
            ).orEmpty()
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    suspend fun resolveCodeLens(lens: CodeLens): CodeLens {
        if (!supportsCodeLensResolve) return lens
        val srv = server ?: return lens
        return runCatching {
            srv.textDocument.resolveCodeLens(lens)
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(lens)
    }

    suspend fun resolveDocumentLink(link: DocumentLink): DocumentLink {
        if (!supportsLinkResolve) return link
        val srv = server ?: return link
        return runCatching {
            srv.textDocument.resolveDocumentLink(link)
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(link)
    }

    suspend fun executeCommand(command: String, arguments: JsonElement?) {
        val srv = server ?: return
        val argsList = when (arguments) {
            is JsonArray -> arguments.toList()
            null -> emptyList()
            else -> listOf(arguments)
        }

        runCatching {
            srv.workspace.executeCommand(
                ExecuteCommandParams(
                    command = command,
                    arguments = argsList,
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
            warn("executeCommand failed for $command", it)
        }
    }

    suspend fun signatureHelp(
        uri: String,
        line: Int,
        column: Int,
        triggerCharacter: String? = null,
    ): SignatureHelp? {
        if (!supportsSignatureHelp) return null
        val srv = server ?: return null
        val ctx = if (triggerCharacter != null) {
            SignatureHelpContext(
                triggerKind = SignatureHelpTriggerKind.TriggerCharacter,
                triggerCharacter = triggerCharacter,
                isRetrigger = false,
            )
        } else {
            SignatureHelpContext(
                triggerKind = SignatureHelpTriggerKind.Invoked,
                isRetrigger = false,
            )
        }
        return runCatching {
            srv.textDocument.signatureHelp(
                SignatureHelpParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    position = Position(line, column),
                    context = ctx,
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrNull()
    }

    suspend fun documentColors(uri: String): List<ColorInformation> {
        if (!supportsDocumentColor) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            srv.textDocument.documentColor(
                DocumentColorParams(textDocument = TextDocumentIdentifier(uri = uri)),
            )
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    suspend fun semanticTokens(uri: String): Pair<List<UInt>, SemanticTokensLegend>? {
        val legend = semanticTokensLegend ?: return null
        if (!supportsSemanticTokens) return null
        val srv = server ?: return null
        val tokens = runCatching {
            srv.textDocument.semanticTokensFull(
                SemanticTokensParams(textDocument = TextDocumentIdentifier(uri = uri)),
            )
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrNull() ?: return null
        return tokens.data to legend
    }

    suspend fun linkedEditingRanges(uri: String, line: Int, column: Int): LinkedEditingRanges? {
        if (!supportsLinkedEditing) return null
        val srv = server ?: return null
        return runCatching {
            srv.textDocument.linkedEditingRange(
                LinkedEditingRangeParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    position = Position(line, column),
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrNull()
    }

    suspend fun inlineCompletion(
        uri: String,
        line: Int,
        column: Int,
        automatic: Boolean,
    ): List<InlineCompletionItem> {
        if (!supportsInlineCompletion) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            when (
                val res = srv.textDocument.inlineCompletion(
                    InlineCompletionParams(
                        textDocument = TextDocumentIdentifier(uri = uri),
                        position = Position(line, column),
                        context = InlineCompletionContext(
                            triggerKind = if (automatic) {
                                InlineCompletionTriggerKind.Automatic
                            } else {
                                InlineCompletionTriggerKind.Invoked
                            },
                            selectedCompletionInfo = null,
                        ),
                    ),
                )
            ) {
                is OneOf.Left -> res.value
                is OneOf.Right -> res.value.items
                null -> emptyList()
            }
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    suspend fun definition(uri: String, line: Int, column: Int): OneOf<List<Location>, List<LocationLink>>? {
        if (!supportsDefinition) return null
        val srv = server ?: return null
        return runCatching {
            srv.textDocument.definition(
                DefinitionParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    position = Position(line, column),
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrNull()
    }

    suspend fun typeDefinition(uri: String, line: Int, column: Int): OneOf<List<Location>, List<LocationLink>>? {
        if (!supportsTypeDefinition) return null
        val srv = server ?: return null
        return runCatching {
            srv.textDocument.typeDefinition(
                TypeDefinitionParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    position = Position(line, column),
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrNull()
    }

    suspend fun implementation(uri: String, line: Int, column: Int): OneOf<List<Location>, List<LocationLink>>? {
        if (!supportsImplementation) return null
        val srv = server ?: return null
        return runCatching {
            srv.textDocument.implementation(
                ImplementationParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    position = Position(line, column),
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrNull()
    }

    suspend fun references(uri: String, line: Int, column: Int): List<Location> {
        if (!supportsReferences) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            srv.textDocument.references(
                ReferenceParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    position = Position(line, column),
                    context = ReferenceContext(includeDeclaration = true),
                ),
            ).orEmpty()
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    @Suppress("DEPRECATION")
    suspend fun documentSymbols(uri: String): OneOf<List<DocumentSymbol>, List<SymbolInformation>>? {
        if (!supportsDocumentSymbol) return null
        val srv = server ?: return null
        return runCatching {
            srv.textDocument.documentSymbol(
                DocumentSymbolParams(textDocument = TextDocumentIdentifier(uri = uri)),
            )
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrNull()
    }

    suspend fun prepareRename(uri: String, line: Int, column: Int): Pair<Range, String?>? {
        if (!supportsRename) return null
        val srv = server ?: return null
        if (!supportsPrepareRename) return null
        return runCatching {
            when (
                val res = srv.textDocument.prepareRename(
                    PrepareRenameParams(
                        textDocument = TextDocumentIdentifier(uri = uri),
                        position = Position(line, column),
                    ),
                )
            ) {
                is OneOfThree.First -> res.value to null
                is OneOfThree.Second -> res.value.range to res.value.placeholder
                is OneOfThree.Third -> null
                null -> null
            }
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrNull()
    }

    suspend fun rename(uri: String, line: Int, column: Int, newName: String): WorkspaceEdit? {
        if (!supportsRename) return null
        val srv = server ?: return null
        return runCatching {
            srv.textDocument.rename(
                RenameParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    position = Position(line, column),
                    newName = newName,
                ),
            )
        }.onFailure {
            if (it is CancellationException) throw it
            warn("rename failed for $uri", it)
        }.getOrNull()
    }

    suspend fun rangeFormatting(
        uri: String,
        range: Range,
        tabSize: Int,
        insertSpaces: Boolean,
    ): List<TextEdit> {
        if (!supportsRangeFormatting) return emptyList()
        val srv = server ?: return emptyList()
        return runCatching {
            srv.textDocument.rangeFormatting(
                DocumentRangeFormattingParams(
                    textDocument = TextDocumentIdentifier(uri = uri),
                    range = range,
                    options = FormattingOptions(
                        tabSize = tabSize.coerceAtLeast(1).toUInt(),
                        insertSpaces = insertSpaces,
                    ),
                ),
            ).orEmpty()
        }.onFailure {
            if (it is CancellationException) throw it
        }.getOrDefault(emptyList())
    }

    override fun close() {
        val srv = server
        server = null
        documentVersions.clear()
        progressMap.clear()
        onProgressChanged(emptyMap())
        setStatus(LspStatus.Stopped)
        if (srv != null) {
            scope.launch {
                withTimeoutOrNull(1.seconds) { srv.shutdown() }
                srv.exit()
                srv.close()
                scope.cancel()
            }
        } else {
            scope.cancel()
        }
    }
}

private fun rustAnalyzerConfig(): JsonObject = buildJsonObject {
    put("inlayHints", buildJsonObject {
        put("typeHints", buildJsonObject { put("enable", true); put("hideNamedConstructor", false) })
        put("parameterHints", buildJsonObject { put("enable", true) })
        put("chainingHints", buildJsonObject { put("enable", true) })
        put("closingBraceHints", buildJsonObject { put("enable", true); put("minLines", 25) })
        put("closureReturnTypeHints", buildJsonObject { put("enable", "always") })
        put("lifetimeElisionHints", buildJsonObject { put("enable", "always") })
        put("reborrowHints", buildJsonObject { put("enable", "always") })
        put("bindingModeHints", buildJsonObject { put("enable", true) })
    })
    put("checkOnSave", true)
    put("check", buildJsonObject { put("command", "check") })
    put("diagnostics", buildJsonObject { put("enable", true) })
    put("completion", buildJsonObject {
        put("autoimport", buildJsonObject { put("enable", true) })
        put("postfix", buildJsonObject { put("enable", true) })
    })
}
