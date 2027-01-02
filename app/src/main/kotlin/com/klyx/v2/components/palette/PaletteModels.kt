package com.klyx.v2.components.palette

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.klyx.core.action.ActionMeta
import com.klyx.v2.icons.FolderOpen

enum class PaletteMode(val prefix: String, val label: String, val placeholder: String) {
    Commands(">", "Commands", "Search commands"),
    Files("", "Files", "Open file by name"),
    Symbols("@", "Symbols", "Go to symbol"),
    Line(":", "Line", "Go to line number"),
    Text("/", "Text", "Search in project");

    companion object {
        fun fromQuery(raw: String): Pair<PaletteMode, String> = when {
            raw.startsWith(">") -> Commands to raw.drop(1).trimStart()
            raw.startsWith("@") -> Symbols to raw.drop(1).trimStart()
            raw.startsWith(":") -> Line to raw.drop(1).trimStart()
            raw.startsWith("/") -> Text to raw.drop(1).trimStart()
            else -> Files to raw
        }
    }
}

@Immutable
data class PaletteItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val category: String = "General",
    val shortcut: String? = null,
    val icon: ImageVector = Icons.Outlined.Search,
    val keywords: List<String> = emptyList(),
    val onSelect: () -> Unit,
) {
    companion object {
        fun fromAction(
            meta: ActionMeta,
            shortcut: String? = meta.defaultShortcut,
            onSelect: () -> Unit,
        ) = PaletteItem(
            id = meta.id,
            title = meta.title,
            subtitle = meta.description,
            category = meta.category,
            shortcut = shortcut,
            icon = resolveActionIcon(meta.icon, meta.id),
            keywords = meta.keywords,
            onSelect = onSelect,
        )
    }
}

fun resolveActionIcon(iconKey: String?, fallbackId: String): ImageVector =
    when (iconKey?.lowercase()) {
        "folder", "open" -> FolderOpen
        "file", "document" -> Icons.Outlined.Description
        "newfile", "add" -> Icons.AutoMirrored.Outlined.NoteAdd
        "save" -> Icons.Outlined.Save
        "saveall" -> Icons.Outlined.SaveAs
        "settings", "preferences" -> Icons.Outlined.Settings
        "terminal" -> Icons.Outlined.Terminal
        "wrap" -> Icons.AutoMirrored.Outlined.WrapText
        "run", "play" -> Icons.Outlined.PlayArrow
        "symbol", "code" -> Icons.Outlined.Code
        "line" -> Icons.Outlined.FormatListNumbered
        "search" -> Icons.Outlined.Search
        "find" -> Icons.Outlined.FindReplace
        "split" -> Icons.Outlined.VerticalSplit
        "close" -> Icons.Outlined.Close
        "arrowforward", "next" -> Icons.AutoMirrored.Outlined.ArrowForward
        "arrowback", "previous" -> Icons.AutoMirrored.Outlined.ArrowBack
        "undo" -> Icons.AutoMirrored.Outlined.Undo
        "redo" -> Icons.AutoMirrored.Outlined.Redo
        "selectall" -> Icons.Outlined.SelectAll
        "copy" -> Icons.Outlined.ContentCopy
        "cut" -> Icons.Outlined.ContentCut
        "paste" -> Icons.Outlined.ContentPaste
        "foldall" -> Icons.Outlined.UnfoldLess
        "unfoldall" -> Icons.Outlined.UnfoldMore
        "completion", "autocomplete" -> Icons.Outlined.AutoAwesome
        "findnext" -> Icons.Outlined.ArrowDownward
        "findprevious" -> Icons.Outlined.ArrowUpward
        "clearsearch" -> Icons.Outlined.SearchOff
        "format" -> Icons.AutoMirrored.Outlined.FormatAlignLeft
        "refresh", "restart" -> Icons.Outlined.Refresh
        else -> when {
            fallbackId.startsWith("file.") -> Icons.Outlined.Description
            fallbackId.contains("save", ignoreCase = true) -> Icons.Outlined.Save
            fallbackId.contains("wrap", ignoreCase = true) -> Icons.AutoMirrored.Outlined.WrapText
            fallbackId.contains("terminal", ignoreCase = true) -> Icons.Outlined.Terminal
            fallbackId.contains("settings", ignoreCase = true) -> Icons.Outlined.Settings
            else -> Icons.Outlined.Code
        }
    }
