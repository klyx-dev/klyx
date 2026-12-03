package com.klyx.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

enum class SettingsCategory(val title: String, val description: String, val icon: ImageVector) {
    General("General", "Startup and application behavior", Icons.Outlined.Settings),
    Appearance("Appearance", "Theme and interface", Icons.Outlined.Palette),
    Editor("Editor", "Typography and editing", Icons.Outlined.Code),
    Workspace("Files & Workspace", "Tabs, files and saving", Icons.Outlined.FolderOpen),
    LanguageServers("Language Servers", "Completion and diagnostics", Icons.Outlined.Dns),
    Keybindings("Keyboard Shortcuts", "Keyboard controls", Icons.Outlined.Keyboard),
    About("About", "Version and project information", Icons.Outlined.Info),
}
