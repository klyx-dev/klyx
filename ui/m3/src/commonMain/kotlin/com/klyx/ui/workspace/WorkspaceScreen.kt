@file:OptIn(ExperimentalMaterial3Api::class)

package com.klyx.ui.workspace

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klyx.core.resources.Strings
import com.klyx.resources.more
import com.klyx.ui.Menu
import com.klyx.ui.icons.DockToRight
import com.klyx.ui.icons.M3Icons
import com.klyx.ui.navigation.LocalNavigator
import com.klyx.ui.navigation.Settings
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun WorkspaceScreen() {
    val vm = koinViewModel<WorkspaceViewModel>()
    val navigator = LocalNavigator.current
    val settingsOpen = navigator.backStack.lastOrNull() == Settings

    val editorFont by vm.editorFont.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val editorFontFamily = editorFont.family()
    val state by vm.editorState.collectAsStateWithLifecycle()
    val error by vm.editorError.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val activeDocument = state.documents.firstOrNull { it.id == state.selectedId }

    FileTreeDrawer(drawerState = drawerState, onOpenFile = vm::openFile) {
        val haptics = LocalHapticFeedback.current
        val scope = rememberCoroutineScope()

        Scaffold(
            modifier = Modifier.fillMaxSize().imePadding(),
            bottomBar = {
                WorkspaceStatusBar(
                    document = activeDocument,
                    readOnly = activeDocument?.let(vm::isReadOnly) == true,
                )
            },
            topBar = {
                TopAppBar(
                    title = { },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                                scope.launch { drawerState.toggle() }
                            }
                        ) {
                            Icon(
                                imageVector = M3Icons.DockToRight,
                                contentDescription = "toggle file explorer"
                            )
                        }
                    },
                    actions = {
                        if (settings.showUndoRedoButtons) {
                            val editable = activeDocument?.let { !vm.isReadOnly(it) } == true
                            IconButton(onClick = vm::undo, enabled = editable && canUndo) {
                                Icon(Icons.Outlined.Undo, "Undo")
                            }
                            IconButton(onClick = vm::redo, enabled = editable && canRedo) {
                                Icon(Icons.Outlined.Redo, "Redo")
                            }
                        }
                        var showMore by remember { mutableStateOf(false) }
                        ShowMoreButton(onClick = { showMore = !showMore })

                        MoreOptions(
                            show = showMore,
                            onDismissRequest = { showMore = false },
                            canSave = state.selectedId in state.dirty,
                            canSaveAll = state.dirty.isNotEmpty(),
                            hasActiveDocument = state.selectedId != null,
                            shortcuts = settings.keybindings,
                            onOpenProject = vm::openProjectPicker,
                            onOpenFile = vm::openFilePicker,
                            onSave = vm::saveActive,
                            onSaveAll = vm::saveAll,
                            onFormat = vm::formatDocument,
                            onRestartLanguageServer = vm::restartLanguageServer,
                            onShowHoverDocumentation = vm::showHoverDocumentation,
                        )
                    }
                )
            }
        ) { innerPadding ->
            WorkspaceEditor(
                state = state,
                onSelect = vm::selectDocument,
                onClose = vm::closeDocument,
                onPin = vm::pinDocument,
                onUnpin = vm::unpinDocument,
                onKeepOpen = vm::promotePreviewDocument,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .onPreviewKeyEvent { event ->
                        val shortcut = event.workspaceShortcut(settings.keybindings) ?: return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown) {
                            when (shortcut) {
                                WorkspaceShortcut.Save -> if (activeDocument != null) vm.saveActive()
                                WorkspaceShortcut.SaveAll -> vm.saveAll()
                                WorkspaceShortcut.Format -> if (activeDocument != null) vm.formatDocument()
                                WorkspaceShortcut.ShowDocumentation -> if (activeDocument != null) vm.showHoverDocumentation()
                                WorkspaceShortcut.RestartServer -> if (activeDocument != null) vm.restartLanguageServer()
                            }
                        }
                        true
                    },
            ) { document, selected ->
                val readOnly = remember(document) { vm.isReadOnly(document) }
                DocumentEditor(
                    fontFamily = editorFontFamily,
                    document = document,
                    selected = selected,
                    readOnly = readOnly,
                    load = vm::load,
                    bind = vm::bind,
                    activate = vm::activate,
                ) { controller ->
                    if (!settingsOpen) {
                        EditorLanguagePopups(document.id, controller, readOnly)
                    }
                }
            }
        }
    }

    TermuxPermissionDialog()

    if (error != null) {
        AlertDialog(
            onDismissRequest = vm::dismissError,
            title = { Text("Editor error") },
            text = { Text(error.orEmpty()) },
            confirmButton = { TextButton(onClick = vm::dismissError) { Text("OK") } },
        )
    } else if (state.closing.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = vm::cancelClose,
            title = { Text("Save changes?") },
            text = { Text(state.closing.joinToString()) },
            confirmButton = { TextButton(onClick = { vm.resolveClose(false) }) { Text("Save") } },
            dismissButton = {
                Row {
                    TextButton(onClick = vm::cancelClose) { Text("Cancel") }
                    TextButton(onClick = { vm.resolveClose(true) }) { Text("Discard") }
                }
            },
        )
    }
}

@Composable
private fun MoreOptions(
    show: Boolean,
    onDismissRequest: () -> Unit,
    canSave: Boolean,
    canSaveAll: Boolean,
    hasActiveDocument: Boolean,
    shortcuts: Map<String, String>,
    onOpenProject: () -> Unit,
    onOpenFile: () -> Unit,
    onSave: () -> Unit,
    onSaveAll: () -> Unit,
    onFormat: () -> Unit,
    onRestartLanguageServer: () -> Unit,
    onShowHoverDocumentation: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val focusManager = LocalFocusManager.current

    Menu(
        expanded = show,
        onDismissRequest = onDismissRequest,
    ) {
        group {
            submenu("Open", icon = Icons.Outlined.FolderOpen) {
                group {
                    item("Project…", onClick = onOpenProject)
                    item("File…", onClick = onOpenFile)
                }
            }

            item(
                "Save",
                icon = Icons.Outlined.Save,
                shortcut = WorkspaceShortcut.Save.menuLabel(shortcuts),
                enabled = canSave,
                onClick = onSave,
            )

            item(
                "Save All",
                icon = Icons.Outlined.SaveAs,
                shortcut = WorkspaceShortcut.SaveAll.menuLabel(shortcuts),
                enabled = canSaveAll,
                onClick = onSaveAll,
            )
        }

        group {
            item(
                "Format Document",
                icon = Icons.Outlined.FormatAlignLeft,
                shortcut = WorkspaceShortcut.Format.menuLabel(shortcuts),
                enabled = hasActiveDocument,
                onClick = onFormat,
            )

            submenu(
                "Language Server",
                icon = Icons.Outlined.Dns,
                enabled = hasActiveDocument,
            ) {
                group {
                    item(
                        "Show Documentation",
                        icon = Icons.Outlined.MenuBook,
                        shortcut = WorkspaceShortcut.ShowDocumentation.menuLabel(shortcuts),
                        onClick = onShowHoverDocumentation,
                    )

                    item(
                        "Restart Server",
                        icon = Icons.Outlined.Refresh,
                        shortcut = WorkspaceShortcut.RestartServer.menuLabel(shortcuts),
                        onClick = onRestartLanguageServer,
                    )
                }
            }
        }

        group {
            item("Settings", Icons.Outlined.Settings) {
                focusManager.clearFocus()
                navigator.navigate(Settings)
            }

            item("Send Feedback", Icons.Outlined.Feedback, enabled = false) {}
        }
    }
}

private fun WorkspaceShortcut.menuLabel(overrides: Map<String, String>): String? =
    binding(overrides).takeIf { it.isNotEmpty() }?.split('+')?.joinToString("+") { part ->
        part.replaceFirstChar { it.uppercase() }
    }

@Composable
private fun ShowMoreButton(onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val iconDescription = stringResource(Strings.more)

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Start),
        tooltip = {
            PlainTooltip(
                Modifier.semantics {
                    liveRegion = LiveRegionMode.Assertive
                    paneTitle = iconDescription
                }
            ) {
                Text(iconDescription)
            }
        },
        state = rememberTooltipState(),
    ) {
        IconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick()
            }
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = iconDescription)
        }
    }
}

private suspend fun DrawerState.toggle() {
    if (isOpen) close() else open()
}
