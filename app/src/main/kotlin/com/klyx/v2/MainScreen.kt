package com.klyx.v2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.itsvks.haumea.editor.CodeEditor
import com.itsvks.haumea.editor.FindReplaceBar
import com.itsvks.haumea.editor.overlay.EditorPopups
import com.itsvks.haumea.text.LineEnding
import com.klyx.core.App
import com.klyx.core.action.LocalActions
import com.klyx.core.io.FilePickers
import com.klyx.core.io.FileRef
import com.klyx.core.io.path
import com.klyx.core.io.persistPermission
import com.klyx.core.resources.FontOption
import com.klyx.core.settings.SettingsStore
import com.klyx.core.settingsFile
import com.klyx.core.warn
import com.klyx.v2.components.EditorStatusBar
import com.klyx.v2.components.EditorSymbolBar
import com.klyx.v2.components.EditorTabBar
import com.klyx.v2.components.FileDrawerContent
import com.klyx.v2.components.HoverPopupContent
import com.klyx.v2.components.LspLocationsSheet
import com.klyx.v2.components.LspRenameSheet
import com.klyx.v2.components.LspSymbolsSheet
import com.klyx.v2.components.ProjectPickerSheet
import com.klyx.v2.components.StoragePermissionSheet
import com.klyx.v2.components.TermuxPermissionSheet
import com.klyx.v2.components.TopBar
import com.klyx.v2.components.hasStorageAccess
import com.klyx.v2.components.palette.CommandPalette
import com.klyx.v2.components.palette.PaletteItem
import com.klyx.v2.components.palette.matchesShortcut
import com.klyx.v2.components.palette.parseShortcut
import com.klyx.v2.crash.CrashReport
import com.klyx.v2.crash.CrashReportSheet
import com.klyx.v2.crash.CrashReporter
import com.klyx.v2.crash.CrashReportsSettingsPage
import com.klyx.v2.editor.toEditorColors
import com.klyx.v2.editor.toHaumeaSettings
import com.klyx.v2.editor.toSaveOptions
import com.klyx.v2.icons.FolderOpen
import com.klyx.v2.lsp.LspHost
import com.klyx.v2.navigation.Route
import com.klyx.v2.settings.AppearanceSettingsPage
import com.klyx.v2.settings.BehaviorSettingsPage
import com.klyx.v2.settings.CursorSettingsPage
import com.klyx.v2.settings.DisplaySettingsPage
import com.klyx.v2.settings.FontSettingsPage
import com.klyx.v2.settings.IndentationSettingsPage
import com.klyx.v2.settings.InlineDiagnosticsSettingsPage
import com.klyx.v2.settings.LicensesSettingsPage
import com.klyx.v2.settings.LogsSettingsPage
import com.klyx.v2.settings.LspSettingsPage
import com.klyx.v2.settings.MinimapSettingsPage
import com.klyx.v2.settings.SettingsScreen
import com.klyx.v2.workspace.SessionManager
import com.klyx.v2.workspace.Workspace
import com.klyx.v2.workspace.WorkspaceActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds

private const val NavTransitionMs = 300
private const val EditorContentKey = "editor"
private const val SettingsContentKey = "settings"

@Composable
fun MainScreen(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(Route.Editor)
    val workspace: Workspace = koinInject()
    val scope = rememberCoroutineScope()

    val navigate: (Route) -> Unit = { route ->
        if (backStack.lastOrNull() != route) {
            backStack.add(route)
        }
    }
    val pop: () -> Unit = {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }

    val openSettingsFile: () -> Unit = {
        scope.launch {
            try {
                workspace.openFile(FileRef(App.global.settingsFile))
                while (backStack.size > 1) {
                    backStack.removeLastOrNull()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                warn("Could not open settings.json", e)
            }
        }
    }

    NavDisplay(
        modifier = modifier.fillMaxSize(),
        backStack = backStack,
        onBack = pop,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        transitionSpec = {
            if (targetState.key == SettingsContentKey) {
                slideInVertically(tween(NavTransitionMs)) { it } togetherWith
                        ExitTransition.KeepUntilTransitionsFinished
            } else {
                slideInHorizontally(tween(NavTransitionMs)) { it } togetherWith
                        slideOutHorizontally(tween(NavTransitionMs)) { -it / 4 }
            }
        },
        popTransitionSpec = {
            if (initialState.key == SettingsContentKey && targetState.key == EditorContentKey) {
                EnterTransition.None togetherWith
                        slideOutVertically(tween(NavTransitionMs)) { it }
            } else {
                slideInHorizontally(tween(NavTransitionMs)) { -it / 4 } togetherWith
                        slideOutHorizontally(tween(NavTransitionMs)) { it }
            }
        },
        predictivePopTransitionSpec = {
            if (initialState.key == SettingsContentKey && targetState.key == EditorContentKey) {
                EnterTransition.None togetherWith
                        slideOutVertically(tween(NavTransitionMs)) { it }
            } else {
                slideInHorizontally(tween(NavTransitionMs)) { -it / 4 } togetherWith
                        slideOutHorizontally(tween(NavTransitionMs)) { it }
            }
        },
        entryProvider = entryProvider {
            entry<Route.Editor>(clazzContentKey = { EditorContentKey }) {
                EditorScreen(
                    onOpenSettings = { navigate(Route.Settings) },
                )
            }

            entry<Route.Settings>(clazzContentKey = { SettingsContentKey }) {
                SettingsScreen(
                    onClose = pop,
                    onNavigate = navigate,
                    onOpenSettingsFile = openSettingsFile,
                )
            }

            entry<Route.SettingsAppearance> {
                AppearanceSettingsPage(onBack = pop)
            }

            entry<Route.SettingsFont> {
                FontSettingsPage(onBack = pop)
            }

            entry<Route.SettingsDisplay> {
                DisplaySettingsPage(onBack = pop)
            }

            entry<Route.SettingsCursor> {
                CursorSettingsPage(onBack = pop)
            }

            entry<Route.SettingsMinimap> {
                MinimapSettingsPage(onBack = pop)
            }

            entry<Route.SettingsInlineDiagnostics> {
                InlineDiagnosticsSettingsPage(onBack = pop)
            }

            entry<Route.SettingsIndentation> {
                IndentationSettingsPage(onBack = pop)
            }

            entry<Route.SettingsBehavior> {
                BehaviorSettingsPage(onBack = pop)
            }

            entry<Route.SettingsLsp> {
                LspSettingsPage(onBack = pop)
            }

            entry<Route.SettingsLicenses> {
                LicensesSettingsPage(onBack = pop)
            }

            entry<Route.SettingsLogs> {
                LogsSettingsPage(onBack = pop)
            }

            entry<Route.SettingsCrashes> {
                CrashReportsSettingsPage(onBack = pop)
            }
        },
    )
}

@OptIn(FlowPreview::class)
@Composable
private fun EditorScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions = LocalActions.current
    val workspace: Workspace = koinInject()
    val sessionManager: SessionManager = koinInject()
    val lspHost: LspHost = koinInject()
    val workspaceActions: WorkspaceActions = koinInject()
    val settingsStore: SettingsStore = koinInject()
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val settings by settingsStore.settings.collectAsState()
    val lspStatuses by lspHost.statuses.collectAsState()
    val lspDiagnostics by lspHost.diagnostics.collectAsState()
    val lspProgress by lspHost.progress.collectAsState()
    val lspLocationListSheet by lspHost.locationListSheet.collectAsState()
    val lspSymbolSheet by lspHost.symbolSheet.collectAsState()
    val lspRenameSheet by lspHost.renameSheet.collectAsState()
    val termuxPermissionNeeded by lspHost.termuxPermissionNeeded.collectAsState()
    val coreEditorSettings = settings.editor
    val fontFamily = FontOption.fromId(coreEditorSettings.font.family).family()

    val mappedEditorSettings = remember(coreEditorSettings, fontFamily) {
        coreEditorSettings.toHaumeaSettings(fontFamily)
    }
    val mappedSaveOptions = remember(coreEditorSettings.behavior) {
        coreEditorSettings.behavior.toSaveOptions()
    }

    var initialSettingsApplied by remember { mutableStateOf(false) }
    LaunchedEffect(workspace, mappedEditorSettings, mappedSaveOptions) {
        workspace.applySettings(mappedEditorSettings, mappedSaveOptions)
        initialSettingsApplied = true
    }

    DisposableEffect(workspace, lspHost) {
        workspace.onTabSaved = { tab -> lspHost.notifyTabSaved(tab) }
        workspace.onTabClosed = { id -> lspHost.detachTab(id) }
        onDispose {
            workspace.onTabSaved = null
            workspace.onTabClosed = null
        }
    }

    LaunchedEffect(workspace, lspHost) {
        snapshotFlow { workspace.tabs.toList() }.collect { currentTabs ->
            currentTabs.forEach { tab -> lspHost.attachTab(tab) }
        }
    }

    LaunchedEffect(sessionManager, initialSettingsApplied) {
        if (!initialSettingsApplied) return@LaunchedEffect
        sessionManager.restoreIfNeeded()
        snapshotFlow {
            Triple(
                workspace.projectRoot?.path to workspace.projects.map { it.path },
                workspace.activeTabId,
                workspace.tabs.map { tab ->
                    "${tab.id}:${tab.state.revision}:${tab.savedRevision}:${tab.state.cursor}:${tab.state.scrollY.toInt()}"
                },
            )
        }.drop(1).debounce(1500.milliseconds).collect {
            try {
                sessionManager.saveNow()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                warn("Could not save v2 editor session", e)
            }
        }
    }

    var showPalette by remember { mutableStateOf(false) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var pendingCrashReport by remember { mutableStateOf<CrashReport?>(null) }
    var storagePromptDismissedThisSession by remember { mutableStateOf(false) }
    var showStoragePermissionSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current

    DisposableEffect(lifecycleOwner, sessionManager, lspHost) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (hasStorageAccess(context)) {
                        showStoragePermissionSheet = false
                    }
                    lspHost.retryWaitingConnectionsIfPermitted()
                }

                Lifecycle.Event.ON_STOP -> {
                    App.global.backgroundScope.launch {
                        try {
                            sessionManager.saveNow()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            warn("Could not save v2 editor session on stop", e)
                        }
                    }
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var crashCheckDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        pendingCrashReport = withContext(Dispatchers.IO) {
            CrashReporter.loadPending(context)
        }
        crashCheckDone = true
    }

    LaunchedEffect(
        initialSettingsApplied,
        crashCheckDone,
        pendingCrashReport,
        storagePromptDismissedThisSession,
    ) {
        if (!initialSettingsApplied || !crashCheckDone) return@LaunchedEffect
        if (pendingCrashReport != null) return@LaunchedEffect
        if (hasStorageAccess(context)) {
            showStoragePermissionSheet = false
        } else {
            val hide = settingsStore.read().general.hideStoragePermissionPrompt
            if (!hide && !storagePromptDismissedThisSession) {
                showStoragePermissionSheet = true
            }
        }
    }

    val activeTab = workspace.activeTab
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val highlightCurrentLine = coreEditorSettings.display.highlightCurrentLine
    val editorColors = remember(colorScheme, isDark, highlightCurrentLine) {
        colorScheme.toEditorColors(
            isDark = isDark,
            highlightCurrentLine = highlightCurrentLine,
        )
    }

    LaunchedEffect(workspace) {
        snapshotFlow {
            workspace.tabs.filter { it.isPreview && it.isDirty }.map { it.id }
        }.collect { dirtyPreviewIds ->
            dirtyPreviewIds.forEach(workspace::promoteTab)
        }
    }

    val autoSave = settings.workspace.autoSave
    val autoSaveDelayMs = settings.workspace.autoSaveDelayMs.coerceIn(100, 10_000)

    LaunchedEffect(workspace, autoSave, autoSaveDelayMs) {
        if (!autoSave) return@LaunchedEffect

        snapshotFlow {
            workspace.tabs
                .filter { it.file != null && !it.isReadOnly && it.isDirty }
                .map { it.id to it.state.revision }
        }.debounce(autoSaveDelayMs.milliseconds).collect { dirtyTabs ->
            if (dirtyTabs.isEmpty()) return@collect

            try {
                workspace.saveAllTabs()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                warn("Auto-save failed", e)
            }
        }
    }

    val openFolder: () -> Unit = {
        scope.launch {
            try {
                val folder = FilePickers.openDirectoryPicker(workspace.projectRoot) ?: return@launch
                folder.persistPermission()
                workspace.setProject(folder)
                drawerState.open()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                warn("Could not open folder", e)
            }
        }
    }

    val openFileFromPicker: () -> Unit = {
        scope.launch {
            try {
                val file = FilePickers.openFilePicker() ?: return@launch
                file.persistPermission()
                workspace.openFile(file)
                drawerState.close()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                warn("Could not open file", e)
            }
        }
    }

    val openFile: (FileRef) -> Unit = { file ->
        scope.launch {
            try {
                workspace.openFile(
                    file = file,
                    preview = settings.workspace.previewTabs,
                )
                drawerState.close()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                warn("Could not open file $file", e)
            }
        }
    }

    val commands = remember(showPalette, actions, workspaceActions) {
        if (!showPalette) {
            emptyList()
        } else {
            val actionIds = workspaceActions.actionIds
            actions.registeredActions()
                .filter { it.meta.id in actionIds }
                .map { (val meta, val invoke) ->
                    PaletteItem.fromAction(
                        meta = meta,
                        onSelect = invoke,
                    )
                }
        }
    }

    val paletteShortcut = remember { parseShortcut("Ctrl+Shift+P") }
    val shortcutBindings = remember(actions, workspaceActions) {
        val actionIds = workspaceActions.actionIds
        actions.registeredActions()
            .filter { it.meta.id in actionIds }
            .mapNotNull { (val meta, val invoke) ->
                val parsed = parseShortcut(meta.defaultShortcut) ?: return@mapNotNull null
                parsed to invoke
            }
    }

    val editorPopups = remember(fontFamily) {
        EditorPopups(
            hoverContent = { info, _ ->
                HoverPopupContent(
                    info = info,
                    monoFont = fontFamily,
                )
            },
        )
    }

    ModalNavigationDrawer(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (paletteShortcut != null && keyEvent.matchesShortcut(paletteShortcut)) {
                    showPalette = !showPalette
                    return@onPreviewKeyEvent true
                }
                if (showPalette || lspLocationListSheet != null || lspSymbolSheet != null || lspRenameSheet != null) {
                    return@onPreviewKeyEvent false
                }
                val match = shortcutBindings.firstOrNull { [parsed, _] ->
                    keyEvent.matchesShortcut(parsed)
                } ?: return@onPreviewKeyEvent false
                match.second()
                true
            },
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            FileDrawerContent(
                projectRoot = workspace.projectRoot,
                onOpenFile = openFile,
                onOpenFolderPicker = openFolder,
                onOpenFilePicker = openFileFromPicker,
                onOpenProjectPicker = {
                    scope.launch { drawerState.close() }
                    showProjectPicker = true
                },
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            TopBar(
                projectName = workspace.projectName,
                activeFileName = activeTab?.title,
                onOpenDrawer = {
                    scope.launch { drawerState.open() }
                },
                onTitleClick = { showProjectPicker = true },
                onSearchClick = { showPalette = true },
                onSettingsClick = onOpenSettings,
            )

            EditorTabBar(
                tabs = workspace.tabs,
                activeTabId = workspace.activeTabId,
                canSave = activeTab?.file != null && !activeTab.isReadOnly && activeTab.isDirty,
                canUndo = activeTab?.state?.canUndo == true,
                canRedo = activeTab?.state?.canRedo == true,
                onSelectTab = { id ->
                    if (id == workspace.activeTabId) {
                        workspace.promoteTab(id)
                    } else {
                        workspace.selectTab(id)
                    }
                },
                onCloseTab = { workspace.closeTab(it) },
                onSave = {
                    scope.launch {
                        try {
                            workspace.saveActiveTab()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            warn("Could not save file", e)
                        }
                    }
                },
                onUndo = { activeTab?.state?.undo() },
                onRedo = { activeTab?.state?.redo() },
                onNewTab = { workspace.newUntitledTab() },
            )

            AnimatedVisibility(
                visible = workspace.showFindBar && activeTab != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                if (activeTab != null) {
                    FindReplaceBar(
                        state = activeTab.state,
                        colors = editorColors,
                        onClose = { workspace.closeFindBar() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (activeTab != null) {
                CodeEditor(
                    state = activeTab.state,
                    colors = editorColors,
                    popups = editorPopups,
                    onFontSizeChange = { newSize ->
                        scope.launch {
                            settingsStore.updateEditor { editor ->
                                editor.copy(font = editor.font.copy(sizeSp = newSize.value))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                EmptyEditorState(
                    onOpenFolder = openFolder,
                    onOpenFile = openFileFromPicker,
                    onNewScratch = { val _ = workspace.newUntitledTab() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }

            if (activeTab != null) {
                if (!activeTab.isReadOnly && coreEditorSettings.display.showSymbolBar) {
                    EditorSymbolBar(
                        onTab = { activeTab.state.indentSelection() },
                        onInsertSymbol = { symbol -> activeTab.state.typeText(symbol) },
                        monoFont = fontFamily,
                    )
                }

                val tabStatus = remember(activeTab.id, lspStatuses) {
                    lspHost.statusForTab(activeTab)
                }
                val tabDiagnostics = remember(activeTab.id, lspDiagnostics) {
                    lspHost.diagnosticsForTab(activeTab)
                }
                EditorStatusBar(
                    tab = activeTab,
                    lspStatus = tabStatus,
                    diagnostics = tabDiagnostics,
                    progressItems = lspProgress,
                    onJumpToDiagnostic = { line, column ->
                        activeTab.state.goToPosition(line = line, column = column, oneBased = true)
                    },
                    onToggleLineEnding = {
                        val state = activeTab.state
                        val next = if (state.lineEnding == LineEnding.LF) LineEnding.CRLF else LineEnding.LF
                        state.setLineEnding(next, convertContent = true)
                    },
                    onToggleIndentMode = {
                        scope.launch {
                            settingsStore.updateEditor { editor ->
                                editor.copy(indent = editor.indent.copy(insertSpaces = !editor.indent.insertSpaces))
                            }
                        }
                    },
                    onRestartServer = lspHost::restartServer,
                    onStopServer = lspHost::stopServer,
                )
            }
        }
    }

    ProjectPickerSheet(
        visible = showProjectPicker,
        projects = workspace.projects,
        activeProject = workspace.projectRoot,
        onDismiss = { showProjectPicker = false },
        onOpenFolder = openFolder,
        onOpenFile = openFileFromPicker,
        onNewScratch = { val _ = workspace.newUntitledTab() },
        onSelectProject = { project ->
            workspace.setProject(project)
            scope.launch { drawerState.open() }
        },
        onRemoveProject = workspace::removeProject,
    )

    CommandPalette(
        visible = showPalette,
        commands = commands,
        onDismiss = { showPalette = false },
        onGoToLine = { line ->
            workspace.activeTab?.state?.goToPosition(
                line = line,
                column = 1,
                oneBased = true,
            )
        },
        onSearchText = { text ->
            val tab = workspace.activeTab ?: return@CommandPalette
            workspace.openFindBar()
            tab.state.find(text)
        },
    )

    LspLocationsSheet(
        state = lspLocationListSheet,
        onSelect = lspHost::openLocation,
        onDismiss = lspHost::dismissLocationSheet,
    )

    LspSymbolsSheet(
        state = lspSymbolSheet,
        onSelect = { line, column ->
            workspace.activeTab?.state?.goToPosition(
                line = line + 1,
                column = column + 1,
                oneBased = true,
            )
        },
        onDismiss = lspHost::dismissSymbolSheet,
    )

    LspRenameSheet(
        state = lspRenameSheet,
        onSubmit = lspHost::submitRename,
        onDismiss = lspHost::dismissRenameSheet,
    )

    StoragePermissionSheet(
        visible = showStoragePermissionSheet && pendingCrashReport == null,
        onDismiss = { dontAskAgain ->
            storagePromptDismissedThisSession = true
            showStoragePermissionSheet = false
            if (dontAskAgain) {
                scope.launch {
                    settingsStore.updateGeneral {
                        it.copy(hideStoragePermissionPrompt = true)
                    }
                }
            }
        },
        onPermissionGranted = {
            showStoragePermissionSheet = false
        },
    )

    TermuxPermissionSheet(
        visible = termuxPermissionNeeded && pendingCrashReport == null && !showStoragePermissionSheet,
        onDismiss = lspHost::dismissTermuxPrompt,
        onPermissionGranted = lspHost::retryWaitingConnectionsIfPermitted,
    )

    CrashReportSheet(
        report = pendingCrashReport,
        onDismiss = {
            pendingCrashReport = null
            CrashReporter.clearPending(context)
        },
        onCopy = { pendingCrashReport?.let { CrashReporter.copyReport(context, it) } },
        onShare = { pendingCrashReport?.let { CrashReporter.shareReport(context, it) } },
        onOpenIssue = { pendingCrashReport?.let { CrashReporter.openGitHubIssue(context, it) } },
    )
}

@Composable
private fun EmptyEditorState(
    onOpenFolder: () -> Unit,
    onOpenFile: () -> Unit,
    onNewScratch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Box(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(
                text = "No file open",
                style = typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Open a project folder, a single file, or start writing in a scratch tab.",
                style = typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    EmptyActionRow(
                        icon = FolderOpen,
                        title = "Open Folder",
                        subtitle = "Browse a project directory",
                        onClick = onOpenFolder,
                    )
                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.35f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    EmptyActionRow(
                        icon = Icons.Outlined.Description,
                        title = "Open File",
                        subtitle = "Pick a file from storage",
                        onClick = onOpenFile,
                    )
                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.35f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    EmptyActionRow(
                        icon = Icons.AutoMirrored.Outlined.NoteAdd,
                        title = "New Scratch File",
                        subtitle = "Start with an untitled tab",
                        onClick = onNewScratch,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .background(colors.surfaceContainerHighest, RoundedCornerShape(10.dp)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Text(
                text = subtitle,
                style = typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
        )
    }
}
