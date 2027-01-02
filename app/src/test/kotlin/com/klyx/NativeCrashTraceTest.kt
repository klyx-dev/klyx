package com.klyx

import com.klyx.v2.crash.NativeCrashTrace
import kotlin.test.Test
import kotlin.test.assertEquals

class NativeCrashTraceTest {
    @Test
    fun readsTheCrashingThreadWithoutSharingPrivatePathsOrAbortData() {
        // Tombstone wire fixture: SIGBUS, two thread entries, and an ignored abort message.
        val trace = "302a52141206534947425553220a4255535f414452414c4e721473656e7369746976652061626f727420646174618201" +
                "17080712132211320f77726f6e672d7468726561642e736f82013c082a12382236082a220672656e646572280432222f" +
                "646174612f757365722f302f636f6d2e6b6c79782f6c6962656469746f722e736f420461626364"
        val bytes = trace.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        assertEquals(
            "SIGBUS / BUS_ADRALN\n#00 pc 000000000000002a libeditor.so (render+4) (BuildId: abcd)",
            NativeCrashTrace.read(bytes.inputStream())
        )
    }

    @Test
    fun handlesTruncatedProtobuf() {
        val bytes = byteArrayOf(0x52, 0x05, 0x12)
        assertEquals("(invalid native trace)", NativeCrashTrace.read(bytes.inputStream()))
    }

    @Test
    fun handlesMissingBacktrace() {
        assertEquals("(no native backtrace)", NativeCrashTrace.read(byteArrayOf().inputStream()))
    }

    @Test
    fun rejectsOversizedTracesBeforeDecoding() {
        val bytes = ByteArray(2 * 1024 * 1024 + 1)
        assertEquals("(native trace exceeds 2 MiB)", NativeCrashTrace.read(bytes.inputStream()))
    }
}
