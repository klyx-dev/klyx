package com.klyx.ui.workspace

import androidx.test.platform.app.InstrumentationRegistry
import io.github.vinceglb.filekit.PlatformFile
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformFileSourceTest {
    @Test
    fun workspaceOperationsPreserveExistingFilesAndDeleteFolderContents() = runTest {
        val cacheDir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val directory = File(cacheDir, "platform-file-source-test-${System.nanoTime()}").apply { mkdirs() }
        try {
            val source = PlatformFileSource(PlatformFile(directory))
            val folder = source.createDirectory(source.root, "folder")
            val file = source.createFile(source.root, "notes")
            directory.resolve("notes").writeText("keep")
            assertTrue(runCatching { source.createFile(source.root, "notes") }.exceptionOrNull() is IllegalStateException)
            assertEquals("other", source.createFile(source.root, "other").name)
            assertTrue(runCatching { source.rename(file, "other") }.exceptionOrNull() is IllegalStateException)
            val renamed = source.rename(file, "renamed")
            assertEquals("renamed", source.move(renamed, folder).name)
            assertEquals("keep", directory.resolve("folder/renamed").readText())
            assertEquals(listOf("renamed"), source.list(folder).map { it.name })
            source.delete(folder)
            assertEquals(listOf("other"), directory.list()?.toList())
        } finally {
            directory.deleteRecursively()
        }
    }
}
