package com.klyx.core.utils

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import com.klyx.core.App
import com.klyx.core.io.FileRef
import com.klyx.core.io.path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import java.io.File

fun FileRef.isTermuxUri(): Boolean =
    (this as? FileRef.Saf)?.uri?.authority == "com.termux.documents"

fun FileRef.actualUri(): String {
    return when (this) {
        is FileRef.Local -> Uri.fromFile(file).toString()
        is FileRef.Saf -> {
            if (isTermuxUri()) {
                val docId = if (DocumentsContract.isDocumentUri(App.global.get<Context>(), uri)) {
                    DocumentsContract.getDocumentId(uri)
                } else {
                    DocumentsContract.getTreeDocumentId(uri)
                }

                Uri.fromFile(File(docId)).toString()
            } else {
                uri.sharedStorageFile()?.let(Uri::fromFile)?.toString() ?: uri.toString()
            }
        }
    }
}

fun FileRef.isFileUri() = this is FileRef.Local

suspend fun FileRef.tryGetActualFile() = withContext(Dispatchers.IO) {
    ensureActive()
    (this@tryGetActualFile as? FileRef.Saf)?.uri?.tryGetFile()?.let(FileRef::invoke)
}

private fun Uri.tryGetFile(): File? {
    if (scheme == "file" && path != null) return File(path!!)

    if (path != null) {
        val externals = arrayOf("/external/", "/external_path/")
        var file: File?
        for (external in externals) {
            if (path!!.startsWith(external)) {
                file = File(Environment.getExternalStorageDirectory().absolutePath + path!!.replace(external, "/"))
                if (file.exists()) return file
            }
        }
    }

    if (authority == externalStorageAuthority) {
        val file = sharedStorageFile() ?: return null
        return if (pathSegments.size == 2 && DocumentsContract.isTreeUri(this)) {
            file.takeIf { it.isDirectory }
        } else file
    }
    if (DocumentsContract.isTreeUri(this)) return null

    val context: Context = App.global.get()
    if (DocumentsContract.isDocumentUri(context, this)) {
        when (authority) {
            "com.android.providers.downloads.documents" -> {
                var id = DocumentsContract.getDocumentId(this)
                if (id.isNullOrEmpty()) return null

                if (id.startsWith("raw:")) {
                    return File(id.substring(4))
                } else if (id.startsWith("msf:")) {
                    id = id.split(":")[1]
                }

                val availableId = id.toLongOrNull() ?: return null
                val contentUriPrefixesToTry = arrayOf(
                    "content://downloads/public_downloads",
                    "content://downloads/all_downloads",
                    "content://downloads/my_downloads"
                )

                for (contentUriPrefix in contentUriPrefixesToTry) {
                    val contentUri = ContentUris.withAppendedId(Uri.parse(contentUriPrefix), availableId)
                    try {
                        val file = context(context) { fileFromUri(contentUri) }
                        if (file != null) return file
                    } catch (_: Exception) {
                        //ignore
                    }
                }
            }

            "com.android.providers.media.documents" -> {
                val docId = DocumentsContract.getDocumentId(this)
                val split = docId.split(":")
                val type = split[0]
                val contentUri = when (type) {
                    "image" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    "video" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    "audio" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    else -> null
                }

                val selection = "_id=?"
                val selectionArgs = arrayOf(split[1])
                return context(context) { fileFromUri(contentUri, selection, selectionArgs) }
            }

            else -> {
                return if (scheme == "content") {
                    context(context) { fileFromUri(this) }
                } else {
                    null
                }
            }
        }
    } else if (scheme == "content") {
        return context(context) { fileFromUri(this) }
    }
    return null
}

private const val externalStorageAuthority = "com.android.externalstorage.documents"

private fun Uri.sharedStorageFile(): File? {
    if (scheme != "content" || authority != externalStorageAuthority) return null
    val segments = pathSegments
    val documentId = when (segments.size) {
        2 if segments[0] == "tree" -> DocumentsContract.getTreeDocumentId(this)
        2 if segments[0] == "document" -> DocumentsContract.getDocumentId(this)
        4 if segments[0] == "tree" && segments[2] == "document" -> DocumentsContract.getDocumentId(this)
        else -> return null
    }

    val separator = documentId.indexOf(':')
    if (separator <= 0) return null

    val volumeId = documentId.substring(0, separator)
    val relative = documentId.substring(separator + 1)
    if (relative.startsWith('/') || relative.split('/').any { it == "." || it == ".." }) return null

    val root = if (volumeId.equals("primary", ignoreCase = true)) {
        Environment.getExternalStorageDirectory()
    } else {
        val storage = App.global.get<Context>().getSystemService(StorageManager::class.java)
        val volume = storage?.storageVolumes?.firstOrNull {
            it.uuid.equals(volumeId, ignoreCase = true) &&
                    (it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY)
        } ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            volume.directory ?: return null
        } else {
            try {
                val path = StorageVolume::class.java.getMethod("getPath").invoke(volume) as? String ?: return null
                File(path)
            } catch (error: ReflectiveOperationException) {
                Log.w("PlatformFileExt", "Could not resolve storage volume $volumeId", error)
                return null
            }
        }
    }
    return File(root, relative)
}

context(context: Context)
private fun fileFromUri(
    uri: Uri?,
    selection: String? = null,
    selectionArgs: Array<String>? = null
): File? {
    if (uri == null) return null

    when (uri.authority) {
        "com.google.android.apps.photos.content" -> {
            if (!uri.lastPathSegment.isNullOrEmpty()) return File(uri.lastPathSegment!!)
        }

        "com.tencent.mtt.fileprovider" -> {
            val path = uri.path
            if (!path.isNullOrEmpty()) {
                val filesDir = Environment.getExternalStorageDirectory()
                return File(filesDir, path.substring("/QQBrowser".length, path.length))
            }
        }

        "com.huawei.hidisk.fileprovider" -> {
            val path = uri.path
            if (!path.isNullOrEmpty()) return File(path.replace("/root", ""))
        }
    }

    val cursor = context.contentResolver.query(uri, arrayOf("_data"), selection, selectionArgs, null) ?: return null
    return cursor.use { cursor ->
        if (cursor.moveToFirst()) {
            val columnIndex = cursor.getColumnIndex("_data")
            if (columnIndex >= 0) {
                File(cursor.getString(columnIndex))
            } else null
        } else null
    }
}

fun FileRef.relativeTo(base: FileRef): Path {
    val targetValue = path
    val baseValue = base.path

    val targetUri = parseUri(targetValue)
    val baseUri = parseUri(baseValue)

    if (targetUri?.scheme == "content" || baseUri?.scheme == "content") {
        require(targetUri?.scheme == "content" && baseUri?.scheme == "content") {
            "Cannot compare a SAF URI with a filesystem path"
        }

        val target = targetUri.toSafDocument()
        val root = baseUri.toSafDocument()

        require(target.authority == root.authority) {
            "Paths belong to different document providers"
        }

        require(target.treeId == root.treeId) {
            "Paths belong to different SAF trees"
        }

        return relativePath(
            target.documentId,
            root.documentId
        )
    }

    val target = when {
        targetUri == null -> parseFilePath(targetValue)
        targetUri.scheme == "file" -> parseFileUri(targetUri)
        else -> throw IllegalArgumentException(
            "Unsupported URI scheme: ${targetUri.scheme}"
        )
    }

    val root = when {
        baseUri == null -> parseFilePath(baseValue)
        baseUri.scheme == "file" -> parseFileUri(baseUri)
        else -> throw IllegalArgumentException(
            "Unsupported URI scheme: ${baseUri.scheme}"
        )
    }

    return relativePath(target, root)
}

private data class ParsedUri(
    val scheme: String,
    val authority: String?,
    val rawPath: String
)

private fun parseUri(value: String): ParsedUri? {
    if (value.matches(Regex("^[a-zA-Z]:[\\\\/].*"))) {
        return null
    }

    val match = Regex(
        "^([a-zA-Z][a-zA-Z0-9+.-]*):" +
                "(?://([^/?#]*))?" +
                "([^?#]*)" +
                "(?:[?#].*)?$"
    ).matchEntire(value) ?: return null

    return ParsedUri(
        scheme = match.groupValues[1].lowercase(),
        authority = match.groups[2]?.value,
        rawPath = match.groupValues[3]
    )
}

private data class SafDocument(
    val authority: String,
    val treeId: String,
    val documentId: String
)

private fun ParsedUri.toSafDocument(): SafDocument {
    require(scheme == "content") {
        "Expected a content URI"
    }

    val authority = authority
        ?.takeIf { it.isNotBlank() }
        ?: error("SAF URI has no authority")

    val segments = rawPath
        .split('/')
        .filter(String::isNotEmpty)

    val treeIndex = segments.indexOf("tree")

    require(treeIndex >= 0 && treeIndex + 1 < segments.size) {
        "Content URI is not a SAF tree URI"
    }

    // Each document ID is encoded as one URI path segment.
    val treeId = percentDecode(segments[treeIndex + 1])

    val documentIndex = segments.indexOf("document")

    val documentId = if (
        documentIndex >= 0 && documentIndex + 1 < segments.size
    ) {
        percentDecode(segments[documentIndex + 1])
    } else {
        treeId
    }

    return SafDocument(
        authority = authority,
        treeId = treeId,
        documentId = documentId
    )
}

private fun parseFileUri(uri: ParsedUri): NormalizedPath {
    require(uri.scheme == "file")

    val segments = uri.rawPath
        .split('/')
        .filter(String::isNotEmpty)
        .map(::percentDecode)

    return normalizePath(
        root = "file://${uri.authority.orEmpty()}",
        segments = segments,
        absolute = true
    )
}

private fun parseFilePath(value: String): NormalizedPath {
    val normalized = value.replace('\\', '/')

    val drive = Regex("^([a-zA-Z]:)(/.*)?$").matchEntire(normalized)

    if (drive != null) {
        return normalizePath(
            root = drive.groupValues[1].uppercase(),
            segments = drive.groupValues[2]
                .split('/')
                .filter(String::isNotEmpty),
            absolute = true
        )
    }

    // UNC paths, e.g. //server/share/folder/file.txt
    if (normalized.startsWith("//")) {
        val parts = normalized
            .removePrefix("//")
            .split('/')
            .filter(String::isNotEmpty)

        require(parts.size >= 2) {
            "Invalid UNC path: $value"
        }

        return normalizePath(
            root = "//${parts[0]}/${parts[1]}",
            segments = parts.drop(2),
            absolute = true
        )
    }

    val absolute = normalized.startsWith('/')

    return normalizePath(
        root = if (absolute) "/" else null,
        segments = normalized.split('/').filter(String::isNotEmpty),
        absolute = absolute
    )
}

private data class NormalizedPath(
    val root: String?,
    val segments: List<String>,
    val absolute: Boolean
)

private fun normalizePath(
    root: String?,
    segments: List<String>,
    absolute: Boolean
): NormalizedPath {
    val result = mutableListOf<String>()

    for (segment in segments) {
        when (segment) {
            "", "." -> Unit

            ".." -> {
                if (result.isNotEmpty() && result.last() != "..") {
                    result.removeAt(result.lastIndex)
                } else if (!absolute) {
                    result.add("..")
                }
            }

            else -> result.add(segment)
        }
    }

    return NormalizedPath(root, result, absolute)
}

private fun relativePath(
    target: NormalizedPath,
    base: NormalizedPath
): Path {
    require(target.root == base.root) {
        "Paths must have the same root"
    }

    require(target.absolute == base.absolute) {
        "Cannot compare absolute and relative paths"
    }

    return relativePath(
        target.segments,
        base.segments
    )
}

private fun relativePath(
    targetId: String,
    baseId: String
): Path {
    val target = normalizePath(
        root = "/",
        segments = targetId.replace('\\', '/')
            .split('/')
            .filter(String::isNotEmpty),
        absolute = true
    )

    val base = normalizePath(
        root = "/",
        segments = baseId.replace('\\', '/')
            .split('/')
            .filter(String::isNotEmpty),
        absolute = true
    )

    return relativePath(target, base)
}

private fun relativePath(
    target: List<String>,
    base: List<String>
): Path {
    var common = 0
    val limit = minOf(target.size, base.size)

    while (
        common < limit &&
        target[common] == base[common]
    ) {
        common++
    }

    val result = buildList {
        repeat(base.size - common) {
            add("..")
        }

        addAll(target.drop(common))
    }

    return Path(result.joinToString("/").ifEmpty { "." })
}

private fun percentDecode(value: String): String {
    val bytes = mutableListOf<Byte>()
    val result = StringBuilder()
    var index = 0

    fun flush() {
        if (bytes.isNotEmpty()) {
            result.append(bytes.toByteArray().decodeToString())
            bytes.clear()
        }
    }

    while (index < value.length) {
        if (value[index] == '%' && index + 2 < value.length) {
            val hex = value.substring(index + 1, index + 3).toIntOrNull(16)

            if (hex != null) {
                bytes.add(hex.toByte())
                index += 3
                continue
            }
        }

        flush()
        result.append(value[index])
        index++
    }

    flush()
    return result.toString()
}


suspend inline fun FileRef.tryGetActualFileOrSelf() = tryGetActualFile() ?: this
