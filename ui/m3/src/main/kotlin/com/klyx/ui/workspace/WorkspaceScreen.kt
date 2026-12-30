@file:OptIn(ExperimentalMaterial3Api::class)

package com.klyx.ui.workspace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.Undo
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klyx.core.resources.FontOption
import com.klyx.core.resources.Strings
import com.klyx.platform.Platform
import com.klyx.platform.currentPlatform
import com.klyx.ui.Menu
import com.klyx.ui.icons.DockToRight
import com.klyx.ui.icons.M3Icons
import com.klyx.ui.navigation.LocalNavigator
import com.klyx.ui.navigation.Settings
import com.klyx.web.PreviewAction
import com.klyx.web.isWebFile
import com.klyx.web.rememberWebPreview
import com.klyx.web.webPreviewGestures
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun WorkspaceScreen() {
    val vm = koinViewModel<WorkspaceViewModel>()
    val previewWebsite = rememberWebPreview()
    val navigator = LocalNavigator.current
    val focusManager = LocalFocusManager.current
    val settingsOpen = navigator.backStack.lastOrNull() == Settings

    val settings by vm.settings.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val editorFontFamily = FontOption.fromId(settings.fontName).family()
    val state by vm.editorState.collectAsStateWithLifecycle()
    val error by vm.editorError.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val activeDocument = state.documents.firstOrNull { it.id == state.selectedId }

    val readOnly = activeDocument?.let(vm::isReadOnly) == true
    var panel by remember(state.selectedId) { mutableStateOf<WorkspaceShortcut?>(null) }

    fun available(command: WorkspaceShortcut) = command.available(activeDocument != null, readOnly) &&
            (command != WorkspaceShortcut.PreviewWebsite || activeDocument?.isWebFile == true)

    fun execute(command: WorkspaceShortcut) {
        if (!available(command)) return
        panel = null
        val editor = activeDocument?.let { vm.activeEditor(it.id) }
        when (command) {
            WorkspaceShortcut.Palette, WorkspaceShortcut.Find,
            WorkspaceShortcut.Replace, WorkspaceShortcut.GoToLine -> panel = command

            WorkspaceShortcut.PreviewWebsite -> activeDocument?.let { previewWebsite(it, PreviewAction.Run) }
            WorkspaceShortcut.OpenFile -> vm.openFilePicker()
            WorkspaceShortcut.OpenProject -> vm.openProjectPicker()
            WorkspaceShortcut.Settings -> {
                focusManager.clearFocus()
                navigator.navigate(Settings)
            }

            WorkspaceShortcut.Next, WorkspaceShortcut.Previous -> {
                val tabs = state.visibleDocuments
                val index = tabs.indexOfFirst { it.id == state.selectedId }
                val step = if (command == WorkspaceShortcut.Next) 1 else -1
                if (index >= 0) vm.selectDocument(tabs[(index + step).mod(tabs.size)].id)
            }

            WorkspaceShortcut.TogglePin -> activeDocument?.let {
                if (it.id in state.pinned) vm.unpinDocument(it.id) else vm.pinDocument(it.id)
            }

            WorkspaceShortcut.CloseTab -> activeDocument?.let { vm.closeDocument(it.id) }
            WorkspaceShortcut.ToggleWrap -> vm.toggleWordWrap()
            WorkspaceShortcut.MoveUp -> editor?.moveLineUp()
            WorkspaceShortcut.MoveDown -> editor?.moveLineDown()
            WorkspaceShortcut.CopyUp -> editor?.copyLineUp()
            WorkspaceShortcut.CopyDown -> editor?.copyLineDown()
            WorkspaceShortcut.DeleteLine -> editor?.deleteLine()
            WorkspaceShortcut.InsertAbove -> editor?.insertLineAbove()
            WorkspaceShortcut.InsertBelow -> editor?.insertLineBelow()
            WorkspaceShortcut.FoldAll -> editor?.foldAll()
            WorkspaceShortcut.UnfoldAll -> editor?.unfoldAll()
            WorkspaceShortcut.Save -> vm.saveActive()
            WorkspaceShortcut.SaveAll -> vm.saveAll()
            WorkspaceShortcut.Format -> vm.formatDocument()
            WorkspaceShortcut.ShowDocumentation -> vm.showHoverDocumentation()
            WorkspaceShortcut.RestartServer -> vm.restartLanguageServer()
        }
    }

    if (panel == WorkspaceShortcut.Palette) {
        CommandPalette(
            commands = WorkspaceShortcut.entries.filter { it != WorkspaceShortcut.Palette && available(it) },
            bindings = settings.keybindings,
            onSelect = ::execute,
            onDismiss = { panel = null },
        )
    }

    FileTreeDrawer(drawerState = drawerState, onOpenFile = vm::openFile) {
        val haptics = LocalHapticFeedback.current
        val scope = rememberCoroutineScope()

        Scaffold(
            modifier = Modifier.fillMaxSize().imePadding(),
            bottomBar = {
                WorkspaceStatusBar(
                    document = activeDocument,
                    readOnly = readOnly,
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
                        if (activeDocument?.isWebFile == true) {
                            RunWebsiteButton { action ->
                                panel = null
                                previewWebsite(activeDocument, action)
                            }
                        }
                        if (settings.showUndoRedoButtons) {
                            val editable = activeDocument != null && !readOnly
                            IconButton(onClick = vm::undo, enabled = editable && canUndo) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, "Undo")
                            }
                            IconButton(onClick = vm::redo, enabled = editable && canRedo) {
                                Icon(Icons.AutoMirrored.Outlined.Redo, "Redo")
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
                            canFormat = available(WorkspaceShortcut.Format),
                            execute = ::execute,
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
                        if (panel != null && shortcut.edits && shortcut != WorkspaceShortcut.Replace) {
                            return@onPreviewKeyEvent false
                        }
                        if (settingsOpen || !available(shortcut)) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown) execute(shortcut)
                        true
                    },
            ) { document, selected ->
                val readOnly = remember(document) { vm.isReadOnly(document) }
                DocumentEditor(
                    fontFamily = editorFontFamily,
                    panel = panel.takeIf { selected },
                    dismissPanel = { panel = null },
                    preferences = settings.editor,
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
private fun RunWebsiteButton(onPreview: (PreviewAction) -> Unit) {
    if (currentPlatform != Platform.ANDROID) {
        IconButton(onClick = { onPreview(PreviewAction.Run) }) {
            Icon(Icons.Outlined.PlayArrow, "Preview website")
        }
        return
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .webPreviewGestures(onPreview),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.PlayArrow, "Run with Eruda")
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
    canFormat: Boolean,
    execute: (WorkspaceShortcut) -> Unit,
) {
    Menu(
        expanded = show,
        onDismissRequest = onDismissRequest,
    ) {
        group {
            item(
                "Command Palette…",
                shortcut = WorkspaceShortcut.Palette.menuLabel(shortcuts),
                onClick = { execute(WorkspaceShortcut.Palette) },
            )
            submenu("Open", icon = Icons.Outlined.FolderOpen) {
                group {
                    item("Project…", onClick = { execute(WorkspaceShortcut.OpenProject) })
                    item("File…", onClick = { execute(WorkspaceShortcut.OpenFile) })
                }
            }

            item(
                "Save",
                icon = Icons.Outlined.Save,
                shortcut = WorkspaceShortcut.Save.menuLabel(shortcuts),
                enabled = canSave,
                onClick = { execute(WorkspaceShortcut.Save) },
            )

            item(
                "Save All",
                icon = Icons.Outlined.SaveAs,
                shortcut = WorkspaceShortcut.SaveAll.menuLabel(shortcuts),
                enabled = canSaveAll,
                onClick = { execute(WorkspaceShortcut.SaveAll) },
            )
        }

        group {
            item(
                "Format Document",
                icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                shortcut = WorkspaceShortcut.Format.menuLabel(shortcuts),
                enabled = canFormat,
                onClick = { execute(WorkspaceShortcut.Format) },
            )

            submenu(
                "Language Server",
                icon = Icons.Outlined.Dns,
                enabled = hasActiveDocument,
            ) {
                group {
                    item(
                        "Show Documentation",
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        shortcut = WorkspaceShortcut.ShowDocumentation.menuLabel(shortcuts),
                        onClick = { execute(WorkspaceShortcut.ShowDocumentation) },
                    )

                    item(
                        "Restart Server",
                        icon = Icons.Outlined.Refresh,
                        shortcut = WorkspaceShortcut.RestartServer.menuLabel(shortcuts),
                        onClick = { execute(WorkspaceShortcut.RestartServer) },
                    )
                }
            }
        }

        group {
            item("Settings", Icons.Outlined.Settings) { execute(WorkspaceShortcut.Settings) }
        }
    }
}

internal fun WorkspaceShortcut.menuLabel(overrides: Map<String, String>): String? =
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
