package com.klyx.v2.workspace

import com.itsvks.haumea.editor.snapshot.EditorSessionSnapshot
import com.itsvks.haumea.editor.snapshot.UndoEntrySnapshot
import com.itsvks.haumea.text.Cursor
import com.itsvks.haumea.text.LineEnding
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class SessionTest : FunSpec({
    test("SessionSnapshot round-trips Haumea EditorSessionSnapshot JSON") {
        val original = SessionSnapshot(
            projectRoots = listOf("/projects/demo"),
            activeProjectRoot = "/projects/demo",
            activeTabId = "/projects/demo/Main.kt",
            untitledCounter = 3,
            tabs = listOf(
                SavedTab(
                    id = "/projects/demo/Main.kt",
                    title = "Main.kt",
                    filePath = "/projects/demo/Main.kt",
                    isReadOnly = false,
                    savedRevision = 4,
                    isDirty = true,
                    editor = EditorSessionSnapshot(
                        languageId = "kotlin",
                        lineEnding = LineEnding.CRLF,
                        cursor = 12,
                        anchor = 6,
                        extraCursors = listOf(Cursor(anchor = 20, cursor = 24)),
                        scrollX = 14.5f,
                        scrollY = 220f,
                        revision = 5,
                        collapsedFoldLines = listOf(2, 10),
                        text = "fun main() {\n    println(\"hi\")\n}",
                        undoStack = listOf(
                            UndoEntrySnapshot(
                                text = "fun main() {}",
                                cursor = 13,
                                anchor = 13,
                                revision = 4,
                                lineEnding = LineEnding.CRLF,
                            )
                        ),
                    ),
                ),
                SavedTab(
                    id = "untitled-2",
                    title = "untitled_2.kt",
                    filePath = null,
                    savedRevision = 0,
                    isDirty = false,
                    editor = EditorSessionSnapshot(
                        languageId = "kotlin",
                        cursor = 0,
                        anchor = 0,
                        text = "// scratch",
                    ),
                ),
            ),
        )

        val encoded = sessionJson.encodeToString(SessionSnapshot.serializer(), original)
        val decoded = sessionJson.decodeFromString(SessionSnapshot.serializer(), encoded)

        decoded shouldBe original
    }
})
