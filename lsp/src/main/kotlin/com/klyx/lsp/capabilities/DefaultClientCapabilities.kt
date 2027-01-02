package com.klyx.lsp.capabilities

import com.klyx.lsp.CodeActionKind
import com.klyx.lsp.CompletionItemTag
import com.klyx.lsp.MarkupKind
import com.klyx.lsp.TokenFormat
import com.klyx.lsp.types.asRight

fun defaultClientCapabilities(): ClientCapabilities = ClientCapabilities(
    workspace = WorkspaceClientCapabilities(
        workspaceFolders = true,
        applyEdit = true,
        configuration = true,
        inlayHint = InlayHintWorkspaceClientCapabilities(refreshSupport = true),
        codeLens = CodeLensWorkspaceClientCapabilities(refreshSupport = true),
        semanticTokens = SemanticTokensWorkspaceClientCapabilities(refreshSupport = true),
        diagnostics = DiagnosticWorkspaceClientCapabilities(refreshSupport = true),
        executeCommand = ExecuteCommandCapabilities(dynamicRegistration = false),
    ),
    textDocument = TextDocumentClientCapabilities(
        synchronization = SynchronizationCapabilities(
            dynamicRegistration = false,
            willSave = false,
            willSaveWaitUntil = false,
            didSave = true,
        ),
        completion = CompletionCapabilities(
            dynamicRegistration = false,
            contextSupport = true,
            completionItem = CompletionItemCapabilities(
                snippetSupport = true,
                commitCharactersSupport = true,
                documentationFormat = listOf(MarkupKind.Markdown, MarkupKind.PlainText),
                deprecatedSupport = true,
                preselectSupport = true,
                labelDetailsSupport = true,
                insertReplaceSupport = true,
                tagSupport = CompletionItemTagSupportClientCapabilities(
                    valueSet = listOf(CompletionItemTag.Deprecated),
                ),
                resolveSupport = CompletionItemResolveSupportClientCapabilities(
                    properties = listOf("documentation", "detail"),
                ),
            ),
        ),
        references = ReferenceClientCapabilities(dynamicRegistration = false),
        definition = DefinitionCapabilities(linkSupport = true),
        typeDefinition = TypeDefinitionClientCapabilities(linkSupport = true),
        implementation = ImplementationClientCapabilities(linkSupport = true),
        documentSymbol = DocumentSymbolCapabilities(
            dynamicRegistration = false,
            hierarchicalDocumentSymbolSupport = true,
        ),
        documentLink = DocumentLinkClientCapabilities(
            dynamicRegistration = false,
            tooltipSupport = true,
        ),
        colorProvider = DocumentColorClientCapabilities(dynamicRegistration = false),
        formatting = FormattingCapabilities(dynamicRegistration = false),
        rename = RenameCapabilities(
            dynamicRegistration = false,
            prepareSupport = true,
        ),
        linkedEditingRange = LinkedEditingRangeClientCapabilities(dynamicRegistration = false),
        signatureHelp = SignatureHelpCapabilities(
            dynamicRegistration = false,
            contextSupport = true,
            signatureInformation = SignatureInformationCapabilities(
                documentationFormat = listOf(MarkupKind.Markdown, MarkupKind.PlainText),
                parameterInformation = ParameterInformationCapabilities(labelOffsetSupport = true),
                activeParameterSupport = true,
            ),
        ),
        semanticTokens = SemanticTokensClientCapabilities(
            dynamicRegistration = false,
            requests = SemanticTokensClientCapabilitiesRequests(
                full = SemanticTokensClientCapabilitiesRequestsFull(delta = false).asRight(),
            ),
            tokenTypes = listOf(
                "namespace",
                "type",
                "class",
                "enum",
                "interface",
                "struct",
                "typeParameter",
                "parameter",
                "variable",
                "property",
                "enumMember",
                "event",
                "function",
                "method",
                "macro",
                "keyword",
                "modifier",
                "comment",
                "string",
                "number",
                "regexp",
                "operator",
                "decorator",
            ),
            tokenModifiers = listOf(
                "declaration",
                "definition",
                "readonly",
                "static",
                "deprecated",
                "abstract",
                "async",
                "modification",
                "documentation",
                "defaultLibrary",
            ),
            formats = listOf(TokenFormat.Relative),
            overlappingTokenSupport = false,
            multilineTokenSupport = false,
            augmentsSyntaxTokens = true,
        ),
        inlineCompletion = InlineCompletionClientCapabilities(dynamicRegistration = false),
        hover = HoverCapabilities(
            contentFormat = listOf(MarkupKind.Markdown, MarkupKind.PlainText),
        ),
        publishDiagnostics = PublishDiagnosticsCapabilities(
            relatedInformation = true,
            versionSupport = true,
        ),
        diagnostic = DiagnosticClientCapabilities(
            relatedDocumentSupport = false,
            relatedInformation = true,
        ),
        foldingRange = FoldingRangeClientCapabilities(
            dynamicRegistration = false,
            lineFoldingOnly = false,
        ),
        codeLens = CodeLensClientCapabilities(
            dynamicRegistration = false,
            resolveSupport = ClientCodeLensResolveOptions(
                properties = listOf("command"),
            ),
        ),
        documentHighlight = DocumentHighlightClientCapabilities(
            dynamicRegistration = false,
        ),
        rangeFormatting = RangeFormattingCapabilities(dynamicRegistration = false),
        codeAction = CodeActionCapabilities(
            codeActionLiteralSupport = CodeActionLiteralSupportCapabilities(
                codeActionKind = CodeActionKindCapabilities(
                    valueSet = listOf(
                        CodeActionKind.QuickFix,
                        CodeActionKind.Refactor,
                        CodeActionKind.RefactorExtract,
                        CodeActionKind.RefactorInline,
                        CodeActionKind.RefactorRewrite,
                        CodeActionKind.Source,
                        CodeActionKind.SourceOrganizeImports,
                    )
                )
            )
        ),
        inlayHint = InlayHintClientCapabilities(
            dynamicRegistration = false,
            resolveSupport = ResolveSupportCapabilities(
                properties = listOf("tooltip", "textEdits"),
            ),
        ),
    ),
    window = WindowClientCapabilities(
        workDoneProgress = true,
    ),
)
