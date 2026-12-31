package com.klyx.ui.workspace

import androidx.compose.ui.input.key.Key
import com.klyx.runtime.workspace.Document
import com.klyx.runtime.workspace.DocumentId
import com.klyx.runtime.workspace.DocumentLocation
import com.klyx.runtime.workspace.Project
import com.klyx.runtime.workspace.ProjectId
import io.github.vinceglb.filekit.PlatformFile
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.collections.immutable.persistentListOf
import kotlinx.io.files.Path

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
        val overrides = mapOf("Save" to "Shift+Cmd+K", "Close" to "ctrl+s")

        workspaceShortcutFor(Key.P, emptyMap(), isCtrlPressed = true, isAltPressed = true) shouldBe
            WorkspaceShortcut.PreviewWebsite
        workspaceShortcutFor(Key.S, emptyMap(), isCtrlPressed = true) shouldBe WorkspaceShortcut.Save
        workspaceShortcutFor(Key.S, overrides, isCtrlPressed = true) shouldBe null
        workspaceShortcutFor(Key.K, overrides, isMetaPressed = true, isShiftPressed = true) shouldBe
            WorkspaceShortcut.Save
        normalizeWorkspaceShortcut("k") shouldBe null
        normalizeWorkspaceShortcut("F8") shouldBe "f8"
    }

    test("editor shortcuts respect read-only mode and existing custom bindings") {
        workspaceShortcutFor(Key.DirectionUp, emptyMap(), isAltPressed = true) shouldBe WorkspaceShortcut.MoveUp
        workspaceShortcutFor(Key.DirectionUp, mapOf("Save" to "alt+up"), isAltPressed = true) shouldBe
            WorkspaceShortcut.Save
        normalizeWorkspaceShortcut("up") shouldBe null
        WorkspaceShortcut.Replace.available(hasDocument = true, readOnly = true) shouldBe false
        WorkspaceShortcut.Find.available(hasDocument = true, readOnly = true) shouldBe true
        WorkspaceShortcut.DeleteLine.available(hasDocument = false, readOnly = false) shouldBe false
        val defaults = WorkspaceShortcut.entries.map { it.binding(emptyMap()) }.filter { it.isNotEmpty() }
        defaults.distinct() shouldBe defaults
        defaults.map(::normalizeWorkspaceShortcut) shouldBe defaults
    }
})
