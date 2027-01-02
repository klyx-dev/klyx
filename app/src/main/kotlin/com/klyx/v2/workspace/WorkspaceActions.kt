package com.klyx.v2.workspace

import com.klyx.core.Disposable
import com.klyx.core.action.Action
import com.klyx.core.action.ActionMeta
import com.klyx.core.action.ActionRegistrar
import com.klyx.core.action.action
import com.klyx.core.io.name
import com.klyx.core.merge
import com.klyx.core.settings.SettingsStore
import com.klyx.v2.lsp.LspHost
import com.klyx.v2.lsp.LspRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.koin.core.annotation.Single

@Serializable
object NewScratchTab : Action

@Serializable
object SaveActiveTab : Action

@Serializable
object SaveAllTabs : Action

@Serializable
object CloseActiveTab : Action

@Serializable
object NextTab : Action

@Serializable
object PreviousTab : Action

@Serializable
object Undo : Action

@Serializable
object Redo : Action

@Serializable
object SelectAll : Action

@Serializable
object FoldAll : Action

@Serializable
object UnfoldAll : Action

@Serializable
object ToggleWordWrap : Action

@Serializable
object ToggleFindBar : Action

@Serializable
object FindNext : Action

@Serializable
object FindPrevious : Action

@Serializable
object ClearSearch : Action

@Serializable
object LspCompletion : Action

@Serializable
object LspInlineCompletion : Action

@Serializable
object LspSignatureHelp : Action

@Serializable
object LspCodeActions : Action

@Serializable
object LspHover : Action

@Serializable
object LspFormat : Action

@Serializable
object LspFormatSelection : Action

@Serializable
object LspGoToDefinition : Action

@Serializable
object LspGoToTypeDefinition : Action

@Serializable
object LspGoToImplementation : Action

@Serializable
object LspFindReferences : Action

@Serializable
object LspDocumentSymbols : Action

@Serializable
object LspRenameSymbol : Action

@Serializable
object LspNextDiagnostic : Action

@Serializable
object LspPreviousDiagnostic : Action

@Serializable
object LspRestartServer : Action

@Single
class WorkspaceActions(
    private val workspace: Workspace,
    private val settingsStore: SettingsStore,
    private val lspHost: LspHost,
) : ActionRegistrar {

    val actionIds: Set<String> = setOf(
        "file.new",
        "file.save",
        "file.saveAll",
        "file.closeTab",
        "navigation.nextTab",
        "navigation.previousTab",
        "editor.undo",
        "editor.redo",
        "editor.selectAll",
        "editor.foldAll",
        "editor.unfoldAll",
        "editor.toggleWordWrap",
        "search.find",
        "search.findNext",
        "search.findPrevious",
        "search.clear",
        "lsp.completion",
        "lsp.inlineCompletion",
        "lsp.signatureHelp",
        "lsp.codeActions",
        "lsp.hover",
        "lsp.format",
        "lsp.formatSelection",
        "lsp.definition",
        "lsp.typeDefinition",
        "lsp.implementation",
        "lsp.references",
        "lsp.symbols",
        "lsp.rename",
        "lsp.nextDiagnostic",
        "lsp.previousDiagnostic",
        "lsp.restartServer",
    )

    override fun registerActions(): Disposable = listOf(
        action<NewScratchTab>(
            ActionMeta(
                id = "file.new",
                title = "New Scratch File",
                category = "File",
                description = "Create a new untitled editor tab",
                defaultShortcut = "Ctrl+N",
                keywords = listOf("new", "scratch", "untitled", "tab", "file"),
                icon = "newFile",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.newUntitledTab()
            }
        },
        action<SaveActiveTab>(
            ActionMeta(
                id = "file.save",
                title = "Save File",
                category = "File",
                description = "Save the active tab to disk",
                defaultShortcut = "Ctrl+S",
                keywords = listOf("save", "write", "disk", "file"),
                icon = "save",
            )
        ) {
            workspace.saveActiveTab()
        },
        action<SaveAllTabs>(
            ActionMeta(
                id = "file.saveAll",
                title = "Save All Files",
                category = "File",
                description = "Save all modified tabs to disk",
                defaultShortcut = "Ctrl+Shift+S",
                keywords = listOf("save", "all", "write", "disk", "files"),
                icon = "saveAll",
            )
        ) {
            workspace.saveAllTabs()
        },
        action<CloseActiveTab>(
            ActionMeta(
                id = "file.closeTab",
                title = "Close Active Tab",
                category = "File",
                description = "Close the currently active tab",
                defaultShortcut = "Ctrl+W",
                keywords = listOf("close", "tab", "file"),
                icon = "close",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.closeActiveTab()
            }
        },
        action<NextTab>(
            ActionMeta(
                id = "navigation.nextTab",
                title = "Next Tab",
                category = "Navigation",
                description = "Switch to the next open tab",
                defaultShortcut = "Ctrl+Tab",
                keywords = listOf("next", "tab", "switch", "forward"),
                icon = "arrowForward",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activateAdjacentTab(1)
            }
        },
        action<PreviousTab>(
            ActionMeta(
                id = "navigation.previousTab",
                title = "Previous Tab",
                category = "Navigation",
                description = "Switch to the previous open tab",
                defaultShortcut = "Ctrl+Shift+Tab",
                keywords = listOf("previous", "prev", "tab", "switch", "back"),
                icon = "arrowBack",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activateAdjacentTab(-1)
            }
        },
        action<Undo>(
            ActionMeta(
                id = "editor.undo",
                title = "Undo",
                category = "Edit",
                description = "Undo the last change in the active editor",
                defaultShortcut = "Ctrl+Z",
                keywords = listOf("undo", "revert", "back", "edit"),
                icon = "undo",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.undo()
            }
        },
        action<Redo>(
            ActionMeta(
                id = "editor.redo",
                title = "Redo",
                category = "Edit",
                description = "Redo the previously undone change",
                defaultShortcut = "Ctrl+Shift+Z",
                keywords = listOf("redo", "reapply", "forward", "edit"),
                icon = "redo",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.redo()
            }
        },
        action<SelectAll>(
            ActionMeta(
                id = "editor.selectAll",
                title = "Select All",
                category = "Edit",
                description = "Select all text in the active editor",
                defaultShortcut = "Ctrl+A",
                keywords = listOf("select", "all", "highlight", "edit"),
                icon = "selectAll",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.selectAll()
            }
        },
        action<FoldAll>(
            ActionMeta(
                id = "editor.foldAll",
                title = "Fold All",
                category = "Editor",
                description = "Collapse all foldable regions in the active editor",
                defaultShortcut = null,
                keywords = listOf("fold", "collapse", "all", "regions", "code"),
                icon = "foldAll",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.foldAll()
            }
        },
        action<UnfoldAll>(
            ActionMeta(
                id = "editor.unfoldAll",
                title = "Unfold All",
                category = "Editor",
                description = "Expand all folded regions in the active editor",
                defaultShortcut = null,
                keywords = listOf("unfold", "expand", "all", "regions", "code"),
                icon = "unfoldAll",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.unfoldAll()
            }
        },
        action<ToggleWordWrap>(
            ActionMeta(
                id = "editor.toggleWordWrap",
                title = "Toggle Word Wrap",
                category = "Editor",
                description = "Enable or disable soft wrapping for editor lines",
                defaultShortcut = "Alt+Z",
                keywords = listOf("wrap", "word wrap", "soft wrap", "toggle"),
                icon = "wrap",
            )
        ) {
            settingsStore.updateEditor { editor ->
                editor.copy(
                    display = editor.display.copy(wordWrap = !editor.display.wordWrap),
                )
            }
        },
        action<ToggleFindBar>(
            ActionMeta(
                id = "search.find",
                title = "Find & Replace",
                category = "Search",
                description = "Open or close the find and replace bar",
                defaultShortcut = "Ctrl+F",
                keywords = listOf("find", "replace", "search", "bar"),
                icon = "find",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.toggleFindBar()
            }
        },
        action<FindNext>(
            ActionMeta(
                id = "search.findNext",
                title = "Find Next",
                category = "Search",
                description = "Jump to the next search match",
                defaultShortcut = "F3",
                keywords = listOf("find", "next", "search", "match"),
                icon = "findNext",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.findNext()
            }
        },
        action<FindPrevious>(
            ActionMeta(
                id = "search.findPrevious",
                title = "Find Previous",
                category = "Search",
                description = "Jump to the previous search match",
                defaultShortcut = "Shift+F3",
                keywords = listOf("find", "previous", "prev", "search", "match"),
                icon = "findPrevious",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.findPrevious()
            }
        },
        action<ClearSearch>(
            ActionMeta(
                id = "search.clear",
                title = "Clear Search",
                category = "Search",
                description = "Clear active search highlights",
                defaultShortcut = null,
                keywords = listOf("clear", "search", "highlight", "reset"),
                icon = "clearSearch",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.clearSearch()
            }
        },
        action<LspCompletion>(
            ActionMeta(
                id = "lsp.completion",
                title = "Trigger Completion",
                category = "LSP",
                description = "Request code completions at the cursor",
                defaultShortcut = "Ctrl+Space",
                keywords = listOf("lsp", "complete", "completion", "autocomplete", "suggest"),
                icon = "completion",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.requestCompletion(tab)
        },
        action<LspInlineCompletion>(
            ActionMeta(
                id = "lsp.inlineCompletion",
                title = "Trigger Inline Completion",
                category = "LSP",
                description = "Request inline ghost-text suggestion at the cursor",
                defaultShortcut = "Alt+\\",
                keywords = listOf("lsp", "inline", "ghost", "completion", "suggest"),
                icon = "completion",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.requestInlineCompletion(tab, automatic = false)
        },
        action<LspSignatureHelp>(
            ActionMeta(
                id = "lsp.signatureHelp",
                title = "Trigger Signature Help",
                category = "LSP",
                description = "Show parameter info for the active function call",
                defaultShortcut = "Ctrl+Shift+Space",
                keywords = listOf("lsp", "signature", "parameter", "params", "help"),
                icon = "symbol",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.requestSignatureHelp(tab)
        },
        action<LspCodeActions>(
            ActionMeta(
                id = "lsp.codeActions",
                title = "Code Actions / Quick Fix",
                category = "LSP",
                description = "Show available quick fixes and refactorings",
                defaultShortcut = "Alt+Enter",
                keywords = listOf("lsp", "code action", "quick fix", "refactor", "fix"),
                icon = "completion",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.requestCodeActions(tab)
        },
        action<LspHover>(
            ActionMeta(
                id = "lsp.hover",
                title = "Show Hover Docs",
                category = "LSP",
                description = "Display documentation for the symbol under the cursor",
                defaultShortcut = "Ctrl+K",
                keywords = listOf("lsp", "hover", "docs", "documentation", "info"),
                icon = "find",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.requestHover(tab)
        },
        action<LspFormat>(
            ActionMeta(
                id = "lsp.format",
                title = "Format Document",
                category = "LSP",
                description = "Format the active file using its language server",
                defaultShortcut = "Shift+Alt+F",
                keywords = listOf("lsp", "format", "pretty", "indent"),
                icon = "format",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.formatTab(tab)
        },
        action<LspFormatSelection>(
            ActionMeta(
                id = "lsp.formatSelection",
                title = "Format Selection",
                category = "LSP",
                description = "Format the selected text range using its language server",
                defaultShortcut = null,
                keywords = listOf("lsp", "format", "selection", "range", "indent"),
                icon = "format",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.formatSelection(tab)
        },
        action<LspGoToDefinition>(
            ActionMeta(
                id = "lsp.definition",
                title = "Go to Definition",
                category = "LSP",
                description = "Jump to where the symbol under the cursor is defined",
                defaultShortcut = "F12",
                keywords = listOf("lsp", "definition", "goto", "jump", "symbol"),
                icon = "arrowForward",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.goToDefinition(tab)
        },
        action<LspGoToTypeDefinition>(
            ActionMeta(
                id = "lsp.typeDefinition",
                title = "Go to Type Definition",
                category = "LSP",
                description = "Jump to the type definition of the symbol under the cursor",
                defaultShortcut = null,
                keywords = listOf("lsp", "type", "definition", "goto"),
                icon = "arrowForward",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.goToTypeDefinition(tab)
        },
        action<LspGoToImplementation>(
            ActionMeta(
                id = "lsp.implementation",
                title = "Go to Implementation",
                category = "LSP",
                description = "Jump to implementations of the symbol under the cursor",
                defaultShortcut = "Ctrl+F12",
                keywords = listOf("lsp", "implementation", "impl", "goto"),
                icon = "arrowForward",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.goToImplementation(tab)
        },
        action<LspFindReferences>(
            ActionMeta(
                id = "lsp.references",
                title = "Find References",
                category = "LSP",
                description = "List all references to the symbol under the cursor",
                defaultShortcut = "Shift+F12",
                keywords = listOf("lsp", "references", "usages", "find"),
                icon = "search",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.findReferences(tab)
        },
        action<LspDocumentSymbols>(
            ActionMeta(
                id = "lsp.symbols",
                title = "Go to Symbol in File",
                category = "LSP",
                description = "Browse symbols and outline of the active file",
                defaultShortcut = "Ctrl+Shift+O",
                keywords = listOf("lsp", "symbol", "outline", "jump", "navigate"),
                icon = "symbol",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.openDocumentSymbols(tab)
        },
        action<LspRenameSymbol>(
            ActionMeta(
                id = "lsp.rename",
                title = "Rename Symbol",
                category = "LSP",
                description = "Rename the symbol under the cursor across files",
                defaultShortcut = "F2",
                keywords = listOf("lsp", "rename", "refactor", "symbol"),
                icon = "find",
            )
        ) {
            val tab = workspace.activeTab ?: return@action
            lspHost.beginRenameSymbol(tab)
        },
        action<LspNextDiagnostic>(
            ActionMeta(
                id = "lsp.nextDiagnostic",
                title = "Next Problem",
                category = "LSP",
                description = "Jump to the next diagnostic in the active file",
                defaultShortcut = "F8",
                keywords = listOf("lsp", "next", "error", "warning", "diagnostic", "problem"),
                icon = "findNext",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.nextDiagnostic()
            }
        },
        action<LspPreviousDiagnostic>(
            ActionMeta(
                id = "lsp.previousDiagnostic",
                title = "Previous Problem",
                category = "LSP",
                description = "Jump to the previous diagnostic in the active file",
                defaultShortcut = "Shift+F8",
                keywords = listOf("lsp", "previous", "prev", "error", "warning", "diagnostic", "problem"),
                icon = "findPrevious",
            )
        ) {
            withContext(Dispatchers.Main.immediate) {
                workspace.activeTab?.state?.previousDiagnostic()
            }
        },
        action<LspRestartServer>(
            ActionMeta(
                id = "lsp.restartServer",
                title = "Restart Language Server",
                category = "LSP",
                description = "Restart the language server for the active file",
                defaultShortcut = null,
                keywords = listOf("lsp", "restart", "reload", "server"),
                icon = "restart",
            )
        ) {
            val file = workspace.activeTab?.file ?: return@action
            val spec = LspRegistry.specForFileName(file.name) ?: return@action
            lspHost.restartServer(spec.languageId)
        },
    ).merge()
}
