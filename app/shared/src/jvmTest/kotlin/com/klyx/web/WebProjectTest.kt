package com.klyx.web

import com.klyx.lsp.SmartLanguageFeatures
import com.klyx.runtime.workspace.DocumentLocation
import com.klyx.runtime.workspace.Workspace
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.resolve
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.io.path.createTempDirectory

class WebProjectTest : FunSpec({
    test("preview a sibling HTML file with unsaved CSS without changing the files") {
        val site = createTempDirectory().toFile()
        try {
            val css = PlatformFile(site).resolve("styles.css")
            site.resolve("styles.css").writeText("body {}")
            val workspace = Workspace()
            val document = workspace.open(DocumentLocation.Platform(css), "styles.css")
            workspace.initializeBuffer(document.id, "body {}")
            workspace.updateBuffer(document.id, "body { color: red; }")
            shouldThrow<IllegalStateException> { workspace.previewSite(document) }
            val index = site.resolve("index.html")
            index.exists() shouldBe false
            index.writeText("<p>Hello</p>")
            val preview = workspace.previewSite(document)
            preview.entry.path shouldBe index.path
            preview.buffers[css.path] shouldBe "body { color: red; }"
            site.resolve("styles.css").readText() shouldBe "body {}"
        } finally {
            site.deleteRecursively()
        }
    }

    test("preview asset paths stay local") {
        listOf("", ".", "..", "/tmp", "a/b", "a\\b", ".git").forEach {
            validAssetSegment(it) shouldBe false
        }
        webMimeType("script.mjs") shouldBe "text/javascript"
        webMimeType("notes.txt") shouldBe null
    }

    test("web languages have local starter snippets") {
        for ([language, label] in mapOf("html" to "html5", "css" to "autogrid", "javascript" to "listen")) {
            SmartLanguageFeatures.snippetsFor(language).any { it.label == label } shouldBe true
        }
    }
})
