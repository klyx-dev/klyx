package com.klyx.ui.workspace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import com.klyx.core.Disposable
import com.klyx.core.resources.FontOption
import com.klyx.editor.EditorStack
import com.klyx.lsp.LspDocumentUtils
import com.klyx.runtime.settings.EditorPreferences
import com.klyx.runtime.workspace.Document
import com.klyx.runtime.workspace.DocumentId
import com.klyx.ui.Menu
import com.klyx.ui.workspace.tab.EditorTab
import com.klyx.ui.workspace.tab.EditorTabBar
import io.github.lumkit.sweeteditor.EditorTheme
import io.github.lumkit.sweeteditor.SweetEditor
import io.github.lumkit.sweeteditor.SweetEditorController

@Composable
internal fun WorkspaceEditor(
    state: WorkspaceEditorState,
    onSelect: (DocumentId) -> Unit,
    onClose: (DocumentId) -> Unit,
    onPin: (DocumentId) -> Unit,
    onUnpin: (DocumentId) -> Unit,
    onKeepOpen: (DocumentId) -> Unit,
    modifier: Modifier = Modifier,
    editor: @Composable (Document, Boolean) -> Unit,
) {
    val visibleDocuments = state.visibleDocuments

    Column(modifier = modifier) {
        if (visibleDocuments.isNotEmpty()) EditorTabBar(
            tabs = visibleDocuments.map { document ->
                EditorTab(
                    id = document.id,
                    title = document.name,
                    isDirty = document.id in state.dirty,
                    isPinned = document.id in state.pinned,
                    isPreview = document.id in state.previews,
                )
            },
            activeTabId = state.selectedId,
            onTabClick = { onSelect(it.id) },
            onTabDoubleClick = { onKeepOpen(it.id) },
            onTabClose = { onClose(it.id) },
            key = { it.id.value },
            modifier = Modifier.fillMaxWidth(),
            contextMenu = { tab, expanded, dismiss ->
                Menu(expanded, dismiss) {
                    group {
                        if (tab.isPinned) {
                            item("Unpin Tab") { onUnpin(tab.id) }
                        } else {
                            item("Pin Tab") { onPin(tab.id) }
                        }
                        if (tab.isPreview) {
                            item("Keep Open") { onKeepOpen(tab.id) }
                        }
                    }

                    group {
                        item("Close") { onClose(tab.id) }

                        item("Close Others") {
                            visibleDocuments
                                .filter { it.id != tab.id }
                                .forEach { onClose(it.id) }
                        }

                        item("Close All") {
                            visibleDocuments.forEach { onClose(it.id) }
                        }
                    }
                }
            },
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            EditorStack(
                selectedId = state.selectedId,
                documents = state.documents,
                modifier = Modifier.fillMaxSize(),
                editor = editor
            )

            if (state.selectedId == null) {
                Text("Open a file to start editing", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
internal fun DocumentEditor(
    document: Document,
    selected: Boolean,
    readOnly: Boolean,
    load: suspend (Document, SweetEditorController, () -> Unit) -> Unit,
    bind: (Document, SweetEditorController) -> Disposable,
    activate: (Document, SweetEditorController) -> Disposable,
    panel: WorkspaceShortcut? = null,
    dismissPanel: () -> Unit = {},
    preferences: EditorPreferences = EditorPreferences(),
    fontFamily: FontFamily = FontOption.Default.family(),
    editorPopups: @Composable (SweetEditorController) -> Unit = {},
) {
    val controller = remember(document.id) { SweetEditorController() }
    val focus = remember { FocusRequester() }
    var loaded by remember(controller) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val theme = remember(colors, fontFamily) {
        EditorTheme(
            fontFamily = fontFamily,
            backgroundColor = colors.surface.toArgb(),
            textColor = colors.onSurface.toArgb(),
            cursorColor = colors.primary.toArgb(),
            lineNumberColor = colors.onSurfaceVariant.toArgb(),
            currentLineNumberColor = colors.primary.toArgb(),
            currentLineColor = colors.surfaceContainer.toArgb(),
            selectionColor = colors.primary.copy(alpha = 0.3f).toArgb(),
        )
    }

    LaunchedEffect(controller) {
        load(document, controller) { loaded = true }
    }

    if (loaded) {
        val descriptor = remember(document) { LspDocumentUtils.highlightDescriptor(document) }
        DocumentHighlighting(controller, descriptor, dark = colors.surface.luminance() < 0.5f)
        DisposableEffect(controller) {
            val binding = bind(document, controller)
            onDispose(binding::dispose)
        }
        if (selected) {
            DisposableEffect(controller) {
                val binding = activate(document, controller)
                onDispose(binding::dispose)
            }
            LaunchedEffect(controller, panel) { if (panel == null) focus.requestFocus() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (loaded && selected) {
            when (panel) {
                WorkspaceShortcut.Find, WorkspaceShortcut.Replace -> {
                    FindBar(
                        editor = controller,
                        replace = panel == WorkspaceShortcut.Replace,
                        readOnly = readOnly,
                        onDismiss = dismissPanel
                    )
                }
                WorkspaceShortcut.GoToLine -> GoToLineDialog(controller, dismissPanel)
                else -> Unit
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            SweetEditor(
                controller = controller,
                modifier = Modifier.fillMaxSize().focusRequester(focus),
                settings = preferences.toEditorSettings(readOnly = !selected || !loaded || readOnly),
                theme = theme,
            )

            if (selected && loaded) {
                editorPopups(controller)
            }
        }
    }
}
