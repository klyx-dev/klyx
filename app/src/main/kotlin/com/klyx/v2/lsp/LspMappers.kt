package com.klyx.v2.lsp

import androidx.compose.ui.graphics.Color
import com.itsvks.haumea.language.fold.FoldKind
import com.itsvks.haumea.language.fold.FoldRange
import com.itsvks.haumea.language.hover.HoverInfo
import com.itsvks.haumea.syntax.StyleId
import com.itsvks.haumea.text.TextRange
import com.klyx.lsp.CodeAction
import com.klyx.lsp.CodeBlock
import com.klyx.lsp.CodeLens
import com.klyx.lsp.ColorInformation
import com.klyx.lsp.CompletionItem
import com.klyx.lsp.CompletionItemKind
import com.klyx.lsp.Diagnostic
import com.klyx.lsp.DiagnosticSeverity
import com.klyx.lsp.DocumentHighlight
import com.klyx.lsp.DocumentHighlightKind
import com.klyx.lsp.DocumentLink
import com.klyx.lsp.DocumentSymbol
import com.klyx.lsp.FoldingRange
import com.klyx.lsp.FoldingRangeKind
import com.klyx.lsp.Hover
import com.klyx.lsp.InlayHint
import com.klyx.lsp.InlayHintKind
import com.klyx.lsp.InlineCompletionItem
import com.klyx.lsp.InsertTextFormat
import com.klyx.lsp.LinkedEditingRanges
import com.klyx.lsp.Location
import com.klyx.lsp.LocationLink
import com.klyx.lsp.MarkupKind
import com.klyx.lsp.Range
import com.klyx.lsp.SemanticTokensLegend
import com.klyx.lsp.SignatureHelp
import com.klyx.lsp.SymbolInformation
import com.klyx.lsp.SymbolKind
import com.klyx.lsp.TextEdit
import com.klyx.lsp.types.NumberOrString
import com.klyx.lsp.types.OneOf
import com.klyx.lsp.types.OneOfThree
import com.itsvks.haumea.language.CodeAction as HaumeaCodeAction
import com.itsvks.haumea.language.CodeLens as HaumeaCodeLens
import com.itsvks.haumea.language.DocumentColor as HaumeaDocumentColor
import com.itsvks.haumea.language.LinkedEditingRanges as HaumeaLinkedEditingRanges
import com.itsvks.haumea.language.completion.CompletionItem as HaumeaCompletionItem
import com.itsvks.haumea.language.completion.CompletionItemKind as HaumeaCompletionItemKind
import com.itsvks.haumea.language.completion.InlineCompletion as HaumeaInlineCompletion
import com.itsvks.haumea.language.completion.InsertTextFormat as HaumeaInsertTextFormat
import com.itsvks.haumea.language.diagnostic.Diagnostic as HaumeaDiagnostic
import com.itsvks.haumea.language.diagnostic.DiagnosticSeverity as HaumeaDiagnosticSeverity
import com.itsvks.haumea.language.highlight.DocumentHighlight as HaumeaDocumentHighlight
import com.itsvks.haumea.language.highlight.DocumentHighlightKind as HaumeaDocumentHighlightKind
import com.itsvks.haumea.language.hover.MarkupKind as HaumeaMarkupKind
import com.itsvks.haumea.language.inlay.InlayHint as HaumeaInlayHint
import com.itsvks.haumea.language.inlay.InlayHintKind as HaumeaInlayHintKind
import com.itsvks.haumea.language.link.DocumentLink as HaumeaDocumentLink
import com.itsvks.haumea.language.signature.SignatureHelp as HaumeaSignatureHelp
import com.itsvks.haumea.language.signature.SignatureInfo as HaumeaSignatureInfo
import com.itsvks.haumea.language.signature.SignatureParameter as HaumeaSignatureParameter
import com.itsvks.haumea.syntax.SemanticToken as HaumeaSemanticToken
import com.itsvks.haumea.text.TextEdit as HaumeaTextEdit

internal fun Range.toHaumea(): TextRange = TextRange(
    startLine = start.line.toInt(),
    startColumn = start.character.toInt(),
    endLine = end.line.toInt(),
    endColumn = end.character.toInt(),
)

internal fun TextEdit.toHaumea(): HaumeaTextEdit = HaumeaTextEdit(
    range = range.toHaumea(),
    newText = newText,
)

internal fun Diagnostic.messageText(): String = when (val msg = message) {
    is OneOf.Left -> msg.value
    is OneOf.Right -> msg.value.value
}

internal fun NumberOrString?.asCodeString(): String? = when (this) {
    is OneOf.Left -> value.toString()
    is OneOf.Right -> value
    null -> null
}

internal fun Diagnostic.toHaumea(): HaumeaDiagnostic = HaumeaDiagnostic(
    range = range.toHaumea(),
    severity = when (severity) {
        DiagnosticSeverity.Error, null -> HaumeaDiagnosticSeverity.Error
        DiagnosticSeverity.Warning -> HaumeaDiagnosticSeverity.Warning
        DiagnosticSeverity.Information -> HaumeaDiagnosticSeverity.Information
        DiagnosticSeverity.Hint -> HaumeaDiagnosticSeverity.Hint
        else -> HaumeaDiagnosticSeverity.Error
    },
    message = messageText(),
    code = code.asCodeString(),
    source = source,
)

internal fun InlayHint.toHaumea(): HaumeaInlayHint {
    val labelText = when (val l = label) {
        is OneOf.Left -> l.value
        is OneOf.Right -> l.value.joinToString(separator = "") { it.value }
    }
    val tooltipText = when (val t = tooltip) {
        is OneOf.Left -> t.value
        is OneOf.Right -> t.value.value
        null -> null
    }
    return HaumeaInlayHint(
        line = position.line.toInt(),
        column = position.character.toInt(),
        label = labelText,
        kind = when (kind) {
            InlayHintKind.Type -> HaumeaInlayHintKind.Type
            InlayHintKind.Parameter -> HaumeaInlayHintKind.Parameter
            else -> HaumeaInlayHintKind.Other
        },
        paddingLeft = paddingLeft == true,
        paddingRight = paddingRight == true,
        tooltip = tooltipText,
    )
}

internal fun CompletionItem.toHaumea(): HaumeaCompletionItem {
    val edit = textEdit
    val replaceRange = when (edit) {
        is OneOf.Left -> edit.value.range.toHaumea()
        is OneOf.Right -> edit.value.replace.toHaumea()
        null -> null
    }
    val insertValue = when (edit) {
        is OneOf.Left -> edit.value.newText
        is OneOf.Right -> edit.value.newText
        null -> insertText ?: label
    }
    val docText = when (val doc = documentation) {
        is OneOf.Left -> doc.value
        is OneOf.Right -> doc.value.value
        null -> null
    }
    return HaumeaCompletionItem(
        label = label,
        kind = kind.toHaumea(),
        detail = detail,
        insertText = insertValue,
        documentation = docText,
        replaceRange = replaceRange,
        insertTextFormat = when (insertTextFormat) {
            InsertTextFormat.Snippet -> HaumeaInsertTextFormat.Snippet
            else -> HaumeaInsertTextFormat.PlainText
        },
    )
}

private fun CompletionItemKind?.toHaumea(): HaumeaCompletionItemKind = when (this) {
    CompletionItemKind.Method -> HaumeaCompletionItemKind.Method
    CompletionItemKind.Function -> HaumeaCompletionItemKind.Function
    CompletionItemKind.Constructor -> HaumeaCompletionItemKind.Constructor
    CompletionItemKind.Field -> HaumeaCompletionItemKind.Field
    CompletionItemKind.Variable -> HaumeaCompletionItemKind.Variable
    CompletionItemKind.Class -> HaumeaCompletionItemKind.Class
    CompletionItemKind.Interface -> HaumeaCompletionItemKind.Interface
    CompletionItemKind.Module -> HaumeaCompletionItemKind.Module
    CompletionItemKind.Property -> HaumeaCompletionItemKind.Property
    CompletionItemKind.Keyword -> HaumeaCompletionItemKind.Keyword
    CompletionItemKind.Snippet -> HaumeaCompletionItemKind.Snippet
    CompletionItemKind.Constant -> HaumeaCompletionItemKind.Constant
    CompletionItemKind.Enum, CompletionItemKind.EnumMember -> HaumeaCompletionItemKind.Enum
    CompletionItemKind.Struct -> HaumeaCompletionItemKind.Struct
    CompletionItemKind.TypeParameter -> HaumeaCompletionItemKind.TypeParameter
    else -> HaumeaCompletionItemKind.Text
}

@Suppress("DEPRECATION")
internal fun Hover.toHaumea(): HoverInfo? {
    val [text, kind] = when (val c = contents) {
        is OneOfThree.First -> formatMarkedString(c.value) to HaumeaMarkupKind.Markdown
        is OneOfThree.Second -> c.value.joinToString("\n\n") { formatMarkedString(it) } to HaumeaMarkupKind.Markdown
        is OneOfThree.Third -> {
            (val kind, val value) = c.value
            val mk = if (kind == MarkupKind.Markdown) HaumeaMarkupKind.Markdown else HaumeaMarkupKind.PlainText
            value to mk
        }
    }
    if (text.isBlank()) return null
    return HoverInfo(
        contents = text,
        range = range?.toHaumea(),
        kind = kind,
    )
}

@Suppress("DEPRECATION")
private fun formatMarkedString(ms: OneOf<String, CodeBlock>): String = when (ms) {
    is OneOf.Left -> ms.value
    is OneOf.Right -> "```${ms.value.language}\n${ms.value.value}\n```"
}

internal fun DocumentHighlight.toHaumea(): HaumeaDocumentHighlight = HaumeaDocumentHighlight(
    range = range.toHaumea(),
    kind = when (kind) {
        DocumentHighlightKind.Read -> HaumeaDocumentHighlightKind.Read
        DocumentHighlightKind.Write -> HaumeaDocumentHighlightKind.Write
        else -> HaumeaDocumentHighlightKind.Text
    },
)

internal fun DocumentLink.toHaumea(): HaumeaDocumentLink? {
    val dest = target ?: return null
    return HaumeaDocumentLink(
        range = range.toHaumea(),
        target = dest,
        tooltip = tooltip,
    )
}

internal fun FoldingRange.toHaumea(): FoldRange = FoldRange(
    startLine = startLine.toInt(),
    endLine = endLine.toInt(),
    kind = when (kind) {
        FoldingRangeKind.Comment -> FoldKind.Comment
        FoldingRangeKind.Imports -> FoldKind.Imports
        else -> FoldKind.Region
    },
    collapsedText = collapsedText ?: "...",
)

internal fun CodeAction.toHaumea(): HaumeaCodeAction = HaumeaCodeAction(
    title = title,
    kind = kind?.toString(),
    isPreferred = isPreferred == true,
    data = this,
)

internal fun CodeLens.toHaumea(): HaumeaCodeLens? {
    (val title, val command) = command ?: return null
    val label = title.takeIf { it.isNotBlank() } ?: return null
    return HaumeaCodeLens(
        line = range.start.line.toInt(),
        title = label,
        command = command,
        data = this,
    )
}

internal fun ColorInformation.toHaumea(): HaumeaDocumentColor = HaumeaDocumentColor(
    range = range.toHaumea(),
    color = Color(
        red = color.red.coerceIn(0f, 1f),
        green = color.green.coerceIn(0f, 1f),
        blue = color.blue.coerceIn(0f, 1f),
        alpha = color.alpha.coerceIn(0f, 1f),
    ),
)

internal fun SignatureHelp.toHaumea(): HaumeaSignatureHelp? {
    if (signatures.isEmpty()) return null
    val activeSigIndex = activeSignature?.toInt()?.coerceIn(0, signatures.lastIndex) ?: 0
    val activeParam = signatures[activeSigIndex].activeParameter?.toInt()
        ?: activeParameter?.toInt()
        ?: 0
    val mapped = signatures.map { sig ->
        val docText = when (val d = sig.documentation) {
            is OneOf.Left -> d.value
            is OneOf.Right -> d.value.value
            null -> null
        }
        val params = sig.parameters.orEmpty().map { param ->
            val paramDoc = when (val d = param.documentation) {
                is OneOf.Left -> d.value
                is OneOf.Right -> d.value.value
                null -> null
            }
            when (val lbl = param.label) {
                is OneOf.Left -> HaumeaSignatureParameter(
                    label = lbl.value,
                    documentation = paramDoc,
                )

                is OneOf.Right -> {
                    val start = lbl.value.start.coerceIn(0, sig.label.length)
                    val end = lbl.value.end.coerceIn(start, sig.label.length)
                    HaumeaSignatureParameter(
                        label = sig.label.substring(start, end),
                        documentation = paramDoc,
                        labelRange = start..<end,
                    )
                }
            }
        }
        HaumeaSignatureInfo(
            label = sig.label,
            parameters = params,
            documentation = docText,
        )
    }
    return HaumeaSignatureHelp(
        signatures = mapped,
        activeSignature = activeSigIndex,
        activeParameter = activeParam.coerceAtLeast(0),
    )
}

internal fun LinkedEditingRanges.toHaumea(): HaumeaLinkedEditingRanges? {
    if (ranges.isEmpty()) return null
    return HaumeaLinkedEditingRanges(
        ranges = ranges.map { it.toHaumea() },
        wordPattern = wordPattern,
    )
}

internal fun InlineCompletionItem.toHaumea(line: Int, column: Int): HaumeaInlineCompletion? {
    val text = when (val t = insertText) {
        is OneOf.Left -> t.value
        is OneOf.Right -> t.value.value
    }
    if (text.isEmpty()) return null
    return HaumeaInlineCompletion(
        text = text,
        line = line,
        column = column,
        replaceRange = range?.toHaumea(),
        data = this,
    )
}

internal fun decodeSemanticTokens(
    data: List<UInt>,
    legend: SemanticTokensLegend,
): List<HaumeaSemanticToken> {
    if (data.size < 5) return emptyList()
    val result = ArrayList<HaumeaSemanticToken>(data.size / 5)
    var line = 0
    var col = 0
    var idx = 0
    while (idx + 4 < data.size) {
        val deltaLine = data[idx].toInt()
        val deltaStart = data[idx + 1].toInt()
        val length = data[idx + 2].toInt()
        val typeIdx = data[idx + 3].toInt()
        idx += 5

        if (deltaLine > 0) {
            line += deltaLine
            col = deltaStart
        } else {
            col += deltaStart
        }
        if (length <= 0) continue

        val tokenType = legend.tokenTypes.getOrNull(typeIdx) ?: continue
        val styleId = tokenType.toHaumeaStyleId() ?: continue
        result.add(
            HaumeaSemanticToken(
                line = line,
                startColumn = col,
                endColumn = col + length,
                styleId = styleId,
            ),
        )
    }
    return result
}

private fun String.toHaumeaStyleId(): StyleId? = when (this) {
    "namespace", "module" -> StyleId.Namespace
    "type", "class", "enum", "interface", "struct", "typeParameter" -> StyleId.Type
    "parameter", "variable" -> StyleId.Variable
    "property", "field" -> StyleId.Property
    "enumMember", "constant" -> StyleId.Constant
    "function", "method", "macro", "event" -> StyleId.Function
    "keyword", "modifier" -> StyleId.Keyword
    "comment" -> StyleId.Comment
    "string", "regexp" -> StyleId.String
    "number" -> StyleId.Number
    "operator" -> StyleId.Operator
    "decorator" -> StyleId.Attribute
    else -> null
}

internal fun extractLocations(
    result: OneOf<List<Location>, List<LocationLink>>?,
): List<LspLocation> = when (result) {
    is OneOf.Left -> result.value.map { loc ->
        LspLocation(
            uri = loc.uri,
            line = loc.range.start.line.toInt(),
            column = loc.range.start.character.toInt(),
        )
    }

    is OneOf.Right -> result.value.map { link ->
        val target = link.targetSelectionRange
        LspLocation(
            uri = link.targetUri,
            line = target.start.line.toInt(),
            column = target.start.character.toInt(),
        )
    }

    null -> emptyList()
}

@Suppress("DEPRECATION")
internal fun flattenDocumentSymbols(
    result: OneOf<List<DocumentSymbol>, List<SymbolInformation>>?,
): List<LspSymbolItem> = when (result) {
    is OneOf.Left -> {
        val out = ArrayList<LspSymbolItem>()
        fun visit(symbol: DocumentSymbol, depth: Int) {
            out.add(
                LspSymbolItem(
                    name = symbol.name,
                    detail = symbol.detail,
                    kindName = symbol.kind.displayName(),
                    depth = depth,
                    line = symbol.selectionRange.start.line.toInt(),
                    column = symbol.selectionRange.start.character.toInt(),
                ),
            )
            symbol.children?.forEach { child -> visit(child, depth + 1) }
        }
        result.value.forEach { visit(it, 0) }
        out
    }

    is OneOf.Right -> result.value.map { info ->
        LspSymbolItem(
            name = info.name,
            detail = info.containerName,
            kindName = info.kind.displayName(),
            depth = 0,
            line = info.location.range.start.line.toInt(),
            column = info.location.range.start.character.toInt(),
        )
    }

    null -> emptyList()
}

private fun SymbolKind.displayName(): String = when (this) {
    SymbolKind.File -> "File"
    SymbolKind.Module -> "Module"
    SymbolKind.Namespace -> "Namespace"
    SymbolKind.Package -> "Package"
    SymbolKind.Class -> "Class"
    SymbolKind.Method -> "Method"
    SymbolKind.Property -> "Property"
    SymbolKind.Field -> "Field"
    SymbolKind.Constructor -> "Constructor"
    SymbolKind.Enum -> "Enum"
    SymbolKind.Interface -> "Interface"
    SymbolKind.Function -> "Function"
    SymbolKind.Variable -> "Variable"
    SymbolKind.Constant -> "Constant"
    SymbolKind.EnumMember -> "Enum Member"
    SymbolKind.Struct -> "Struct"
    SymbolKind.Object -> "Object"
    SymbolKind.TypeParameter -> "Type Param"
    else -> "Symbol"
}

internal fun extractIdentifierPrefix(text: String, line: Int, column: Int): String {
    if (text.isEmpty() || line < 0 || column <= 0) return ""
    var lineStart = 0
    var currentLine = 0
    while (currentLine < line && lineStart < text.length) {
        val nextBreak = text.indexOf('\n', lineStart)
        if (nextBreak < 0) return ""
        lineStart = nextBreak + 1
        currentLine++
    }
    val cursorOffset = (lineStart + column).coerceIn(lineStart, text.length)
    var start = cursorOffset
    while (start > lineStart && text[start - 1].isLspIdentifierChar()) {
        start--
    }
    return text.substring(start, cursorOffset)
}

private fun Char.isLspIdentifierChar(): Boolean =
    isLetterOrDigit() || this == '_' || this == '$'

internal fun rankLspCompletions(
    items: List<CompletionItem>,
    prefix: String,
): List<CompletionItem> {
    if (items.isEmpty()) return emptyList()

    if (prefix.isEmpty()) {
        return items.sortedWith(
            compareBy<CompletionItem>(
                { if (it.preselect == true) 0 else 1 },
                { (it.sortText ?: it.label) },
                { it.label.lowercase() },
            ),
        )
    }

    val queryLower = prefix.lowercase()

    data class Ranked(
        val item: CompletionItem,
        val tier: Int,
        val exactCase: Int,
        val sortKey: String,
        val length: Int,
    )

    val ranked = ArrayList<Ranked>(items.size)
    for (item in items) {
        val primary = item.filterText?.takeIf { it.isNotEmpty() } ?: item.label
        val label = item.label
        val primaryLower = primary.lowercase()
        val labelLower = label.lowercase()

        val tier = when {
            primaryLower.startsWith(queryLower) || labelLower.startsWith(queryLower) -> 0
            primaryLower.contains(queryLower) || labelLower.contains(queryLower) -> 1
            isSubsequence(queryLower, primaryLower) || isSubsequence(queryLower, labelLower) -> 2
            else -> -1
        }
        if (tier < 0) continue

        val exactCase = if (primary.startsWith(prefix) || label.startsWith(prefix)) 0 else 1
        ranked.add(
            Ranked(
                item = item,
                tier = tier,
                exactCase = exactCase,
                sortKey = item.sortText ?: item.label,
                length = label.length,
            ),
        )
    }

    ranked.sortWith(
        compareBy<Ranked>(
            { it.tier },
            { if (it.item.preselect == true) 0 else 1 },
            { it.exactCase },
            { it.sortKey },
            { it.length },
        ),
    )
    return ranked.map { it.item }
}

private fun isSubsequence(needle: String, haystack: String): Boolean {
    var ni = 0
    for (hi in haystack.indices) {
        if (haystack[hi] == needle[ni]) {
            ni++
            if (ni == needle.length) return true
        }
    }
    return ni == needle.length
}
