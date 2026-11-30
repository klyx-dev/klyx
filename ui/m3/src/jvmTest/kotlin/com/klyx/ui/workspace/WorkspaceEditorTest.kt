package com.klyx.ui.workspace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.use
import com.klyx.core.Disposable
import com.klyx.core.resources.FontOption
import com.klyx.runtime.workspace.Document
import com.klyx.runtime.workspace.DocumentId
import com.klyx.runtime.workspace.DocumentLocation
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
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class WorkspaceEditorTest : FunSpec({
    test("switching tabs preserves native editor state until the document is closed") {
        withContext(Executor(EventQueue::invokeLater).asCoroutineDispatcher()) {
            fun document(name: String) =
                Document(DocumentId(name), name, DocumentLocation.Platform(PlatformFile(name)))

            val first = document("first.kt")
            val second = document("second.kt")
            var state by mutableStateOf(WorkspaceEditorState(persistentListOf(first, second), first.id))
            val bound = mutableMapOf<DocumentId, SweetEditorController>()
            var active: DocumentId? = null
            val text = (1..200).joinToString("\n") { "val line$it = 42" }
            lateinit var expectedFont: FontFamily

            ImageComposeScene(640, 360) {
                expectedFont = FontOption.Default.family()

                WorkspaceEditor(
                    state = state,
                    onSelect = {},
                    onClose = {},
                    onPin = {},
                    onUnpin = {},
                    onKeepOpen = {},
                ) { doc, selected ->
                    DocumentEditor(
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
                            active = entry.id
                            Disposable { if (active == entry.id) active = null }
                        },
                    )
                }
            }.use { scene ->
                fun draw() {
                    repeat(3) { scene.render().close() }
                }
                draw()
                val controller = bound.getValue(first.id)
                controller.getTheme().fontFamily shouldBe expectedFont
                if (supportsEditorHighlighting) {
                    // The native binding loads the Kotlin grammar asynchronously on a graphical JVM.
                    withTimeout(10.seconds) {
                        while (!scene.hasBlueKeyword()) delay(16.milliseconds)
                    }
                }
                controller.insertText(text = "edit")
                controller.setSelection(TextPosition(20, 1), TextPosition(20, 4))
                controller.setScroll(0f, 300f)
                draw()
                val cursor = requireNotNull(controller.getCursorPosition())
                val selection = requireNotNull(controller.getSelection())
                val scroll = requireNotNull(controller.getScrollMetrics()).scrollY
                (scroll > 0f) shouldBe true

                state = state.copy(selectedId = second.id)
                draw()
                active shouldBe second.id
                state = state.copy(selectedId = first.id)
                draw()
                active shouldBe first.id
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
