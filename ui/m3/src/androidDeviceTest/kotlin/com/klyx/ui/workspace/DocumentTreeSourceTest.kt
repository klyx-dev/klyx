package com.klyx.ui.workspace

import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.klyx.core.utils.actualUri
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private const val rootId = "root/1"
private const val authority = "com.klyx.ui.m3.test.documents"

class DocumentTreeSourceTest {
    @Test
    fun resolvesSharedStorageTreeAndDocumentUrisToTheirOwnPaths() {
        val externalStorage = "com.android.externalstorage.documents"
        val tree = DocumentsContract.buildTreeDocumentUri(externalStorage, "primary:Projects/My project")
        val childId = "primary:Projects/My project/src/file #1.py"
        val child = DocumentsContract.buildDocumentUriUsingTree(tree, childId)
        val standalone = DocumentsContract.buildDocumentUri(externalStorage, childId)
        val opaqueTree = DocumentsContract.buildTreeDocumentUri(authority, rootId)
        val sharedStorage = Environment.getExternalStorageDirectory()

        fun fileUri(path: String) = Uri.fromFile(File(sharedStorage, path)).toString()

        assertEquals(fileUri("Projects/My project"), PlatformFile(tree).actualUri())
        assertEquals(fileUri("Projects/My project/src/file #1.py"), PlatformFile(child).actualUri())
        assertEquals(PlatformFile(child).actualUri(), PlatformFile(standalone).actualUri())
        assertEquals(opaqueTree.toString(), PlatformFile(opaqueTree).actualUri())
    }

    @Test
    fun usesProviderIdsForNestedOperations() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val tree = DocumentsContract.buildTreeDocumentUri(authority, rootId)
        val grant = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        instrumentation.context.grantUriPermission(instrumentation.targetContext.packageName, tree, grant)
        val source = DocumentTreeSource(instrumentation.targetContext, tree)
        assertTrue(source.list(source.root).isEmpty())
        assertTrue(source.capabilities.createDirectory)
        val folder = source.createDirectory(source.root, "My project")
        try {
            val file = source.createFile(folder, "notes #1.txt")
            val entry = source.list(folder).single()
            assertEquals(file, entry.path)
            assertEquals("notes #1.txt", entry.name)
            assertTrue(entry.file.path.startsWith("content://$authority/tree/"))
            assertFalse(source.capabilitiesFor(file).createFile)
            val renamed = source.rename(file, "README.md")
            val moved = source.move(renamed, source.root)
            try {
                assertTrue(source.list(folder).isEmpty())
                assertEquals("README.md", source.list(source.root).single { it.path == moved }.name)
            } finally {
                source.delete(moved)
            }
        } finally {
            source.delete(folder)
        }
    }
}

/** IDs are unrelated to display names and change on rename. */
class TreeTestProvider : DocumentsProvider() {
    private data class Entry(val parent: String?, val name: String, val mime: String)
    private val entries = mutableMapOf(rootId to Entry(null, "Root", Document.MIME_TYPE_DIR))
    private var sequence = 0
    private fun nextId() = "opaque/%${++sequence}"

    override fun onCreate() = true
    override fun queryRoots(projection: Array<out String>?) = MatrixCursor(projection ?: emptyArray())
    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor =
        throw UnsupportedOperationException()

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor =
        cursor(projection, mapOf(documentId to entries.getValue(documentId)))

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor =
        cursor(projection, entries.filterValues { it.parent == parentDocumentId })

    private fun cursor(projection: Array<out String>?, rows: Map<String, Entry>): Cursor {
        val columns = requireNotNull(projection)
        return MatrixCursor(columns).apply {
            for (item in rows.entries) {
                val entry = item.value
                val row = newRow()
                for (column in columns) {
                    row.add(when (column) {
                        Document.COLUMN_DOCUMENT_ID -> item.key
                        Document.COLUMN_DISPLAY_NAME -> entry.name
                        Document.COLUMN_MIME_TYPE -> entry.mime
                        Document.COLUMN_FLAGS -> Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME or
                            Document.FLAG_SUPPORTS_MOVE or (if (entry.mime == Document.MIME_TYPE_DIR) Document.FLAG_DIR_SUPPORTS_CREATE else 0)
                        else -> null
                    })
                }
            }
        }
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String) =
        generateSequence(entries[documentId]?.parent) { entries[it]?.parent }.any { it == parentDocumentId }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String =
        nextId().also { entries[it] = Entry(parentDocumentId, displayName, mimeType) }

    override fun renameDocument(documentId: String, displayName: String): String {
        val entry = entries.getValue(documentId)
        entries.remove(documentId)
        return nextId().also { entries[it] = entry.copy(name = displayName) }
    }

    override fun moveDocument(sourceDocumentId: String, sourceParentDocumentId: String, targetParentDocumentId: String): String {
        val entry = entries.getValue(sourceDocumentId)
        check(entry.parent == sourceParentDocumentId)
        entries[sourceDocumentId] = entry.copy(parent = targetParentDocumentId)
        return sourceDocumentId
    }

    override fun deleteDocument(documentId: String) {
        entries.remove(documentId)
    }
}
