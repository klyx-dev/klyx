@file:OptIn(ExperimentalSerializationApi::class)

package com.klyx.v2.crash

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import java.io.ByteArrayOutputStream
import java.io.InputStream

object NativeCrashTrace {
    private const val MAX_BYTES = 2 * 1024 * 1024
    private const val MAX_FRAMES = 48

    fun read(input: InputStream): String {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (bytes.size() <= MAX_BYTES) {
            val count = input.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - bytes.size()))
            if (count == -1) break
            bytes.write(buffer, 0, count)
        }
        if (bytes.size() > MAX_BYTES) return "(native trace exceeds 2 MiB)"

        (val crashingTid, val signal, val threads) = try {
            ProtoBuf.decodeFromByteArray(Tombstone.serializer(), bytes.toByteArray())
        } catch (_: IllegalArgumentException) {
            return "(invalid native trace)"
        }

        val frames = threads
            .firstOrNull { it.id == crashingTid }
            ?.thread
            ?.frames
            .orEmpty()

        return buildString {
            signal?.let { (val name, val code) ->
                val description = listOf(name.oneLine(), code.oneLine()).filter { it.isNotBlank() }
                if (description.isNotEmpty()) appendLine(description.joinToString(" / "))
            }

            if (frames.isEmpty()) {
                append("(no native backtrace)")
            } else {
                frames.take(MAX_FRAMES)
                    .forEachIndexed { index, (val relativePc, val function, val functionOffset, val file, val buildId) ->

                        append("#").append(index.toString().padStart(2, '0'))
                        append(" pc ").append(relativePc.toULong().toString(16).padStart(16, '0'))
                        append(" ").append(file.substringAfterLast("/").oneLine().ifBlank { "<unknown>" })

                        if (function.isNotBlank()) {
                            append(" (").append(function.oneLine())
                            append("+").append(functionOffset.toULong()).append(")")
                        }

                        if (buildId.isNotBlank()) {
                            append(" (BuildId: ").append(buildId.oneLine()).append(")")
                        }

                        appendLine()
                    }

                if (frames.size > MAX_FRAMES) append("... ").append(frames.size - MAX_FRAMES).append(" more frames")
            }
        }.trimEnd()
    }
}

private fun String.oneLine() = lineSequence().firstOrNull().orEmpty().take(240)

@Serializable
private data class Tombstone(
    @ProtoNumber(6) val crashingTid: Int = 0,
    @ProtoNumber(10) val signal: Signal? = null,
    @ProtoNumber(16) val threads: List<ThreadEntry> = emptyList(),
)

// On the wire, proto3 map entries are repeated messages with key 1 and value 2.
@Serializable
private data class ThreadEntry(
    @ProtoNumber(1) val id: Int = 0,
    @ProtoNumber(2) val thread: ThreadTrace? = null,
)

@Serializable
private data class ThreadTrace(
    @ProtoNumber(4) val frames: List<Frame> = emptyList(),
)

@Serializable
private data class Signal(
    @ProtoNumber(2) val name: String = "",
    @ProtoNumber(4) val code: String = "",
)

@Serializable
private data class Frame(
    @ProtoNumber(1) val relativePc: Long = 0,
    @ProtoNumber(4) val function: String = "",
    @ProtoNumber(5) val functionOffset: Long = 0,
    @ProtoNumber(6) val file: String = "",
    @ProtoNumber(8) val buildId: String = "",
)
