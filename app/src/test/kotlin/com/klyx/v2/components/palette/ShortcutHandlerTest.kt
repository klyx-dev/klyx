package com.klyx.v2.components.palette

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ShortcutHandlerTest : FunSpec({
    test("parseShortcut parses modifiers and key tokens") {
        parseShortcut("Ctrl+S") shouldBe ParsedShortcut(ctrl = true, keyToken = "s")
        parseShortcut("Ctrl+Shift+Space") shouldBe ParsedShortcut(ctrl = true, shift = true, keyToken = "space")
        parseShortcut("Shift+Alt+F") shouldBe ParsedShortcut(shift = true, alt = true, keyToken = "f")
        parseShortcut("Alt+\\") shouldBe ParsedShortcut(alt = true, keyToken = "\\")
        parseShortcut("F12") shouldBe ParsedShortcut(keyToken = "f12")
        parseShortcut("Shift+F8") shouldBe ParsedShortcut(shift = true, keyToken = "f8")
        parseShortcut(null) shouldBe null
        parseShortcut("   ") shouldBe null
    }
})
