package com.klyx.web

import com.klyx.core.io.FileRef
import com.klyx.core.io.path
import com.klyx.core.io.resolve
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class WebProjectTest : FunSpec({
    test("preview asset paths stay local") {
        listOf("", ".", "..", "/tmp", "a/b", "a\\b", ".git").forEach {
            validAssetSegment(it) shouldBe false
        }
        webMimeType("script.mjs") shouldBe "text/javascript"
        webMimeType("notes.txt") shouldBe null
    }

    test("preview root resolves to sibling index file") {
        val dir = FileRef("/tmp/klyx-web-test")
        dir.resolve("index.html").path shouldBe "/tmp/klyx-web-test/index.html"
    }
})
