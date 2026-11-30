package com.klyx.ui.workspace

import io.github.vinceglb.filekit.PlatformFile
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.io.path.createTempDirectory

class PlatformFileSourceTest : FunSpec({
    test("workspace operations preserve existing files and delete folder contents") {
        val directory = createTempDirectory().toFile()
        try {
            val source = PlatformFileSource(PlatformFile(directory))
            val folder = source.createDirectory(source.root, "folder")
            val file = source.createFile(source.root, "notes")
            directory.resolve("notes").writeText("keep")
            shouldThrow<IllegalStateException> { source.createFile(source.root, "notes") }
            source.createFile(source.root, "other")
            shouldThrow<IllegalStateException> { source.rename(file, "other") }
            val renamed = source.rename(file, "renamed")
            source.move(renamed, folder)
            directory.resolve("folder/renamed").readText() shouldBe "keep"
            source.list(folder).map { it.name } shouldBe listOf("renamed")
            source.delete(folder)
            directory.list()!!.toList() shouldBe listOf("other")
        } finally {
            directory.deleteRecursively()
        }
    }
})
