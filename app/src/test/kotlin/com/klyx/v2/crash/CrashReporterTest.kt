package com.klyx.v2.crash

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class CrashReporterTest : FunSpec({
    test("kindLabel and toShareText format crash report details cleanly") {
        val report = CrashReport(
            id = "123_native_crash",
            timestamp = "02-01-2027 20:20:00",
            createdAtMs = 123L,
            kind = "native_crash",
            versionName = "0.1.0-alpha.1",
            versionCode = 1L,
            commit = "abcdef123456",
            branch = "main",
            device = "OPPO CPH2495",
            android = "Android 15 (SDK 35)",
            thread = "system",
            exceptionClass = "ApplicationExitInfo",
            message = "SIGSEGV",
            stackTrace = "#00 pc 000000000000002a libhaumea_editor.so",
            logTail = "I/Klyx: sample log",
        )

        report.kindLabel() shouldBe "Native crash"
        val shared = report.toShareText()
        shared shouldContain "Kind: Native crash"
        shared shouldContain "SIGSEGV"
        shared shouldContain "libhaumea_editor.so"
        shared shouldContain "Recent logs:"
    }
})
