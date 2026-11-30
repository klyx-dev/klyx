package com.klyx.lsp

import com.klyx.runtime.workspace.DocumentId
import io.github.lumkit.sweeteditor.EditorCursorRect
import io.github.lumkit.sweeteditor.CompletionItem as SweetCompletionItem

data class LspCompletionItemUi(
    val label: String,
    val detail: String? = null,
    val labelDetail: String? = null,
    val labelDescription: String? = null,
    val documentation: String? = null,
    val kind: CompletionItemKind? = null,
    val isDeprecated: Boolean = false,
    val isSnippet: Boolean = false,
    val rawItem: CompletionItem,
    val sweetItem: SweetCompletionItem,
    val line: Int = 0,
    val prefixStart: Int? = null,
    val prefixEnd: Int? = null,
) {
    val hasDocs: Boolean
        get() = !documentation.isNullOrBlank() || rawItem.documentation != null
}

data class CompletionUiState(
    val documentId: DocumentId,
    val items: List<LspCompletionItemUi>,
    val selectedIndex: Int = 0,
    val anchor: EditorCursorRect?,
)

internal fun scoreCompletion(item: CompletionItem, prefix: String): Int {
    if (prefix.isEmpty()) return 0
    val label = item.label
    val filterText = item.filterText ?: label

    if (label.equals(prefix, ignoreCase = false)) return 0
    if (label.equals(prefix, ignoreCase = true)) return 1

    if (label.startsWith(prefix, ignoreCase = false)) return 2
    if (label.startsWith(prefix, ignoreCase = true)) return 3
    if (filterText.startsWith(prefix, ignoreCase = false)) return 4
    if (filterText.startsWith(prefix, ignoreCase = true)) return 5

    val boundaryIndex = label.indexOf(prefix, ignoreCase = true)
    if (boundaryIndex > 0) {
        val prevChar = label[boundaryIndex - 1]
        if (prevChar == '_' || prevChar == '$' || prevChar == ':') return 6
        if (label[boundaryIndex].isUpperCase() && prevChar.isLowerCase()) return 6
    }

    if (label.contains(prefix, ignoreCase = false)) return 7
    if (label.contains(prefix, ignoreCase = true)) return 8
    if (filterText.contains(prefix, ignoreCase = true)) return 9

    return 10
}
