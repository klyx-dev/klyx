package com.klyx.core.io

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import com.klyx.core.App
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext

data class SafMetadata(
    val documentId: String,
    val displayName: String,
    val mimeType: String,
    val flags: Int,
    val size: Long,
    val lastModified: Long,
) {
    val isDirectory: Boolean get() = mimeType == Document.MIME_TYPE_DIR
    val isRegularFile: Boolean get() = !isDirectory
}

object SafDocument {
    private const val CACHE_MAX_ENTRIES = 2048
    private const val CACHE_TTL_MS = 5_000L

    private class CacheEntry(val metadata: SafMetadata?, val expiresAtMs: Long)

    private val cacheLock = Any()

    private val metadataCache = object : LinkedHashMap<String, CacheEntry>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean {
            return size > CACHE_MAX_ENTRIES
        }
    }

    private val metadataColumns = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_FLAGS,
        Document.COLUMN_SIZE,
        Document.COLUMN_LAST_MODIFIED,
    )

    private val nameOnlyColumns = arrayOf(Document.COLUMN_DISPLAY_NAME)
    private val openableNameColumns = arrayOf(OpenableColumns.DISPLAY_NAME)

    internal fun resolver(): ContentResolver = App.global.get<Context>().contentResolver

    fun documentIdOf(uri: Uri, context: Context = App.global.get()): String =
        if (DocumentsContract.isDocumentUri(context, uri)) {
            DocumentsContract.getDocumentId(uri)
        } else {
            DocumentsContract.getTreeDocumentId(uri)
        }

    fun normalizeDocumentUri(uri: Uri, context: Context = App.global.get()): Uri =
        if (DocumentsContract.isTreeUri(uri) && !DocumentsContract.isDocumentUri(context, uri)) {
            DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
        } else {
            uri
        }

    fun invalidate(uri: Uri) {
        val key = normalizeKey(uri)
        synchronized(cacheLock) {
            metadataCache.remove(key)
        }
    }

    fun invalidateTree(treeUri: Uri) {
        val authority = treeUri.authority ?: return
        val prefix = "content://$authority/"
        synchronized(cacheLock) {
            val iter = metadataCache.keys.iterator()
            while (iter.hasNext()) {
                if (iter.next().startsWith(prefix)) iter.remove()
            }
        }
    }

    fun clearCache() {
        synchronized(cacheLock) {
            metadataCache.clear()
        }
    }

    private fun getCached(key: String): CacheEntry? {
        val now = System.currentTimeMillis()
        synchronized(cacheLock) {
            val entry = metadataCache[key] ?: return null
            if (entry.expiresAtMs <= now) {
                metadataCache.remove(key)
                return null
            }
            return entry
        }
    }

    private fun putCached(key: String, metadata: SafMetadata?) {
        val entry = CacheEntry(metadata, System.currentTimeMillis() + CACHE_TTL_MS)
        synchronized(cacheLock) {
            metadataCache[key] = entry
        }
    }

    private fun normalizeKey(uri: Uri): String = try {
        normalizeDocumentUri(uri).toString()
    } catch (_: IllegalArgumentException) {
        uri.toString()
    }

    private inline fun <T> withCancellationSignal(
        signal: CancellationSignal?,
        block: () -> T,
    ): T {
        if (signal?.isCanceled == true) throw CancellationException("SAF operation cancelled.")
        return try {
            block()
        } catch (e: OperationCanceledException) {
            throw CancellationException(e.message ?: "SAF query cancelled.", e)
        }
    }

    private inline fun <T> safCallOrNull(
        signal: CancellationSignal? = null,
        block: () -> T?,
    ): T? {
        if (signal?.isCanceled == true) throw CancellationException("SAF operation cancelled.")
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: OperationCanceledException) {
            throw CancellationException(e.message ?: "SAF query cancelled.", e)
        } catch (_: Exception) {
            null
        }
    }

    internal suspend fun <T> runCancellableQuery(block: (CancellationSignal) -> T): T =
        withContext(Dispatchers.IO) {
            val signal = CancellationSignal()
            val handle = currentCoroutineContext().job.invokeOnCompletion { cause ->
                if (cause != null) signal.cancel()
            }

            try {
                withCancellationSignal(signal) { block(signal) }
            } finally {
                handle.dispose()
                currentCoroutineContext().ensureActive()
            }
        }

    fun queryMetadata(
        uri: Uri,
        resolver: ContentResolver = resolver(),
        signal: CancellationSignal? = null,
        bypassCache: Boolean = false,
    ): SafMetadata? {
        val target = normalizeDocumentUri(uri)
        val key = target.toString()
        if (!bypassCache) {
            getCached(key)?.let { return it.metadata }
        }
        val metadata = safCallOrNull(signal) {
            resolver.query(target, metadataColumns, null, null, null, signal)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.readMetadata() else null
            }
        }
        putCached(key, metadata)
        return metadata
    }

    suspend fun queryMetadataAsync(
        uri: Uri,
        resolver: ContentResolver = resolver(),
        bypassCache: Boolean = false,
    ): SafMetadata? {
        if (!bypassCache) {
            val key = normalizeKey(uri)
            getCached(key)?.let { return it.metadata }
        }
        return runCancellableQuery { signal ->
            queryMetadata(uri, resolver, signal, bypassCache)
        }
    }

    fun queryDisplayName(
        uri: Uri,
        resolver: ContentResolver = resolver(),
        signal: CancellationSignal? = null,
    ): String? {
        val target = normalizeDocumentUri(uri)
        getCached(target.toString())?.metadata?.displayName?.takeIf { it.isNotEmpty() }?.let { return it }

        queryMetadata(target, resolver, signal)?.displayName?.takeIf { it.isNotEmpty() }?.let { return it }

        val openableName = safCallOrNull(signal) {
            resolver.query(target, openableNameColumns, null, null, null, signal)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
            }
        }
        if (!openableName.isNullOrEmpty()) return openableName

        return uri.lastPathSegment?.substringAfterLast('/')
    }

    fun queryMimeType(
        uri: Uri,
        resolver: ContentResolver = resolver(),
        signal: CancellationSignal? = null,
    ): String? {
        val target = normalizeDocumentUri(uri)
        getCached(target.toString())?.metadata?.mimeType?.takeIf { it.isNotEmpty() }?.let { return it }
        queryMetadata(target, resolver, signal)?.mimeType?.takeIf { it.isNotEmpty() }?.let { return it }
        return safCallOrNull(signal) {
            resolver.getType(target)
        }
    }

    fun exists(
        uri: Uri,
        resolver: ContentResolver = resolver(),
        signal: CancellationSignal? = null,
    ): Boolean {
        val target = normalizeDocumentUri(uri)
        getCached(target.toString())?.let { return it.metadata != null }
        return queryMetadata(target, resolver, signal) != null
    }

    fun listChildren(
        treeUri: Uri,
        parentDocumentId: String,
        resolver: ContentResolver = resolver(),
        signal: CancellationSignal? = null,
    ): List<SafMetadata>? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        return withCancellationSignal(signal) {
            resolver.query(childrenUri, metadataColumns, null, null, null, signal)?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
                val nameIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
                val mimeIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
                val flagsIndex = cursor.getColumnIndex(Document.COLUMN_FLAGS)
                val sizeIndex = cursor.getColumnIndex(Document.COLUMN_SIZE)
                val modifiedIndex = cursor.getColumnIndex(Document.COLUMN_LAST_MODIFIED)
                val count = cursor.count
                val result = if (count > 0) ArrayList<SafMetadata>(count) else ArrayList()
                val now = System.currentTimeMillis()
                val expiresAt = now + CACHE_TTL_MS
                val batchCache = if (count > 0) HashMap<String, CacheEntry>(count) else HashMap()

                while (cursor.moveToNext()) {
                    if (signal?.isCanceled == true) {
                        throw CancellationException("SAF directory listing cancelled.")
                    }
                    val meta = SafMetadata(
                        documentId = cursor.getString(idIndex),
                        displayName = cursor.getString(nameIndex) ?: "",
                        mimeType = cursor.getString(mimeIndex) ?: "",
                        flags = if (flagsIndex >= 0 && !cursor.isNull(flagsIndex)) cursor.getInt(flagsIndex) else 0,
                        size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else 0L,
                        lastModified = if (modifiedIndex >= 0 && !cursor.isNull(modifiedIndex)) {
                            cursor.getLong(modifiedIndex)
                        } else {
                            0L
                        },
                    )
                    result.add(meta)
                    val childKey = DocumentsContract.buildDocumentUriUsingTree(treeUri, meta.documentId).toString()
                    batchCache[childKey] = CacheEntry(meta, expiresAt)
                }

                if (batchCache.isNotEmpty()) {
                    synchronized(cacheLock) {
                        metadataCache.putAll(batchCache)
                    }
                }
                result
            }
        }
    }

    suspend fun listChildrenAsync(
        treeUri: Uri,
        parentDocumentId: String,
        resolver: ContentResolver = resolver(),
    ): List<SafMetadata>? = runCancellableQuery { signal ->
        listChildren(treeUri, parentDocumentId, resolver, signal)
    }

    fun findChild(
        treeUri: Uri,
        parentDocumentId: String,
        displayName: String,
        resolver: ContentResolver = resolver(),
        signal: CancellationSignal? = null,
    ): SafMetadata? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        return safCallOrNull(signal) {
            resolver.query(childrenUri, metadataColumns, null, null, null, signal)?.use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (signal?.isCanceled == true) {
                        throw CancellationException("SAF child lookup cancelled.")
                    }
                    if (cursor.getString(nameIndex) == displayName) {
                        val meta = cursor.readMetadata()
                        val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, meta.documentId)
                        putCached(childUri.toString(), meta)
                        return@use meta
                    }
                }
                null
            }
        }
    }

    fun hasAnyChild(
        treeUri: Uri,
        parentDocumentId: String,
        names: Set<String>,
        resolver: ContentResolver = resolver(),
        signal: CancellationSignal? = null,
    ): Boolean {
        if (names.isEmpty()) return false
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        return safCallOrNull(signal) {
            resolver.query(childrenUri, nameOnlyColumns, null, null, null, signal)?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (signal?.isCanceled == true) {
                        throw CancellationException("SAF marker lookup cancelled.")
                    }
                    val name = cursor.getString(0) ?: continue
                    if (name in names) return@use true
                }
                false
            }
        } ?: false
    }

    fun childUri(parent: Uri, relativePath: String, context: Context = App.global.get()): Uri {
        val cleanRelative = relativePath.trimStart('/')
        if (cleanRelative.isEmpty()) return normalizeDocumentUri(parent, context)
        val parentDocId = documentIdOf(parent, context)
        val docId = appendDocumentId(parentDocId, cleanRelative)
        return if (DocumentsContract.isTreeUri(parent)) {
            DocumentsContract.buildDocumentUriUsingTree(parent, docId)
        } else {
            DocumentsContract.buildDocumentUri(parent.authority ?: "", docId)
        }
    }

    fun parentUri(uri: Uri, context: Context = App.global.get()): Uri? {
        if (!DocumentsContract.isTreeUri(uri)) return null
        val treeId = DocumentsContract.getTreeDocumentId(uri)
        val docId = documentIdOf(uri, context)
        if (docId == treeId) return null
        val parentId = parentDocumentId(docId, treeId) ?: return null
        return DocumentsContract.buildDocumentUriUsingTree(uri, parentId)
    }

    private fun appendDocumentId(baseId: String, relative: String): String {
        val trimmedBase = baseId.trimEnd('/')
        return when {
            trimmedBase.endsWith(':') -> trimmedBase + relative
            else -> "$trimmedBase/$relative"
        }
    }

    private fun parentDocumentId(docId: String, treeId: String): String? {
        val lastSlash = docId.lastIndexOf('/')
        val candidate = when {
            lastSlash > docId.lastIndexOf(':') -> docId.substring(0, lastSlash)
            ':' in docId && !docId.endsWith(':') -> docId.substringBeforeLast(':') + ":"
            else -> return null
        }
        return if (candidate.length >= treeId.length && candidate.startsWith(treeId.substringBefore(':'))) {
            candidate
        } else {
            treeId
        }
    }

    private fun Cursor.readMetadata(): SafMetadata {
        val idIndex = getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
        val nameIndex = getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
        val mimeIndex = getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
        val flagsIndex = getColumnIndex(Document.COLUMN_FLAGS)
        val sizeIndex = getColumnIndex(Document.COLUMN_SIZE)
        val modifiedIndex = getColumnIndex(Document.COLUMN_LAST_MODIFIED)
        return SafMetadata(
            documentId = getString(idIndex),
            displayName = getString(nameIndex) ?: "",
            mimeType = getString(mimeIndex) ?: "",
            flags = if (flagsIndex >= 0 && !isNull(flagsIndex)) getInt(flagsIndex) else 0,
            size = if (sizeIndex >= 0 && !isNull(sizeIndex)) getLong(sizeIndex) else 0L,
            lastModified = if (modifiedIndex >= 0 && !isNull(modifiedIndex)) getLong(modifiedIndex) else 0L,
        )
    }
}
