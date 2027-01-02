package com.klyx.v2.lsp

import androidx.compose.runtime.Immutable
import com.klyx.core.io.FileRef
import com.klyx.core.settings.CustomLspServer
import com.klyx.core.utils.actualUri
import java.io.File
import java.net.URI

enum class LspTransport {
    Auto,
    TcpSocket,
    Termux,
}

@Immutable
data class LspServerSpec(
    val languageId: String,
    val extensions: Set<String>,
    val command: String,
    val args: List<String> = emptyList(),
    val transport: LspTransport = LspTransport.Auto,
    val host: String = "127.0.0.1",
    val port: Int = 0,
    val supportsContentOnly: Boolean = false,
) {
    fun effectivePort(): Int = if (port > 0) port else defaultPortFor(languageId)
}

@Immutable
sealed interface LspStatus {
    data object Stopped : LspStatus
    data object Starting : LspStatus
    data class Running(val serverName: String? = null) : LspStatus
    data class Failed(val reason: String) : LspStatus
}

@Immutable
data class LspProgress(
    val token: String,
    val title: String,
    val message: String? = null,
    val percentage: Int? = null,
)

@Immutable
data class LspLocation(
    val uri: String,
    val line: Int,
    val column: Int,
)

@Immutable
data class LspLocationListState(
    val title: String,
    val locations: List<LspLocation>,
)

@Immutable
data class LspSymbolItem(
    val name: String,
    val detail: String? = null,
    val kindName: String,
    val depth: Int,
    val line: Int,
    val column: Int,
)

@Immutable
data class LspSymbolSheetState(
    val fileTitle: String,
    val symbols: List<LspSymbolItem>,
)

@Immutable
data class LspRenameSheetState(
    val uri: String,
    val line: Int,
    val column: Int,
    val currentName: String,
)

internal fun defaultPortFor(languageId: String): Int = when (languageId.lowercase()) {
    "rust" -> 9257
    "c", "cpp" -> 9258
    "kotlin" -> 9259
    "python" -> 9260
    "go" -> 9261
    "typescript", "javascript" -> 9262
    "json" -> 9263
    "lua" -> 9264
    "bash" -> 9265
    "yaml" -> 9266
    else -> 9200 + (languageId.hashCode().and(0x7fff) % 500)
}

object LspRegistry {
    private val defaults: List<LspServerSpec> = listOf(
        LspServerSpec(
            languageId = "rust",
            extensions = setOf("rs"),
            command = "rust-analyzer",
        ),
        LspServerSpec(
            languageId = "c",
            extensions = setOf("c", "h"),
            command = "clangd",
        ),
        LspServerSpec(
            languageId = "cpp",
            extensions = setOf("cpp", "hpp", "cc", "cxx", "hxx"),
            command = "clangd",
        ),
        LspServerSpec(
            languageId = "kotlin",
            extensions = setOf("kt", "kts"),
            command = "kotlin-lsp",
        ),
        LspServerSpec(
            languageId = "python",
            extensions = setOf("py", "pyi"),
            command = "pyright-langserver",
            args = listOf("--stdio"),
        ),
        LspServerSpec(
            languageId = "typescript",
            extensions = setOf("ts", "tsx", "mts", "cts"),
            command = "vtsls",
            args = listOf("--stdio"),
        ),
        LspServerSpec(
            languageId = "javascript",
            extensions = setOf("js", "jsx", "mjs", "cjs"),
            command = "vtsls",
            args = listOf("--stdio"),
        ),
        LspServerSpec(
            languageId = "go",
            extensions = setOf("go"),
            command = "gopls",
        ),
        LspServerSpec(
            languageId = "json",
            extensions = setOf("json", "jsonc"),
            command = "vscode-json-language-server",
            args = listOf("--stdio"),
            supportsContentOnly = true,
        ),
        LspServerSpec(
            languageId = "lua",
            extensions = setOf("lua"),
            command = "lua-language-server",
        ),
        LspServerSpec(
            languageId = "bash",
            extensions = setOf("sh", "bash", "zsh"),
            command = "bash-language-server",
            args = listOf("start"),
        ),
        LspServerSpec(
            languageId = "yaml",
            extensions = setOf("yaml", "yml"),
            command = "yaml-language-server",
            args = listOf("--stdio"),
            supportsContentOnly = true,
        ),
    )

    private val customById = LinkedHashMap<String, LspServerSpec>()

    @Synchronized
    fun replaceCustomServers(servers: List<CustomLspServer>) {
        customById.clear()
        servers.forEach { custom ->
            val id = custom.languageId.trim().lowercase()
            if (id.isEmpty()) return@forEach
            val exts = custom.extensions
                .map { it.trim().trimStart('.').lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
            customById[id] = LspServerSpec(
                languageId = id,
                extensions = exts,
                command = custom.command.trim(),
                args = custom.args,
                transport = if (custom.manualSocket) LspTransport.TcpSocket else LspTransport.Auto,
                port = custom.port,
                supportsContentOnly = custom.supportsContentOnly,
            )
        }
    }

    @Synchronized
    fun allSpecs(): List<LspServerSpec> {
        val merged = LinkedHashMap<String, LspServerSpec>()
        defaults.forEach { merged[it.languageId] = it }
        customById.forEach { (val key, val value) -> merged[key] = value }
        return merged.values.toList()
    }

    @Synchronized
    fun specForLanguage(languageId: String): LspServerSpec? {
        val id = languageId.lowercase()
        return customById[id] ?: defaults.firstOrNull { it.languageId == id }
    }

    @Synchronized
    fun specForFileName(fileName: String): LspServerSpec? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) return null
        return customById.values.firstOrNull { ext in it.extensions }
            ?: defaults.firstOrNull { ext in it.extensions }
    }

    fun languageIdForFile(fileName: String): String =
        specForFileName(fileName)?.languageId ?: when (fileName.substringAfterLast('.', "").lowercase()) {
            "md", "markdown" -> "markdown"
            "html", "htm" -> "html"
            "css" -> "css"
            "xml" -> "xml"
            "toml" -> "toml"
            "java" -> "java"
            else -> "plaintext"
        }
}

internal fun fileToRfcUri(file: File): String =
    URI("file", "", file.path, null).toASCIIString()

internal fun fileToLspUri(file: FileRef): String = when (file) {
    is FileRef.Local -> fileToRfcUri(file.file)
    is FileRef.Saf -> {
        val resolved = file.actualUri()
        if (resolved.startsWith("file:")) {
            runCatching { fileToRfcUri(File(URI(resolved))) }.getOrDefault(resolved)
        } else {
            resolved
        }
    }
}

internal fun normalizeLspUri(raw: String): String = runCatching {
    val parsed = URI(raw)
    if (parsed.scheme.equals("file", ignoreCase = true)) {
        fileToRfcUri(File(parsed).canonicalFile)
    } else {
        raw
    }
}.getOrDefault(raw)
