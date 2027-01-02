package com.klyx.v2.settings

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class LogcatSupportTest : FunSpec({
    test("parses logcat -v time lines and filters by level") {
        val debug = parseLogcatLine("01-02 16:29:10.123 D/Klyx(12345): MainActivity.onCreate")
        val warn = parseLogcatLine("01-02 16:29:11.456 W/Klyx(12345): Could not open file")
        val error = parseLogcatLine("01-02 16:29:12.789 E/AndroidRuntime(12345): Boom")

        debug.level shouldBe 'D'
        warn.level shouldBe 'W'
        error.level shouldBe 'E'

        debug.matches(LogLevelFilter.All) shouldBe true
        debug.matches(LogLevelFilter.Debug) shouldBe true
        debug.matches(LogLevelFilter.Warn) shouldBe false
        warn.matches(LogLevelFilter.Warn) shouldBe true
        error.matches(LogLevelFilter.Error) shouldBe true
    }

    test("parses threadtime lines and preserves continuation fallback level") {
        val line = parseLogcatLine("01-02 16:29:10.123 12345 12345 I KlyxApp : onCreate")
        val trace = parseLogcatLine("\tat com.klyx.MainActivity.onCreate(MainActivity.kt:42)", fallbackLevel = 'E')
        val caused = parseLogcatLine("Caused by: java.lang.IllegalStateException: nope", fallbackLevel = 'D')

        line.level shouldBe 'I'
        trace.level shouldBe 'E'
        caused.level shouldBe 'E'
    }
})
