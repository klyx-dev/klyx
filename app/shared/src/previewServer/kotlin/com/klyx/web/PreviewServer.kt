package com.klyx.web

import com.klyx.core.utils.isFileUri
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.isRegularFile
import io.github.vinceglb.filekit.list
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.readString
import io.github.vinceglb.filekit.source
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import io.ktor.server.application.ApplicationCall
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.io.asInputStream
import kotlinx.io.buffered

private const val loopback = "127.0.0.1"

internal suspend fun servePreview(
    site: PreviewSite,
    inspector: ByteArray?,
    onReady: suspend (String) -> Unit,
) {
    val token = UUID.randomUUID().toString()
    val server = embeddedServer(CIO, host = loopback, port = 0) {
        routing {
            get("/$token/{path...}") {
                val parts = call.parameters.getAll("path").orEmpty().ifEmpty { listOf("index.html") }
                call.response.header(HttpHeaders.CacheControl, "no-store")
                call.response.header("Referrer-Policy", "no-referrer")
                call.response.header("X-Content-Type-Options", "nosniff")
                call.response.header("X-Frame-Options", "DENY")
                if (inspector != null && parts == listOf(".inspector.js")) {
                    call.respondBytes(inspector, ContentType.Application.JavaScript)
                    return@get
                }
                val mime = webMimeType(parts.last())
                val file = if (mime != null) withContext(Dispatchers.IO) { site.asset(parts) } else null
                if (file == null || mime == null) {
                    call.respond(HttpStatusCode.NotFound)
                    return@get
                }
                val eval = if (inspector == null) "" else " 'unsafe-eval'"
                call.response.header(
                    "Content-Security-Policy",
                    "default-src 'self' data: blob:; script-src 'self' 'unsafe-inline'$eval; " +
                            "style-src 'self' 'unsafe-inline'; object-src 'none'; form-action 'none'; worker-src 'none'"
                )
                call.sendAsset(file, mime, site.buffers[file.path], if (inspector != null) token else null)
            }
        }
    }
    try {
        withContext(Dispatchers.IO) { server.startSuspend() }
        val port = server.engine.resolvedConnectors().single().port
        onReady("http://$loopback:$port/$token/${site.filename.encodeURLPathPart()}")
    } finally {
        withContext(NonCancellable + Dispatchers.IO) { server.stopSuspend(0, 1000) }
    }
}

private suspend fun ApplicationCall.sendAsset(file: PlatformFile, mime: String, edits: String?, token: String?) {
    val type = ContentType.parse(mime)
    when {
        mime == "text/html" && token != null -> {
            val html = edits ?: withContext(Dispatchers.IO) { file.readString() }
            val scripts = """<script src="/$token/.inspector.js"></script>"""
            val insertion =
                Regex("""(?i)<head(?:\s[^>]*)?>""").find(html) ?: Regex("""(?i)<!doctype[^>]*>""").find(html)
            val offset = insertion?.range?.last?.plus(1) ?: 0
            respondText(html.replaceRange(offset, offset, scripts), type)
        }

        edits != null -> respondText(edits, type)
        else -> respondOutputStream(type) {
            withContext(Dispatchers.IO) {
                file.source().buffered().asInputStream().use { it.copyTo(this@respondOutputStream) }
            }
        }
    }
}

private fun PreviewSite.asset(parts: List<String>): PlatformFile? {
    if (parts == listOf(filename)) return entry
    var directory = root ?: return null
    val base = if (directory.isFileUri()) File(directory.path).canonicalFile else null
    for (part in parts) {
        if (!validAssetSegment(part)) return null
        directory = directory.list().firstOrNull { it.name == part } ?: return null
        if (base != null && !File(directory.path).canonicalFile.startsWith(base)) return null
    }
    return directory.takeIf { it.isRegularFile() }
}
