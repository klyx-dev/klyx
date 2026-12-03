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
import com.klyx.ui.workspace.filetree.FileTreeCapabilities
import com.klyx.ui.workspace.filetree.FileTreeEntry
import com.klyx.ui.workspace.filetree.FileTreeSource
import io.github.vinceglb.filekit.AndroidFile
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.PlatformFile
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path

internal actual fun platformTreeSource(root: PlatformFile): FileTreeSource {
    val uri = (root.androidFile as? AndroidFile.UriWrapper)?.uri ?: return LocalFileTreeSource(root)
    return DocumentTreeSource(App.global.get<Context>(), uri)
}

private fun Context.hasGrant(uri: Uri, flag: Int) =
    checkUriPermission(uri, Process.myPid(), Process.myUid(), flag) == PackageManager.PERMISSION_GRANTED

internal actual fun retainWorkspaceFileAccess(file: PlatformFile) {
    val uri = (file.androidFile as? AndroidFile.UriWrapper)?.uri ?: return
    val context = App.global.get<Context>()
    val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
    val write = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    val flags = if (context.hasGrant(uri, write)) read or write else read
    context.contentResolver.takePersistableUriPermission(uri, flags)
}

internal class DocumentTreeSource(context: Context, private val tree: Uri) : FileTreeSource {
    private val resolver = context.contentResolver
    private val rootId = if (DocumentsContract.isDocumentUri(context, tree)) {
        DocumentsContract.getDocumentId(tree)
    } else {
        DocumentsContract.getTreeDocumentId(tree)
    }

    // These paths are tree keys. A segment encodes an opaque provider ID, never a filesystem name.
    override val root = Path(segment(rootId))
    override val rootEntry by lazy {
        val file = PlatformFile(uri(root))
        FileTreeEntry(root, isDirectory = true, name = file.name, file = file)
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

    override suspend fun list(directory: Path): List<FileTreeEntry> = withContext(Dispatchers.IO) {
        if (directory == root) {
            val columns = arrayOf(Document.COLUMN_FLAGS)
            resolver.query(uri(root), columns, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) flags[root] = cursor.getInt(cursor.getColumnIndexOrThrow(Document.COLUMN_FLAGS))
            }
        }
        children(directory)
    }

    private fun children(parent: Path): List<FileTreeEntry> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id(parent))
        val columns = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_FLAGS,
        )
        val cursor = checkNotNull(resolver.query(childrenUri, columns, null, null, null)) {
            "Could not list folder contents."
        }
        return cursor.use {
            val idIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
            val flagsIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_FLAGS)
            buildList {
                while (cursor.moveToNext()) {
                    val key = Path(parent, segment(cursor.getString(idIndex)))
                    flags[key] = cursor.getInt(flagsIndex)
                    add(
                        FileTreeEntry(
                            path = key,
                            isDirectory = cursor.getString(mimeIndex) == Document.MIME_TYPE_DIR,
                            name = cursor.getString(nameIndex),
                            file = PlatformFile(uri(key)),
                        )
                    )
                }
            }
        }
    }

    private fun checkAvailable(parent: Path, name: String) {
        require(name.isNotBlank() && name != "." && name != ".." && '/' !in name && '\\' !in name && '\u0000' !in name) {
            "Enter a single file or folder name."
        }
        check(children(parent).none { it.name == name }) { "An entry named $name already exists." }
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
        resultKey(parent, DocumentsContract.createDocument(resolver, uri(parent), mime, name))
    }

    override suspend fun rename(path: Path, newName: String) = mutate {
        val parent = requireNotNull(path.parent) { "Cannot rename the project root." }
        checkAvailable(parent, newName)
        resultKey(parent, DocumentsContract.renameDocument(resolver, uri(path), newName))
    }

    override suspend fun move(path: Path, targetDirectory: Path) = mutate {
        val parent = requireNotNull(path.parent) { "Cannot move the project root." }
        if (targetDirectory == parent) return@mutate path
        require(generateSequence(targetDirectory) { it.parent }.none { it == path }) {
            "Cannot move a folder into itself."
        }
        val entry = children(parent).first { it.path == path }
        checkAvailable(targetDirectory, entry.name)
        resultKey(targetDirectory, DocumentsContract.moveDocument(resolver, uri(path), uri(parent), uri(targetDirectory)))
    }

    override suspend fun delete(path: Path) = mutate {
        require(path != root) { "Cannot delete the project root." }
        check(DocumentsContract.deleteDocument(resolver, uri(path))) { "The document provider could not delete this entry." }
    }
}
