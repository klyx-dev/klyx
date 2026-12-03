package com.klyx.ui.workspace

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key

internal enum class WorkspaceShortcut(val title: String, private val defaultBinding: String = "") {
    Save("Save file", "ctrl+s"),
    SaveAll("Save all files", "ctrl+shift+s"),
    Format("Format document"),
    ShowDocumentation("Show documentation"),
    RestartServer("Restart language server");

    fun binding(overrides: Map<String, String>): String {
        return overrides[name]?.let(::normalizeWorkspaceShortcut) ?: defaultBinding
    }
}

private val shortcutKeys = buildMap {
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

    if (key.length == 1 && "ctrl" !in modifiers && "alt" !in modifiers) return null

    return (shortcutModifiers.filter { it in modifiers } + key).joinToString("+")
}

internal fun KeyEvent.workspaceShortcut(overrides: Map<String, String>): WorkspaceShortcut? {
    val keyName = shortcutKeys[key] ?: return null
    val binding = buildList {
        if (isCtrlPressed || isMetaPressed) add("ctrl")
        if (isAltPressed) add("alt")
        if (isShiftPressed) add("shift")
        add(keyName)
    }.joinToString("+")
    return WorkspaceShortcut.entries.firstOrNull { it.binding(overrides) == binding }
}
