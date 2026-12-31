package com.klyx.core.io

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.DocumentsContract
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import com.klyx.core.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.io.RawSink
import kotlinx.io.RawSource
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.io.File
import java.io.FileNotFoundException

object FileRefSerializer : KSerializer<FileRef> {
    override val descriptor = PrimitiveSerialDescriptor("FileRef", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: FileRef) {
        encoder.encodeString(value.path)
    }

    override fun deserialize(decoder: Decoder): FileRef {
        return FileRef(decoder.decodeString())
    }
}

@Serializable(with = FileRefSerializer::class)
sealed class FileRef {
    data class Local(val file: File) : FileRef() {
        override fun toString(): String = file.path
    }

    data class Saf(val uri: Uri) : FileRef() {
        override fun toString(): String = uri.toString()
    }

    companion object {
        operator fun invoke(file: File): FileRef = Local(file)

        operator fun invoke(uri: Uri): FileRef =
            if (uri.scheme == "file" && uri.path != null) {
                Local(File(uri.path!!))
            } else {
                Saf(uri)
            }

        operator fun invoke(path: String): FileRef = when {
            path.startsWith("content://") -> Saf(Uri.parse(path))
            path.startsWith("file://") -> Local(File(Uri.parse(path).path ?: path))
            else -> Local(File(path))
        }

        operator fun invoke(path: Path): FileRef = invoke(path.toString())
    }
}

val FileRef.path: String
    get() = when (this) {
        is FileRef.Local -> file.path
        is FileRef.Saf -> uri.toString()
    }

val FileRef.name: String
    get() = when (this) {
        is FileRef.Local -> file.name
        is FileRef.Saf -> SafDocument.queryDisplayName(uri) ?: ""
    }

fun FileRef.parent(): FileRef? = when (this) {
    is FileRef.Local -> file.parentFile?.let(FileRef::Local)
    is FileRef.Saf -> SafDocument.parentUri(uri)?.let(FileRef::Saf)
}

fun FileRef.exists(): Boolean = when (this) {
    is FileRef.Local -> file.exists()
    is FileRef.Saf -> SafDocument.exists(uri)
}

fun FileRef.isDirectory(): Boolean = when (this) {
    is FileRef.Local -> file.isDirectory
    is FileRef.Saf -> SafDocument.queryMimeType(uri) == DocumentsContract.Document.MIME_TYPE_DIR
}

fun FileRef.isRegularFile(): Boolean = when (this) {
    is FileRef.Local -> file.isFile
    is FileRef.Saf -> {
        val mime = SafDocument.queryMimeType(uri)
        mime != null && mime != DocumentsContract.Document.MIME_TYPE_DIR
    }
}

fun FileRef.resolve(relative: String): FileRef = when (this) {
    is FileRef.Local -> FileRef(File(file, relative))
    is FileRef.Saf -> FileRef(SafDocument.childUri(uri, relative))
}

fun FileRef.findChild(displayName: String): FileRef? = when (this) {
    is FileRef.Local -> File(file, displayName).takeIf { it.exists() }?.let(FileRef::Local)
    is FileRef.Saf -> {
        if (!DocumentsContract.isTreeUri(uri)) null
        else {
            val parentId = SafDocument.documentIdOf(uri)
            val meta = SafDocument.findChild(uri, parentId, displayName) ?: return null
            FileRef(DocumentsContract.buildDocumentUriUsingTree(uri, meta.documentId))
        }
    }
}

/**
 * Returns `true` if any direct child matches one of [names].
 */
fun FileRef.hasAnyChild(names: Set<String>): Boolean = when (this) {
    is FileRef.Local -> names.any { File(file, it).exists() }
    is FileRef.Saf -> {
        if (!DocumentsContract.isTreeUri(uri)) false
        else SafDocument.hasAnyChild(uri, SafDocument.documentIdOf(uri), names)
    }
}

fun FileRef.list(): List<FileRef> = when (this) {
    is FileRef.Local -> file.listFiles()?.map(FileRef::Local).orEmpty()
    is FileRef.Saf -> {
        if (!DocumentsContract.isTreeUri(uri)) emptyList()
        else {
            val parentId = SafDocument.documentIdOf(uri)
            SafDocument.listChildren(uri, parentId)?.map { meta ->
                FileRef(DocumentsContract.buildDocumentUriUsingTree(uri, meta.documentId))
            }.orEmpty()
        }
    }
}

fun FileRef.source(): RawSource = when (this) {
    is FileRef.Local -> file.inputStream().asSource()
    is FileRef.Saf -> {
        val stream = SafDocument.resolver().openInputStream(uri)
            ?: throw FileNotFoundException("Could not open input stream for $uri")
        stream.asSource()
    }
}

fun FileRef.sink(mode: String = "wt"): RawSink = when (this) {
    is FileRef.Local -> file.outputStream().asSink()
    is FileRef.Saf -> {
        val stream = SafDocument.resolver().openOutputStream(uri, mode)
            ?: throw FileNotFoundException("Could not open output stream for $uri")
        stream.asSink()
    }
}

suspend fun FileRef.readString(): String = withContext(Dispatchers.IO) {
    currentCoroutineContext().ensureActive()
    when (this@readString) {
        is FileRef.Local -> file.readText()
        is FileRef.Saf -> source().buffered().use { it.readString() }
    }
}

suspend fun FileRef.writeString(string: String) = withContext(Dispatchers.IO) {
    currentCoroutineContext().ensureActive()
    when (this@writeString) {
        is FileRef.Local -> file.writeText(string)
        is FileRef.Saf -> {
            sink().buffered().use { it.writeString(string) }
            SafDocument.invalidate(uri)
        }
    }
}

fun FileRef.createDirectories(mustCreate: Boolean = false) {
    when (this) {
        is FileRef.Local -> {
            if (file.exists()) {
                if (mustCreate) error("Directory already exists: ${file.path}")
                return
            }
            if (!file.mkdirs() && !file.isDirectory) {
                error("Could not create directory: ${file.path}")
            }
        }

        is FileRef.Saf -> {
            error("Use DocumentsContract.createDocument for SAF directories: $uri")
        }
    }
}

suspend fun FileRef.delete(mustExist: Boolean = true, recursively: Boolean = false) = withContext(Dispatchers.IO) {
    currentCoroutineContext().ensureActive()
    when (this@delete) {
        is FileRef.Local -> deleteLocalFile(file, mustExist, recursively)
        is FileRef.Saf -> {
            val target = SafDocument.normalizeDocumentUri(uri)
            val deleted = DocumentsContract.deleteDocument(SafDocument.resolver(), target)
            SafDocument.invalidate(target)
            if (!deleted && mustExist) {
                error("Could not delete document: $target")
            }
        }
    }
}

private suspend fun deleteLocalFile(target: File, mustExist: Boolean, recursively: Boolean) {
    currentCoroutineContext().ensureActive()
    val isSymlink = try {
        OsConstants.S_ISLNK(Os.lstat(target.path).st_mode)
    } catch (_: ErrnoException) {
        false
    }

    if (!isSymlink && !target.exists()) {
        if (mustExist) throw FileNotFoundException("File does not exist: ${target.path}")
        return
    }

    if (isSymlink) {
        check(target.delete()) { "Could not delete symlink: ${target.path}" }
        return
    }

    if (target.isDirectory && recursively) {
        target.listFiles()?.forEach { child ->
            deleteLocalFile(child, mustExist = false, recursively = true)
        }
    }
    check(target.delete()) { "Could not delete: ${target.path}" }
}

fun FileRef.persistPermission(context: Context = App.global.get()) {
    val safUri = (this as? FileRef.Saf)?.uri ?: return
    val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
    val write = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    val flags = if (
        context.checkUriPermission(safUri, Process.myPid(), Process.myUid(), write) == PackageManager.PERMISSION_GRANTED
    ) {
        read or write
    } else {
        read
    }
    context.contentResolver.takePersistableUriPermission(safUri, flags)
}

fun FileRef.toKotlinxIoPath(): Path = Path(path)

fun File.toKotlinxPath(): Path = Path(absolutePath)
