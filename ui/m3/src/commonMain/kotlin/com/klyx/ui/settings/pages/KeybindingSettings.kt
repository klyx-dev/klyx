package com.klyx.ui.settings.pages

import com.klyx.runtime.settings.Settings
import com.klyx.ui.settings.components.SettingsPageScope
import com.klyx.ui.settings.components.ShortcutSetting
import com.klyx.ui.workspace.WorkspaceShortcut

internal fun SettingsPageScope.keybindingSettings(s: Settings, update: ((Settings) -> Settings) -> Unit) {
    group("Workspace commands") {
        WorkspaceShortcut.entries.forEach { shortcut ->
            custom(shortcut.title) {
                ShortcutSetting(shortcut, s.keybindings) { binding ->
                    update {
                        val keybindings = if (binding == shortcut.binding(emptyMap())) {
                            it.keybindings - shortcut.name
                        } else {
                            it.keybindings + (shortcut.name to binding)
                        }
                        it.copy(keybindings = keybindings)
                    }
                }
            }
        }
    }
}
