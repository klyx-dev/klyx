package com.klyx.ui.workspace

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.use
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.klyx.core.Disposable
import com.klyx.core.resources.FontOption
import com.klyx.runtime.settings.EditorPreferences
import com.klyx.runtime.workspace.Document
import com.klyx.runtime.workspace.DocumentId
import com.klyx.runtime.workspace.DocumentLocation
import com.klyx.runtime.workspace.Project
import com.klyx.runtime.workspace.ProjectId
import com.klyx.ui.navigation.Navigator
import com.klyx.ui.navigation.Screen
import com.klyx.ui.navigation.Settings
import com.klyx.ui.navigation.WorkspaceSceneStrategy
import com.klyx.ui.navigation.Workspaces
import com.klyx.ui.settings.SettingsContent
import io.github.lumkit.sweeteditor.SweetEditorController
import io.github.lumkit.sweeteditor.TextPosition
import io.github.vinceglb.filekit.PlatformFile
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.awt.EventQueue
import java.util.concurrent.Executor
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.io.files.Path
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import com.klyx.runtime.settings.Settings as AppSettings

@OptIn(InternalComposeUiApi::class)
class WorkspaceEditorTest : FunSpec({
    test("project tab scope keeps standalone and legacy tabs without dropping open documents") {
        val first = Project(ProjectId("first"), PlatformFile("/workspace/first"))
        val second = Project(ProjectId("second"), PlatformFile("/workspace/second"))
        val projectFile = Document(
            id = DocumentId("project"),
            name = "Project.kt",
            location = DocumentLocation.Project(first.id, Path("Project.kt"))
        )
        val legacyFile = Document(
            id = DocumentId("legacy"),
            name = "Legacy.kt",
            location = DocumentLocation.Platform(PlatformFile("/workspace/second/Legacy.kt")),
        )
        val standaloneFile = Document(
            id = DocumentId("standalone"),
            name = "Standalone.kt",
            location = DocumentLocation.Platform(PlatformFile("/workspace/standalone.kt")),
        )
        val open = WorkspaceEditorState(persistentListOf(projectFile, legacyFile, standaloneFile), legacyFile.id)
        val firstTabs = open.forProject(first.id, listOf(first, second))
        firstTabs.visibleDocuments shouldBe listOf(projectFile, standaloneFile)
        firstTabs.selectedId shouldBe projectFile.id
        firstTabs.documents shouldBe open.documents
        open.forProject(second.id, listOf(first, second)).visibleDocuments shouldBe listOf(legacyFile, standaloneFile)
        open.visibleDocuments shouldBe open.documents
    }

    test("workspace shortcuts use saved overrides and ignore unsupported command IDs") {
        val save = KeyEvent(Key.S, KeyEventType.KeyDown, isCtrlPressed = true)
        val remappedSave = KeyEvent(Key.K, KeyEventType.KeyDown, isMetaPressed = true, isShiftPressed = true)
        val overrides = mapOf("Save" to "Shift+Cmd+K", "Close" to "ctrl+s")

        val preview = KeyEvent(Key.P, KeyEventType.KeyDown, isCtrlPressed = true, isAltPressed = true)
        preview.workspaceShortcut(emptyMap()) shouldBe WorkspaceShortcut.PreviewWebsite
        save.workspaceShortcut(emptyMap()) shouldBe WorkspaceShortcut.Save
        save.workspaceShortcut(overrides) shouldBe null
        remappedSave.workspaceShortcut(overrides) shouldBe WorkspaceShortcut.Save
        normalizeWorkspaceShortcut("k") shouldBe null
        normalizeWorkspaceShortcut("F8") shouldBe "f8"
    }

    test("editor shortcuts respect read-only mode and existing custom bindings") {
        val up = KeyEvent(Key.DirectionUp, KeyEventType.KeyDown, isAltPressed = true)
        up.workspaceShortcut(emptyMap()) shouldBe WorkspaceShortcut.MoveUp
        up.workspaceShortcut(mapOf("Save" to "alt+up")) shouldBe WorkspaceShortcut.Save
        normalizeWorkspaceShortcut("up") shouldBe null
        WorkspaceShortcut.Replace.available(hasDocument = true, readOnly = true) shouldBe false
        WorkspaceShortcut.Find.available(hasDocument = true, readOnly = true) shouldBe true
        WorkspaceShortcut.DeleteLine.available(hasDocument = false, readOnly = false) shouldBe false
        val defaults = WorkspaceShortcut.entries.map { it.binding(emptyMap()) }.filter { it.isNotEmpty() }
        defaults.distinct() shouldBe defaults
        defaults.map(::normalizeWorkspaceShortcut) shouldBe defaults
    }

    test("predictive back from settings and switching tabs preserve native editor state") {
        withContext(Executor(EventQueue::invokeLater).asCoroutineDispatcher()) {
            fun document(name: String) =
                Document(DocumentId(name), name, DocumentLocation.Platform(PlatformFile(name)))

            val first = document("first.kt")
            val second = document("second.kt")
            var state by mutableStateOf(WorkspaceEditorState(persistentListOf(first, second), first.id))
            var preferences by mutableStateOf(EditorPreferences())
            val navigator = Navigator(mutableStateListOf<Screen>(Workspaces))
            val backInput = DirectNavigationEventInput()
            val bound = mutableMapOf<DocumentId, SweetEditorController>()
            val text = (1..200).joinToString("\n") { "val line$it = 42" }
            val sceneState = object {
                var settingsOpen = false
                var active: DocumentId? = null
                lateinit var expectedFont: FontFamily
                var frameTime = 0L
            }

            ImageComposeScene(640, 360) {
                sceneState.expectedFont = FontOption.Default.family()
                val dispatcher = checkNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher
                DisposableEffect(dispatcher) {
                    dispatcher.addInput(backInput)
                    onDispose { dispatcher.removeInput(backInput) }
                }

                NavDisplay(
                    backStack = navigator.backStack,
                    onBack = navigator::back,
                    sceneStrategies = listOf(WorkspaceSceneStrategy),
                    predictivePopTransitionSpec = { EnterTransition.None togetherWith fadeOut(tween(220)) },
                    entryProvider = entryProvider {
                        entry<Workspaces> {
                            WorkspaceEditor(
                                state = state,
                                onSelect = {},
                                onClose = {},
                                onPin = {},
                                onUnpin = {},
                                onKeepOpen = {},
                            ) { doc, selected ->
                                DocumentEditor(
                                    preferences = preferences,
                                    document = doc,
                                    selected = selected,
                                    readOnly = false,
                                    load = { _, controller, loaded ->
                                        controller.whenReady {
                                            controller.loadDocument(text = text)
                                            loaded()
                                        }
                                    },
                                    bind = { entry, controller ->
                                        bound[entry.id] = controller
                                        Disposable { bound.remove(entry.id) }
                                    },
                                    activate = { entry, _ ->
                                        sceneState.active = entry.id
                                        Disposable { if (sceneState.active == entry.id) sceneState.active = null }
                                    },
                                )
                            }
                        }
                        entry<Settings> {
                            DisposableEffect(Unit) {
                                sceneState.settingsOpen = true
                                onDispose { sceneState.settingsOpen = false }
                            }
                            SettingsContent(
                                state = AppSettings(),
                                onUpdate = {},
                                onBack = navigator::back,
                            )
                        }
                    },
                )
            }.use { scene ->
                fun draw() {
                    repeat(5) {
                        sceneState.frameTime += 100_000_000
                        scene.render(sceneState.frameTime).close()
                    }
                }
                draw()
                val controller = bound.getValue(first.id)
                controller.getTheme().fontFamily shouldBe sceneState.expectedFont
                if (supportsEditorHighlighting) {
                    // The native binding loads the Kotlin grammar asynchronously on a graphical JVM.
                    withTimeout(10.seconds) {
                        while (!scene.hasBlueKeyword()) delay(16.milliseconds)
                    }
                }
                preferences = preferences.copy(tabSize = 2, insertSpaces = false)
                draw()
                controller.getSettings().tabSize shouldBe 2
                controller.getSettings().insertSpaces shouldBe false
                controller.getDocument().text shouldBe text
                controller.insertText(text = "edit")
                controller.setSelection(TextPosition(20, 1), TextPosition(20, 4))
                controller.setScroll(0f, 300f)
                draw()
                val cursor = requireNotNull(controller.getCursorPosition())
                val selection = requireNotNull(controller.getSelection())
                val scroll = requireNotNull(controller.getScrollMetrics()).scrollY
                (scroll > 0f) shouldBe true

                navigator.navigate(Settings)
                draw()
                sceneState.settingsOpen shouldBe true
                bound[first.id] shouldBe controller

                fun semantics() = scene.semanticsOwners.flatMap { it.getAllSemanticsNodes(mergingEnabled = true) }
                    .map { it.config }

                fun hasText(text: String) = semantics().any { config ->
                    config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
                }

                val search = semantics().firstNotNullOf { it.getOrNull(SemanticsActions.SetText)?.action }
                search(AnnotatedString("Termux")) shouldBe true
                draw()
                hasText("No matching settings.") shouldBe true
                search(AnnotatedString("font")) shouldBe true
                draw()
                hasText("Search results") shouldBe true
                backInput.backCompleted()
                draw()
                sceneState.settingsOpen shouldBe true
                hasText("Search results") shouldBe false

                val general = semantics().single {
                    it.getOrNull(SemanticsProperties.Text)?.any { label -> label.text == "General" } == true
                }
                requireNotNull(general[SemanticsActions.OnClick].action).invoke() shouldBe true
                fun verifyOpaqueSettingsTransition() {
                    repeat(8) {
                        sceneState.frameTime += 30_000_000
                        scene.render(sceneState.frameTime).use { image ->
                            val pixel = IntArray(1)
                            image.toComposeImageBitmap().readPixels(
                                pixel,
                                startX = image.width - 1,
                                startY = image.height - 1,
                                width = 1,
                                height = 1,
                            )
                            (pixel[0] ushr 24) shouldBe 255
                        }
                    }
                }
                verifyOpaqueSettingsTransition()
                draw()
                hasText("Restore previous session") shouldBe true
                backInput.backCompleted()
                verifyOpaqueSettingsTransition()
                draw()
                sceneState.settingsOpen shouldBe true
                hasText("Restore previous session") shouldBe false

                fun previewBack() {
                    backInput.backStarted(NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT))
                    backInput.backProgressed(NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT, progress = 0.5f))
                    draw()
                    sceneState.settingsOpen shouldBe true
                    bound[first.id] shouldBe controller
                }

                previewBack()
                backInput.backCancelled()
                draw()
                sceneState.settingsOpen shouldBe true
                bound[first.id] shouldBe controller

                previewBack()
                backInput.backCompleted()
                draw()
                sceneState.settingsOpen shouldBe false
                bound[first.id] shouldBe controller
                controller.getCursorPosition() shouldBe cursor
                controller.getSelection() shouldBe selection
                controller.getScrollMetrics()?.scrollY shouldBe scroll

                state = state.copy(selectedId = second.id)
                draw()
                sceneState.active shouldBe second.id
                state = state.copy(selectedId = first.id)
                draw()
                sceneState.active shouldBe first.id
                bound[first.id] shouldBe controller
                controller.getCursorPosition() shouldBe cursor
                controller.getSelection() shouldBe selection
                controller.getScrollMetrics()?.scrollY shouldBe scroll
                controller.canUndo() shouldBe true
                controller.undo()
                controller.getDocument().text shouldBe text

                state = state.copy(documents = persistentListOf(second), selectedId = second.id)
                draw()
                bound.keys shouldBe setOf(second.id)
            }
            bound.isEmpty() shouldBe true
        }
    }
})

private fun ImageComposeScene.hasBlueKeyword(): Boolean = render().use { image ->
    val pixels = IntArray(image.width * image.height)
    image.toComposeImageBitmap().readPixels(pixels)
    pixels.any { argb ->
        val red = (argb ushr 16) and 255
        val green = (argb ushr 8) and 255
        val blue = argb and 255
        blue > 220 && red < 80 && green < 80
    }
}
