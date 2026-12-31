package com.klyx.ui.workspace

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key

internal enum class WorkspaceShortcut(val title: String, private val defaultBinding: String = "", val edits: Boolean = false) {
    Palette("Command palette", "ctrl+shift+p"),
    PreviewWebsite("Preview website", "ctrl+alt+p"),
    OpenFile("Open file", "ctrl+o"),
    OpenProject("Open project"),
    Settings("Open settings"),
    Next("Next tab", "ctrl+tab"),
    Previous("Previous tab", "ctrl+shift+tab"),
    TogglePin("Pin or unpin active tab"),
    CloseTab("Close active tab", "ctrl+w"),
    ToggleWrap("Toggle word wrap", "alt+z"),
    Find("Find", "ctrl+f"),
    Replace("Find and replace", "ctrl+h", edits = true),
    GoToLine("Go to line", "ctrl+g"),
    MoveUp("Move line up", "alt+up", edits = true),
    MoveDown("Move line down", "alt+down", edits = true),
    CopyUp("Copy line up", "alt+shift+up", edits = true),
    CopyDown("Copy line down", "alt+shift+down", edits = true),
    DeleteLine("Delete line", "ctrl+shift+k", edits = true),
    InsertAbove("Insert line above", "ctrl+shift+enter", edits = true),
    InsertBelow("Insert line below", "ctrl+enter", edits = true),
    FoldAll("Fold all"),
    UnfoldAll("Unfold all"),
    Save("Save file", "ctrl+s"),
    SaveAll("Save all files", "ctrl+shift+s"),
    Format("Format document", "alt+shift+f", edits = true),
    ShowDocumentation("Show documentation"),
    RestartServer("Restart language server");

    fun available(hasDocument: Boolean, readOnly: Boolean): Boolean = when (this) {
        Palette, OpenFile, OpenProject, Settings, ToggleWrap, SaveAll -> true
        else -> hasDocument && !(readOnly && edits)
    }

    fun binding(overrides: Map<String, String>): String {
        return overrides[name]?.let(::normalizeWorkspaceShortcut) ?: defaultBinding
    }
}

private val shortcutKeys = buildMap {
    put(Key.DirectionUp, "up")
    put(Key.DirectionDown, "down")
    put(Key.Tab, "tab")
    put(Key.Enter, "enter")
    val letters = listOf(
        Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M,
        Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z,
    )
    letters.forEachIndexed { index, key -> put(key, ('a' + index).toString()) }

    val functionKeys = listOf(
        Key.F1, Key.F2, Key.F3, Key.F4, Key.F5, Key.F6,
        Key.F7, Key.F8, Key.F9, Key.F10, Key.F11, Key.F12
    )
    functionKeys.forEachIndexed { index, key -> put(key, "f${index + 1}") }
}

private val shortcutModifiers = listOf("ctrl", "alt", "shift")

internal fun normalizeWorkspaceShortcut(input: String): String? {
    if (input.isBlank()) return ""
    val parts = input.lowercase().split('+').map { it.trim() }
    val key = parts.last()
    val modifiers = parts.dropLast(1).map { if (it == "cmd") "ctrl" else it }

    if (
        key !in shortcutKeys.values ||
        modifiers.any { it !in shortcutModifiers } ||
        modifiers.distinct().size != modifiers.size
    ) return null

    val functionKey = key.length > 1 && key.startsWith('f')
    if (!functionKey && "ctrl" !in modifiers && "alt" !in modifiers) return null

    return (shortcutModifiers.filter { it in modifiers } + key).joinToString("+")
}

internal fun KeyEvent.workspaceShortcut(overrides: Map<String, String>): WorkspaceShortcut? =
    workspaceShortcutFor(
        key = key,
        overrides = overrides,
        isCtrlPressed = isCtrlPressed,
        isMetaPressed = isMetaPressed,
        isAltPressed = isAltPressed,
        isShiftPressed = isShiftPressed,
    )

internal fun workspaceShortcutFor(
    key: Key,
    overrides: Map<String, String>,
    isCtrlPressed: Boolean = false,
    isMetaPressed: Boolean = false,
    isAltPressed: Boolean = false,
    isShiftPressed: Boolean = false,
): WorkspaceShortcut? {
    val keyName = shortcutKeys[key] ?: return null
    val binding = buildList {
        if (isCtrlPressed || isMetaPressed) add("ctrl")
        if (isAltPressed) add("alt")
        if (isShiftPressed) add("shift")
        add(keyName)
    }.joinToString("+")
    return WorkspaceShortcut.entries.firstOrNull { it.name in overrides && it.binding(overrides) == binding }
        ?: WorkspaceShortcut.entries.firstOrNull { it.binding(overrides) == binding }
}
