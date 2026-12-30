package com.klyx.web

import com.klyx.runtime.workspace.Document
import com.klyx.runtime.workspace.DocumentLocation
import com.klyx.runtime.workspace.Workspace
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.parent
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.resolve
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

val Document.isWebFile: Boolean
    get() = name.substringAfterLast('.', "").lowercase() in listOf("html", "htm", "css", "js", "mjs")

internal data class PreviewSite(
    val root: PlatformFile?,
    val entry: PlatformFile,
    val filename: String,
    val buffers: Map<String, String>,
)

internal suspend fun Workspace.previewSite(document: Document): PreviewSite = withContext(Dispatchers.IO) {
    val file = resolve(document)
    val project = (document.location as? DocumentLocation.Project)?.let { projects.value[it.projectId] }
    val html = document.name.substringAfterLast('.').lowercase() in listOf("html", "htm")
    val root = when {
        !html -> project?.root ?: file.parent()
        project != null && file.path == project.root.resolve(document.name).path -> project.root
        else -> file.parent()
    }
    val entry = if (html) file else {
        val index = root?.resolve("index.html")
        check(index != null && index.exists()) { "Open the HTML page you want to preview." }
        index
    }
    val open = documents.value
    val changes = buildMap {
        for ([id, buffer] in buffers.value) {
            val doc = open[id] ?: continue
            if (buffer.isDirty && doc.isWebFile) put(resolve(doc).path, buffer.text)
        }
    }
    PreviewSite(root, entry, entry.name, changes)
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
