package com.klyx

import android.util.Log
import com.klyx.core.App
import com.klyx.core.io.FileRef
import com.klyx.v2.workspace.SessionManager
import com.klyx.v2.workspace.Workspace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

sealed interface DeepLinkTarget {
    data class OpenFile(val file: FileRef) : DeepLinkTarget
    data class OpenProject(val root: FileRef) : DeepLinkTarget
}

/** createFile must exclusively create an empty file, including when a second request races it. */
fun handleDeepLink(url: String, createFile: (String) -> Boolean) {
    val app = App.global
    app.backgroundScope.launch {
        try {
            val target = resolveDeepLink(url, createFile) ?: return@launch
            app.get<SessionManager>().restoreIfNeeded()
            val workspace = app.get<Workspace>()
            when (target) {
                is DeepLinkTarget.OpenFile -> {
                    workspace.openFile(target.file, select = true, preview = false)
                }

                is DeepLinkTarget.OpenProject -> {
                    withContext(Dispatchers.Main.immediate) {
                        workspace.setProject(target.root)
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w("DeepLink", "Could not open the requested path", failure)
        }
    }
}

internal fun resolveDeepLink(url: String, createFile: (String) -> Boolean): DeepLinkTarget? {
    val create = when (url.substringBefore('?')) {
        "klyx://open" -> false
        "klyx://new" -> true
        else -> return null
    }
    val query = url.substringAfter('?', "").substringBefore('#')
    val encoded = query.split('&').singleOrNull { it.startsWith("path=") } ?: return null
    val path = decodeQueryValue(encoded.removePrefix("path=")) ?: return null
    if (path.isEmpty() || '\u0000' in path) return null

    val target = Path(path)
    if (!target.isAbsolute || (create && !createFile(path))) return null
    val metadata = SystemFileSystem.metadataOrNull(target) ?: return null
    val file = FileRef(path)
    return when {
        metadata.isRegularFile -> DeepLinkTarget.OpenFile(file)
        !create && metadata.isDirectory -> DeepLinkTarget.OpenProject(file)
        else -> null
    }
}

private fun decodeQueryValue(value: String): String? {
    val input = value.replace('+', ' ').encodeToByteArray()
    val output = ByteArray(input.size)
    var read = 0
    var written = 0
    while (read < input.size) {
        if (input[read] == '%'.code.toByte()) {
            if (read + 2 >= input.size) return null
            val high = input[++read].toInt().toChar().digitToIntOrNull(16) ?: return null
            val low = input[++read].toInt().toChar().digitToIntOrNull(16) ?: return null
            output[written++] = (high * 16 + low).toByte()
            read++
        } else {
            output[written++] = input[read++]
        }
    }
    return output.decodeToString(endIndex = written)
}
