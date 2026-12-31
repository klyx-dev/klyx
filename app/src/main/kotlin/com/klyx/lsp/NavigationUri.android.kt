package com.klyx.lsp

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.klyx.core.App
import com.klyx.core.io.FilePickers
import com.klyx.core.io.FileRef
import com.klyx.core.io.isRegularFile
import com.klyx.core.io.persistPermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@SuppressLint("UseKtx")
fun fileForNavigationUri(uri: String): FileRef? {
    val parsed = Uri.parse(uri)
    return when (parsed.scheme) {
        "content" -> FileRef(parsed)
        "file" -> parsed.path?.let { FileRef(it) }
        else -> null
    }
}

private const val termuxAuthority = "com.termux.documents"

@SuppressLint("UseKtx", "SdCardPath")
internal suspend fun resolveDefinitionAccess(uri: String, roots: List<FileRef>): FileRef? {
    val target = Uri.parse(uri)
    if (target.scheme != "file" || !target.authority.isNullOrEmpty()) return null
    val path = target.path ?: return null

    termuxRelativePath(termuxPrefix, path)?.let {
        return readTermuxDefinition(it)
    }

    val home = "/data/data/com.termux/files/home"
    val homeRelative = termuxRelativePath(home, path) ?: return null

    fun resolveTree(tree: Uri): FileRef? {
        if (tree.authority != termuxAuthority || !DocumentsContract.isTreeUri(tree)) return null
        val root = DocumentsContract.getTreeDocumentId(tree)
        val relative = termuxRelativePath(root, path) ?: return null
        val document = DocumentsContract.buildDocumentUriUsingTree(tree, root.trimEnd('/') + "/" + relative)
        return FileRef(document).takeIf { runCatching { it.isRegularFile() }.getOrDefault(false) }
    }

    val resolver = App.global.get<Context>().contentResolver
    val existing = roots.mapNotNull {
        (it as? FileRef.Saf)?.uri
    } + resolver.persistedUriPermissions
        .filter { it.isReadPermission }
        .map { it.uri }

    existing
        .distinct()
        .forEach {
            resolveTree(it)?.let { file -> return file }
        }

    val selected = withContext(Dispatchers.Main) {
        val parent = home + "/" + homeRelative.substringBeforeLast('/', "")
        val initial = DocumentsContract.buildDocumentUri(termuxAuthority, parent.trimEnd('/'))
        FilePickers.openDirectoryPicker(initialDirectory = FileRef(initial))
    } ?: return null

    val tree = (selected as? FileRef.Saf)?.uri ?: return null
    val file = resolveTree(tree) ?: return null
    selected.persistPermission()
    return file
}
