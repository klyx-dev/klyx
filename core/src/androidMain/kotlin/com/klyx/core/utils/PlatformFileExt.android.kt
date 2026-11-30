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
import io.github.vinceglb.filekit.AndroidFile
import io.github.vinceglb.filekit.PlatformFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

actual fun PlatformFile.isTermuxUri(): Boolean =
    (androidFile as? AndroidFile.UriWrapper)?.uri?.authority == "com.termux.documents"

actual fun PlatformFile.actualUri(): String {
    return when (val file = androidFile) {
        is AndroidFile.FileWrapper -> Uri.fromFile(file.file).toString()
        is AndroidFile.UriWrapper -> {
            if (isTermuxUri()) {
                val docId = if (DocumentsContract.isDocumentUri(App.global.get<Context>(), file.uri)) {
                    DocumentsContract.getDocumentId(file.uri)
                } else {
                    DocumentsContract.getTreeDocumentId(file.uri)
                }

                Uri.fromFile(File(docId)).toString()
            } else {
                file.uri.sharedStorageFile()?.let(Uri::fromFile)?.toString() ?: file.uri.toString()
            }
        }
    }
}

actual fun PlatformFile.isFileUri() = androidFile is AndroidFile.FileWrapper

actual suspend fun PlatformFile.tryGetActualFile() = withContext(Dispatchers.IO) {
    ensureActive()
    (androidFile as? AndroidFile.UriWrapper)?.uri?.tryGetFile()?.let(::PlatformFile)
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
    val documentId = when {
        segments.size == 2 && segments[0] == "tree" -> DocumentsContract.getTreeDocumentId(this)
        segments.size == 2 && segments[0] == "document" -> DocumentsContract.getDocumentId(this)
        segments.size == 4 && segments[0] == "tree" && segments[2] == "document" ->
            DocumentsContract.getDocumentId(this)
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
