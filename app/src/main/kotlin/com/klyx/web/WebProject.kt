package com.klyx.web

import com.klyx.core.io.FileRef
import com.klyx.core.io.exists
import com.klyx.core.io.name
import com.klyx.core.io.parent
import com.klyx.core.io.path
import com.klyx.core.io.resolve
import com.klyx.v2.workspace.EditorTab
import com.klyx.v2.workspace.Workspace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val EditorTab.isWebFile: Boolean
    get() = title.substringAfterLast('.', "").lowercase() in listOf("html", "htm", "css", "js", "mjs")

internal data class PreviewSite(
    val root: FileRef?,
    val entry: FileRef,
    val filename: String,
    val buffers: Map<String, String>,
)

internal suspend fun Workspace.previewSite(tab: EditorTab): PreviewSite {
    val file = requireNotNull(tab.file) { "Save this file before previewing it." }
    val activeRoot = projectRoot
    val tabTitle = tab.title
    val dirtyBuffers = withContext(Dispatchers.Main.immediate) {
        buildMap {
            for (openTab in tabs) {
                val openFile = openTab.file ?: continue
                if (openTab.isDirty && openTab.isWebFile) {
                    put(openFile.path, openTab.state.text)
                }
            }
        }
    }
    return withContext(Dispatchers.IO) {
        val html = tabTitle.substringAfterLast('.').lowercase() in listOf("html", "htm")
        val root = when {
            !html -> activeRoot ?: file.parent()
            activeRoot != null && file.path == activeRoot.resolve(tabTitle).path -> activeRoot
            else -> file.parent()
        }
        val entry = if (html) file else {
            val index = root?.resolve("index.html")
            check(index != null && index.exists()) { "Open the HTML page you want to preview." }
            index
        }
        PreviewSite(root, entry, entry.name, dirtyBuffers)
    }
}

internal fun validAssetSegment(part: String) =
    part.isNotBlank() && !part.startsWith('.') && part.none { it == '/' || it == '\\' || it.isISOControl() }

internal fun webMimeType(filename: String): String? = when (filename.substringAfterLast('.', "").lowercase()) {
    "html", "htm" -> "text/html"
    "css" -> "text/css"
    "js", "mjs" -> "text/javascript"
    "json" -> "application/json"
    "svg" -> "image/svg+xml"
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "ico" -> "image/x-icon"
    "woff" -> "font/woff"
    "woff2" -> "font/woff2"
    "ttf" -> "font/ttf"
    else -> null
}
