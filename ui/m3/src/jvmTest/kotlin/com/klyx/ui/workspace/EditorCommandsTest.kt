package com.klyx.ui.workspace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.use
import com.klyx.web.PreviewAction
import com.klyx.web.webPreviewGestures
import io.github.lumkit.sweeteditor.SweetEditorController
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.awt.EventQueue
import java.util.concurrent.Executor
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

@OptIn(InternalComposeUiApi::class)
class EditorCommandsTest : FunSpec({
    test("Run launches directly and long press requests the preview dialog") {
        withContext(Executor(EventQueue::invokeLater).asCoroutineDispatcher()) {
            val actions = mutableListOf<PreviewAction>()
            ImageComposeScene(100, 100) {
                Box(Modifier.webPreviewGestures { actions.add(it) })
            }.use { scene ->
                repeat(3) { scene.render().close() }
                val button = scene.semanticsOwners
                    .flatMap { it.getAllSemanticsNodes(mergingEnabled = true) }
                    .single { it.config.getOrNull(SemanticsActions.OnLongClick) != null }
                button.config[SemanticsActions.OnClick].action?.invoke() shouldBe true
                actions shouldBe listOf(PreviewAction.Run)
                button.config[SemanticsActions.OnLongClick].action?.invoke() shouldBe true
                actions shouldBe listOf(PreviewAction.Run, PreviewAction.ChooseMode)
            }
        }
    }

    listOf(320, 860).forEach { width ->
        test("find and replace exposes both fields at width $width") {
            withContext(Executor(EventQueue::invokeLater).asCoroutineDispatcher()) {
                val editor = SweetEditorController()
                ImageComposeScene(width, 240) {
                    MaterialTheme {
                        Column { FindBar(editor, replace = true, readOnly = false, onDismiss = {}) }
                    }
                }.use { scene ->
                    repeat(5) { scene.render().close() }
                    val fields = scene.semanticsOwners
                        .flatMap { it.getAllSemanticsNodes(mergingEnabled = true) }
                        .filter { it.config.getOrNull(SemanticsActions.SetText) != null }
                    fields.size shouldBe 2
                    fields.all { it.boundsInRoot.width >= 100f } shouldBe true
                }
            }
        }

        test("command filtering and selection at width $width") {
            withContext(Executor(EventQueue::invokeLater).asCoroutineDispatcher()) {
                val selected = mutableListOf<WorkspaceShortcut>()
                ImageComposeScene(width, 660) {
                    MaterialTheme(colorScheme = if (width == 320) lightColorScheme() else darkColorScheme()) {
                        Column {
                            EditorPopupSurface {
                                Column {
                                    CommandList(WorkspaceShortcut.entries, emptyMap()) { selected.add(it) }
                                }
                            }
                        }
                    }
                }.use { scene ->
                    repeat(5) { scene.render().close() }
                    val fields = scene.semanticsOwners
                        .flatMap { it.getAllSemanticsNodes(mergingEnabled = true) }
                        .mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }
                    fields.size shouldBe 1
                    fields.single()(AnnotatedString("move line")) shouldBe true
                    repeat(3) { scene.render().close() }
                    val _ = scene.sendKeyEvent(KeyEvent(Key.DirectionDown, KeyEventType.KeyDown))
                    scene.render().close()
                    val _ = scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown))
                    selected shouldBe listOf(WorkspaceShortcut.MoveDown)
                }
            }
        }
    }
})
