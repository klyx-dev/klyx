package com.klyx.web

import io.github.vinceglb.filekit.PlatformFile
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlin.io.path.createTempDirectory

class PreviewServerTest : FunSpec({
    test("the browser receives unsaved edits, local assets and an opt-in inspector") {
        val parent = createTempDirectory().toFile()
        try {
            val root = parent.resolve("site").apply { mkdir() }
            val page = root.resolve("my page.html").apply { writeText("saved") }
            val css = root.resolve("styles.css").apply { writeText("body {}") }
            root.resolve("assets").mkdir()
            root.resolve("assets/main.js").writeText("console.log(42)")
            root.resolve(".secret.js").writeText("hidden")
            parent.resolve("outside.js").writeText("private")
            val html = "<!doctype html><head></head><body>edited</body>"
            val site = PreviewSite(
                PlatformFile(root), PlatformFile(page), page.name,
                mapOf(page.path to html, css.path to "body { color: red }"),
            )
            val sessions = mutableListOf<URI>()
            servePreview(site, null) { url ->
                val uri = URI(url)
                sessions.add(uri)
                uri.host shouldBe "127.0.0.1"
                uri.toURL().readText() shouldBe html
                uri.resolve("styles.css?v=1").toURL().readText() shouldBe "body { color: red }"
                uri.resolve("assets/main.js").toURL().readText() shouldBe "console.log(42)"
                for (path in listOf(".inspector.js", ".secret.js", "/styles.css", "%2e%2e/outside.js")) {
                    uri.resolve(path).status() shouldBe 404
                }
            }
            servePreview(site, "inspector".encodeToByteArray()) { url ->
                val uri = URI(url)
                sessions.add(uri)
                uri.toURL().readText() shouldContain "/.inspector.js"
                uri.resolve(".inspector.js").toURL().readText() shouldBe "inspector"
            }
            page.readText() shouldBe "saved"
            css.readText() shouldBe "body {}"
            sessions.forEach { it.status() shouldBe null }
        } finally {
            parent.deleteRecursively()
        }
    }
})

private fun URI.status(): Int? {
    val connection = toURL().openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 2000
        connection.readTimeout = 2000
        connection.responseCode
    } catch (_: IOException) {
        null
    } finally {
        connection.disconnect()
    }
}
