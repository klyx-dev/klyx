package com.klyx.v2.components.palette

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

data class ParsedShortcut(
    val ctrl: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val keyToken: String,
)

fun parseShortcut(raw: String?): ParsedShortcut? {
    if (raw.isNullOrBlank()) return null
    val parts = raw.split('+').map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return null

    var ctrl = false
    var shift = false
    var alt = false
    var keyToken: String? = null

    for (part in parts) {
        when (part.lowercase()) {
            "ctrl", "control", "cmd", "meta" -> ctrl = true
            "shift" -> shift = true
            "alt", "option" -> alt = true
            else -> keyToken = part
        }
    }

    val resolvedKey = keyToken ?: return null
    return ParsedShortcut(
        ctrl = ctrl,
        shift = shift,
        alt = alt,
        keyToken = resolvedKey.lowercase(),
    )
}

internal fun KeyEvent.matchesShortcut(shortcut: ParsedShortcut): Boolean {
    if (type != KeyEventType.KeyDown) return false
    val hasPrimaryCtrl = isCtrlPressed || isMetaPressed
    if (hasPrimaryCtrl != shortcut.ctrl) return false
    if (isShiftPressed != shortcut.shift) return false
    if (isAltPressed != shortcut.alt) return false

    val targetKey = shortcut.keyToken.toComposeKey() ?: return false
    return key == targetKey
}

private fun String.toComposeKey(): Key? = when (this) {
    "a" -> Key.A
    "b" -> Key.B
    "c" -> Key.C
    "d" -> Key.D
    "e" -> Key.E
    "f" -> Key.F
    "g" -> Key.G
    "h" -> Key.H
    "i" -> Key.I
    "j" -> Key.J
    "k" -> Key.K
    "l" -> Key.L
    "m" -> Key.M
    "n" -> Key.N
    "o" -> Key.O
    "p" -> Key.P
    "q" -> Key.Q
    "r" -> Key.R
    "s" -> Key.S
    "t" -> Key.T
    "u" -> Key.U
    "v" -> Key.V
    "w" -> Key.W
    "x" -> Key.X
    "y" -> Key.Y
    "z" -> Key.Z
    "space" -> Key.Spacebar
    "tab" -> Key.Tab
    "enter", "return" -> Key.Enter
    "\\" , "backslash" -> Key.Backslash
    "/" , "slash" -> Key.Slash
    "f1" -> Key.F1
    "f2" -> Key.F2
    "f3" -> Key.F3
    "f4" -> Key.F4
    "f5" -> Key.F5
    "f6" -> Key.F6
    "f7" -> Key.F7
    "f8" -> Key.F8
    "f9" -> Key.F9
    "f10" -> Key.F10
    "f11" -> Key.F11
    "f12" -> Key.F12
    "esc", "escape" -> Key.Escape
    else -> null
}
