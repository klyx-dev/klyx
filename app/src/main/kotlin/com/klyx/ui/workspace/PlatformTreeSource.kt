package com.klyx.ui.workspace

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.webkit.MimeTypeMap
import com.klyx.core.App
import com.klyx.core.io.FileRef
import com.klyx.core.io.SafDocument
import com.klyx.core.io.delete
import com.klyx.core.io.isDirectory
import com.klyx.core.io.list
import com.klyx.core.io.persistPermission
import com.klyx.core.io.toKotlinxIoPath
import com.klyx.ui.workspace.filetree.FileTreeCapabilities
import com.klyx.ui.workspace.filetree.FileTreeEntry
import com.klyx.ui.workspace.filetree.FileTreeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal fun treeSource(root: FileRef): FileTreeSource {
    val uri = (root as? FileRef.Saf)?.uri ?: return LocalFileTreeSource(root)
    return DocumentTreeSource(App.global.get<Context>(), uri)
}

private fun Context.hasGrant(uri: Uri, flag: Int) =
    checkUriPermission(uri, Process.myPid(), Process.myUid(), flag) == PackageManager.PERMISSION_GRANTED

internal fun retainWorkspaceFileAccess(file: FileRef) {
    file.persistPermission()
}

internal class DocumentTreeSource(context: Context, private val tree: Uri) : FileTreeSource {
    private val resolver = context.contentResolver
    private val rootId = SafDocument.documentIdOf(tree, context)

    // These paths are tree keys. A segment encodes an opaque provider ID, never a filesystem name.
    override val root = Path(segment(rootId))
    override val rootEntry by lazy {
        val rootUri = uri(root)
        val metadata = SafDocument.queryMetadata(rootUri, resolver)
        if (metadata != null) flags[root] = metadata.flags
        val displayName = metadata?.displayName
            ?: SafDocument.queryDisplayName(rootUri, resolver)
            ?: ""
        FileTreeEntry(root, isDirectory = true, name = displayName, file = FileRef(rootUri))
    }
    override val rootName get() = rootEntry.name
    private val writable = context.hasGrant(tree, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    private val flags = ConcurrentHashMap<Path, Int>()
    private val mutationLock = Mutex()

    override val capabilities get() = capabilitiesFor(root)

    override fun capabilitiesFor(path: Path): FileTreeCapabilities {
        if (!writable) return FileTreeCapabilities.None
        val supported = flags[path] ?: return FileTreeCapabilities.None
        val create = supported and Document.FLAG_DIR_SUPPORTS_CREATE != 0
        return FileTreeCapabilities(
            createFile = create,
            createDirectory = create,
            rename = supported and Document.FLAG_SUPPORTS_RENAME != 0,
            delete = supported and Document.FLAG_SUPPORTS_DELETE != 0,
            move = supported and Document.FLAG_SUPPORTS_MOVE != 0,
        )
    }

    private fun segment(id: String) = "id-" + Uri.encode(id)
    private fun id(path: Path) = Uri.decode(path.name.removePrefix("id-"))
    private fun uri(path: Path) = DocumentsContract.buildDocumentUriUsingTree(tree, id(path))

    override suspend fun list(directory: Path): List<FileTreeEntry> {
        if (directory == root && !flags.containsKey(root)) {
            SafDocument.queryMetadataAsync(uri(root), resolver)?.let { flags[root] = it.flags }
        }
        val items = checkNotNull(SafDocument.listChildrenAsync(tree, id(directory), resolver)) {
            "Could not list folder contents."
        }
        return items.map { meta ->
            val key = Path(directory, segment(meta.documentId))
            flags[key] = meta.flags
            FileTreeEntry(
                path = key,
                isDirectory = meta.isDirectory,
                name = meta.displayName,
                file = FileRef(uri(key)),
            )
        }
    }

    private fun checkAvailable(parent: Path, name: String) {
        require(name.isNotBlank() && name != "." && name != ".." && '/' !in name && '\\' !in name && '\u0000' !in name) {
            "Enter a single file or folder name."
        }
        check(SafDocument.findChild(tree, id(parent), name, resolver) == null) {
            "An entry named $name already exists."
        }
    }

    private fun resultKey(parent: Path, result: Uri?): Path {
        checkNotNull(result) { "The document provider could not complete the operation." }
        return Path(parent, segment(DocumentsContract.getDocumentId(result)))
    }

    private suspend fun <T> mutate(block: () -> T): T =
        withContext(Dispatchers.IO) { mutationLock.withLock { block() } }

    override suspend fun createFile(parent: Path, name: String): Path {
        val extension = name.substringAfterLast('.', "").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
        return create(parent, name, mime)
    }

    override suspend fun createDirectory(parent: Path, name: String) = create(parent, name, Document.MIME_TYPE_DIR)

    private suspend fun create(parent: Path, name: String, mime: String) = mutate {
        checkAvailable(parent, name)
        val created = DocumentsContract.createDocument(resolver, uri(parent), mime, name)
        SafDocument.invalidate(uri(parent))
        created?.let(SafDocument::invalidate)
        resultKey(parent, created)
    }

    override suspend fun rename(path: Path, newName: String) = mutate {
        val parent = requireNotNull(path.parent) { "Cannot rename the project root." }
        checkAvailable(parent, newName)
        val renamed = DocumentsContract.renameDocument(resolver, uri(path), newName)
        SafDocument.invalidate(uri(path))
        SafDocument.invalidate(uri(parent))
        renamed?.let(SafDocument::invalidate)
        resultKey(parent, renamed)
    }

    override suspend fun move(path: Path, targetDirectory: Path) = mutate {
        val parent = requireNotNull(path.parent) { "Cannot move the project root." }
        if (targetDirectory == parent) return@mutate path
        require(generateSequence(targetDirectory) { it.parent }.none { it == path }) {
            "Cannot move a folder into itself."
        }
        val entryName = checkNotNull(SafDocument.queryDisplayName(uri(path), resolver)) {
            "Could not read entry name."
        }
        checkAvailable(targetDirectory, entryName)
        val moved = DocumentsContract.moveDocument(resolver, uri(path), uri(parent), uri(targetDirectory))
        SafDocument.invalidate(uri(path))
        SafDocument.invalidate(uri(parent))
        SafDocument.invalidate(uri(targetDirectory))
        moved?.let(SafDocument::invalidate)
        resultKey(targetDirectory, moved)
    }

    override suspend fun delete(path: Path): Unit = mutate {
        require(path != root) { "Cannot delete the project root." }
        val target = uri(path)
        check(
            DocumentsContract.deleteDocument(
                resolver,
                target
            )
        ) { "The document provider could not delete this entry." }
        SafDocument.invalidate(target)
        path.parent?.let { SafDocument.invalidate(uri(it)) }
    }
}

internal class LocalFileTreeSource(root: FileRef) : FileTreeSource {
    override val root = root.toKotlinxIoPath()

    override val capabilities = FileTreeCapabilities.All

    private val mutationLock = Mutex()

    override suspend fun createFile(parent: Path, name: String): Path = mutate {
        child(parent, name).also { createEmptyFile(it) }
    }

    override suspend fun createDirectory(parent: Path, name: String): Path = mutate {
        child(parent, name).also { SystemFileSystem.createDirectories(it, mustCreate = true) }
    }

    override suspend fun rename(path: Path, newName: String): Path = mutate {
        val parent = requireNotNull(path.parent) { "Cannot rename the filesystem root." }
        relocate(path, child(parent, newName))
    }

    override suspend fun move(path: Path, targetDirectory: Path): Path = mutate {
        relocate(path, Path(targetDirectory, path.name))
    }

    override suspend fun delete(path: Path) = mutate {
        require(path != root) { "Cannot delete the workspace root." }
        FileRef(path).delete(mustExist = true, recursively = true)
    }

    private fun child(parent: Path, name: String): Path {
        require(name.isNotBlank() && name != "." && name != ".." && '/' !in name && '\\' !in name && '\u0000' !in name) {
            "Enter a single file or folder name."
        }
        check(SystemFileSystem.metadataOrNull(parent)?.isDirectory == true) {
            "Parent folder no longer exists."
        }
        return Path(parent, name)
    }

    private fun relocate(path: Path, destination: Path): Path {
        require(path != root) { "Cannot move the workspace root." }
        if (path == destination) return path
        check(!SystemFileSystem.exists(destination)) { "An entry named ${destination.name} already exists." }
        SystemFileSystem.atomicMove(path, destination)
        return destination
    }

    private suspend fun <T> mutate(action: suspend () -> T): T =
        withContext(Dispatchers.IO) { mutationLock.withLock { action() } }

    override suspend fun list(directory: Path): List<FileTreeEntry> {
        return withContext(Dispatchers.IO) {
            val file = FileRef(directory)
            file.list().map { FileTreeEntry(it.toKotlinxIoPath(), it.isDirectory()) }
        }
    }
}

internal fun createEmptyFile(path: Path) {
    check(File(path.toString()).createNewFile()) { "An entry named ${path.name} already exists." }
}
