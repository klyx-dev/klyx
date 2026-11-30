package com.klyx.ui.workspace

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klyx.editor.CompletionPopupPositionProvider
import com.klyx.lsp.EditorLsp
import com.klyx.lsp.applyCompletion
import com.klyx.runtime.workspace.DocumentId
import io.github.lumkit.sweeteditor.SweetEditorController
import org.koin.compose.koinInject

@Composable
internal fun EditorLanguagePopups(
    documentId: DocumentId,
    controller: SweetEditorController,
    readOnly: Boolean,
) {
    val lsp = koinInject<EditorLsp>()

    val completion by lsp.activeCompletion.collectAsStateWithLifecycle()
    val hover by lsp.activeHover.collectAsStateWithLifecycle()

    var scrollVersion by remember(controller) {
        mutableIntStateOf(0)
    }

    DisposableEffect(controller, documentId) {
        val stopScroll = controller.onScrollChanged {
            scrollVersion++

            if (lsp.activeCompletion.value?.documentId == documentId) {
                lsp.dismissCompletionPopup()
            }
        }

        onDispose {
            stopScroll()

            if (lsp.activeCompletion.value?.documentId == documentId) {
                lsp.dismissCompletionPopup()
            }

            if (lsp.activeHover.value?.documentId == documentId) {
                lsp.dismissHover()
            }
        }
    }

    val margin = with(LocalDensity.current) { 4.dp.roundToPx() }

    val suggestions = completion?.takeIf {
        !readOnly && it.documentId == documentId
    }

    val completionAnchor = suggestions?.anchor

    if (
        suggestions != null &&
        completionAnchor != null &&
        suggestions.items.isNotEmpty()
    ) {
        Popup(
            popupPositionProvider = remember(completionAnchor, margin) {
                CompletionPopupPositionProvider(
                    anchor = completionAnchor,
                    marginPx = margin,
                )
            },
            onDismissRequest = lsp::dismissCompletionPopup,
            properties = PopupProperties(
                focusable = false,
            ),
        ) {
            CompletionList(
                items = suggestions.items,
                label = { it.label },
                leadingContent = { item ->
                    CompletionKindIcon(
                        symbol = when (item.kind?.name) {
                            "Function" -> "f"
                            "Method" -> "m"
                            "Class" -> "C"
                            "Interface" -> "I"
                            "Variable" -> "v"
                            "Property" -> "p"
                            "Enum" -> "E"
                            "Keyword" -> "k"
                            "Snippet" -> "S"
                            "Field" -> "F"
                            "Constant" -> "c"
                            "Module" -> "M"
                            else -> "·"
                        },
                        color = when (item.kind?.name) {
                            "Function", "Method" -> Color(0xFFBD93F9)
                            "Class", "Enum" -> Color(0xFFE5B567)
                            "Interface" -> Color(0xFF89C6A3)
                            "Variable", "Property" -> Color(0xFF82AAFF)
                            "Keyword" -> Color(0xFFF0A0B8)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                },
                onSelect = {
                    lsp.applyCompletion(it, controller)
                },
            )
        }

        return
    }

    val info = hover?.takeIf {
        it.documentId == documentId
    } ?: return

    val hoverAnchor = remember(controller, info, scrollVersion) {
        controller.getPositionRect(
            info.line,
            info.column,
        )
    } ?: return
    val hoverMargin = with(LocalDensity.current) { 12.dp.roundToPx() }

    Popup(
        popupPositionProvider = remember(hoverAnchor, hoverMargin) {
            CompletionPopupPositionProvider(
                anchor = hoverAnchor,
                marginPx = hoverMargin,
            )
        },
        onDismissRequest = lsp::dismissHover,
        properties = PopupProperties(focusable = false),
    ) {
        HoverDocumentation(
            hover = info,
            onDismiss = lsp::dismissHover,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}
