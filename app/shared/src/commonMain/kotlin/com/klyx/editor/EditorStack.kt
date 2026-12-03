package com.klyx.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import com.klyx.runtime.workspace.Document
import com.klyx.runtime.workspace.DocumentId

/**
 * Keeps each open editor composed and measured, placing only the selected document.
 */
@Composable
fun EditorStack(
    selectedId: DocumentId?,
    documents: List<Document>,
    modifier: Modifier = Modifier,
    editor: @Composable (Document, Boolean) -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            documents.forEach { document ->
                key(document.id) {
                    editor(document, selectedId == document.id)
                }
            }
        },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints) }
        layout(width = constraints.maxWidth, height = constraints.maxHeight) {
            placeables.forEachIndexed { index, placeable ->
                val document = documents[index]
                if (document.id == selectedId) {
                    placeable.place(0, 0)
                }
            }
        }
    }
}
