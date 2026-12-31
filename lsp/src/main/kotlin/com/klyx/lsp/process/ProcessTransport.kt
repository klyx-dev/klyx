package com.klyx.lsp.process

import com.klyx.lsp.server.LanguageClient
import com.klyx.lsp.server.LanguageServer
import com.klyx.lsp.server.createLanguageServer
import com.klyx.lsp.transport.LspServerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.RawSink
import kotlinx.io.RawSource
import kotlinx.io.asSink
import kotlinx.io.asSource

data class ProcessStreams(val source: RawSource, val sink: RawSink)

fun Process.asRawStreams(): ProcessStreams =
    ProcessStreams(inputStream.asSource(), outputStream.asSink())

class LspProcessServer(
    val process: Process,
    val server: LanguageServer,
) : LspServerConnection, LanguageServer by server {
    override fun close() {
        try {
            process.destroy()
        } catch (_: Throwable) {
        }
    }
}

suspend fun launchLspProcess(
    builder: ProcessBuilder,
    client: LanguageClient,
): LspProcessServer {
    val process = withContext(Dispatchers.IO) {
        builder.start()
    }

    (val source, val sink) = process.asRawStreams()
    val server = createLanguageServer(client, source, sink)
    return LspProcessServer(process, server)
}
