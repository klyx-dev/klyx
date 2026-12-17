package com.klyx.lsp.server.internal

import com.klyx.lsp.CancelParams
import com.klyx.lsp.ConfigurationParams
import com.klyx.lsp.DefinitionParams
import com.klyx.lsp.ErrorCodes
import com.klyx.lsp.IntRequestId
import com.klyx.lsp.LogMessageParams
import com.klyx.lsp.Message
import com.klyx.lsp.MessageActionItem
import com.klyx.lsp.NotificationMessage
import com.klyx.lsp.Position
import com.klyx.lsp.PublishDiagnosticsParams
import com.klyx.lsp.ReferenceContext
import com.klyx.lsp.ReferenceParams
import com.klyx.lsp.RequestMessage
import com.klyx.lsp.ResponseError
import com.klyx.lsp.ResponseMessage
import com.klyx.lsp.ShowMessageParams
import com.klyx.lsp.ShowMessageRequestParams
import com.klyx.lsp.TextDocumentIdentifier
import com.klyx.lsp.server.LanguageClient
import com.klyx.lsp.server.ResponseErrorException
import com.klyx.lsp.types.LSPAny
import com.klyx.lsp.types.LSPArray
import com.klyx.lsp.types.LSPObject
import com.klyx.lsp.types.OneOf
import com.klyx.lsp.types.asRight
import com.klyx.lsp.types.fold
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.io.Buffer
import kotlinx.io.RawSink
import kotlinx.io.readTo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.milliseconds

class JsonRpcConnectionTest : FunSpec({

    val json = Json {
        prettyPrint = false
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    data class TestSetup(
        val connection: JsonRpcConnection,
        val clientToServer: TestStream,
        val serverToClient: TestStream,
        val scope: CoroutineScope
    )

    fun createTestSetup(): TestSetup {
        val clientToServer = TestStream()
        val serverToClient = TestStream()
        val client = object : LanguageClient {
            override suspend fun publishDiagnostics(params: PublishDiagnosticsParams) {
                TODO("Not yet implemented")
            }

            override suspend fun configuration(params: ConfigurationParams): List<LSPAny> {
                TODO("Not yet implemented")
            }

            override suspend fun showMessage(params: ShowMessageParams) {
                TODO("Not yet implemented")
            }

            override suspend fun showMessageRequest(params: ShowMessageRequestParams): MessageActionItem? {
                TODO("Not yet implemented")
            }

            override suspend fun logMessage(params: LogMessageParams) {
                TODO("Not yet implemented")
            }

            override suspend fun telemetryEvent(params: OneOf<LSPObject, LSPArray>) {
                TODO("Not yet implemented")
            }
        }
        val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

        val connection = JsonRpcConnection(
            readMessage = { clientToServer.readMessage(json) },
            output = serverToClient.asSink(),
            client = client,
            json = json,
            scope = scope
        )

        connection.start()
        return TestSetup(connection, clientToServer, serverToClient, scope)
    }

    fun TestSetup.cleanup() {
        scope.cancel()
        clientToServer.close()
        serverToClient.close()
    }

    test("references decodes locations from multiple files with exact cursor positions") {
        val setup = createTestSetup()
        try {
            val service = TextDocumentServiceImpl(setup.connection, json)
            val params = ReferenceParams(
                textDocument = TextDocumentIdentifier("file:///a.cpp"),
                position = Position(1, 2),
                context = ReferenceContext(true)
            )
            val pending = setup.scope.async(start = CoroutineStart.UNDISPATCHED) { service.references(params) }
            val range = """{"start":{"line":3,"character":8},"end":{"line":3,"character":9}}"""
            val locations = """[{"uri":"file:///a.cpp","range":$range},{"uri":"file:///b.cpp","range":$range}]"""
            val response = ResponseMessage(
                id = IntRequestId(0),
                result = json.parseToJsonElement(locations),
                error = null
            )
            setup.clientToServer.writeMessage(json.encodeToString(response))
            val hits = pending.await().orEmpty()
            hits.map { it.uri } shouldBe listOf("file:///a.cpp", "file:///b.cpp")
            hits.last().range.start shouldBe Position(3, 8)
            val request = setup.serverToClient.readFrame()
            request shouldContain "textDocument/references"
            request shouldContain "\"includeDeclaration\":true"
        } finally {
            setup.cleanup()
        }
    }

    test("definition accepts a location, location arrays, links without an origin range, and null") {
        val setup = createTestSetup()
        try {
            val service = TextDocumentServiceImpl(setup.connection, json)
            val params = DefinitionParams(TextDocumentIdentifier("file:///origin.kt"), Position(1, 3))
            val range = """{"start":{"line":2,"character":1},"end":{"line":2,"character":3}}"""
            val location = """{"uri":"file:///target.kt","range":$range}"""
            val link = """{"targetUri":"file:///target.kt","targetRange":$range,"targetSelectionRange":$range}"""
            val replies = listOf(location, "[$location]", "[$link]", "[]", "null")
            replies.forEachIndexed { index, reply ->
                val pending = setup.scope.async(start = CoroutineStart.UNDISPATCHED) {
                    service.definition(params)
                }
                val response = ResponseMessage(
                    id = IntRequestId(index),
                    result = json.parseToJsonElement(reply),
                    error = null
                )
                setup.clientToServer.writeMessage(json.encodeToString(response))
                val uri = pending.await()?.fold({ it.firstOrNull()?.uri }, { it.firstOrNull()?.targetUri })
                uri shouldBe if (index < 3) "file:///target.kt" else null
            }
        } finally {
            setup.cleanup()
        }
    }

    test("should send notification") {
        val setup = createTestSetup()

        setup.connection.sendNotification(
            method = "test/notification",
            params = buildJsonObject { put("data", "test") }
        )

        val written = setup.serverToClient.readFrame()
        written shouldContain "test/notification"
        written shouldContain "\"data\":\"test\""

        setup.cleanup()
    }

    test("should handle incoming notification") {
        val setup = createTestSetup()

        val receivedMethod = CompletableDeferred<String>()

        setup.connection.handleServerNotification("test/notification") { _, notification ->
            receivedMethod.complete(notification.method)
        }

        val notification = NotificationMessage(
            method = "test/notification",
            params = buildJsonObject { put("data", "test") }
        )
        val notificationJson = json.encodeToString(notification)
        setup.clientToServer.writeMessage(notificationJson)

        withTimeout(5000.milliseconds) { receivedMethod.await() } shouldBe "test/notification"

        setup.cleanup()
    }

    test("should handle incoming request and send response") {
        val setup = createTestSetup()

        setup.connection.handleServerRequest("test/request") { request ->
            ResponseMessage(
                id = request.id,
                result = buildJsonObject { put("handled", true) },
                error = null
            )
        }

        val request = RequestMessage(
            id = IntRequestId(1),
            method = "test/request",
            params = buildJsonObject { put("param", "value") }.asRight()
        )
        val requestJson = json.encodeToString(request)
        setup.clientToServer.writeMessage(requestJson)

        val written = setup.serverToClient.readFrame()
        written shouldContain "\"handled\":true"

        setup.cleanup()
    }

    test("should send request and receive response") {
        val setup = createTestSetup()

        val responseJob = setup.scope.launch {
            val _ = setup.serverToClient.readFrame()

            val response = ResponseMessage(
                id = IntRequestId(0),
                result = buildJsonObject { put("status", "ok") },
                error = null
            )
            val responseJson = json.encodeToString(response)
            setup.clientToServer.writeMessage(responseJson)
        }

        val result = setup.connection.sendRequest(
            method = "test/method",
            params = buildJsonObject { put("key", "value") }
        )

        result.id shouldBe IntRequestId(0)
        result.result.shouldNotBeNull()
        result.error.shouldBeNull()

        responseJob.cancel()
        setup.cleanup()
    }

    test("should return method not found for unknown request") {
        val setup = createTestSetup()

        val request = RequestMessage(
            id = IntRequestId(1),
            method = "unknown/method",
            params = null
        )
        val requestJson = json.encodeToString(request)
        setup.clientToServer.writeMessage(requestJson)

        val written = setup.serverToClient.readFrame()
        written shouldContain "Method not found"
        written shouldContain "unknown/method"

        setup.cleanup()
    }

    test("should handle request cancellation") {
        val setup = createTestSetup()

        val jobCancelled = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()

        setup.connection.handleServerRequest("slow/method") { request ->
            try {
                started.complete(Unit)
                delay(5000.milliseconds)
                ResponseMessage(request.id, buildJsonObject { put("done", true) }, null)
            } catch (e: CancellationException) {
                jobCancelled.complete(Unit)
                throw e
            }
        }

        val request = RequestMessage(
            id = IntRequestId(42),
            method = "slow/method",
            params = null
        )
        val requestJson = json.encodeToString(request)
        setup.clientToServer.writeMessage(requestJson)

        withTimeout(5000.milliseconds) { started.await() }

        val cancelNotification = NotificationMessage(
            method = "$/cancelRequest",
            params = json.encodeToJsonElement(CancelParams(IntRequestId(42)))
        )
        val cancelJson = json.encodeToString(cancelNotification)
        setup.clientToServer.writeMessage(cancelJson)

        withTimeout(5000.milliseconds) { jobCancelled.await() }

        setup.cleanup()
    }

    test("should handle response error") {
        val setup = createTestSetup()

        val responseJob = setup.scope.launch {
            val _ = setup.serverToClient.readFrame()

            val response = ResponseMessage(
                id = IntRequestId(0),
                result = null,
                error = ResponseError(
                    code = ErrorCodes.InternalError,
                    message = "Something went wrong",
                    data = null
                )
            )
            val responseJson = json.encodeToString(response)
            setup.clientToServer.writeMessage(responseJson)
        }

        val exception = shouldThrow<ResponseErrorException> {
            setup.connection.sendRequest("test/method", buildJsonObject { put("key", "value") })
        }

        exception.message shouldContain "Something went wrong"

        responseJob.cancel()
        setup.cleanup()
    }

    test("should auto-increment request IDs") {
        val setup = createTestSetup()

        val responseJob = setup.scope.launch {
            repeat(3) { i ->
                val _ = setup.serverToClient.readFrame()

                val response = ResponseMessage(
                    id = IntRequestId(i),
                    result = buildJsonObject { put("index", i) },
                    error = null
                )
                val responseJson = json.encodeToString(response)
                setup.clientToServer.writeMessage(responseJson)
            }
        }

        val results = mutableListOf<ResponseMessage>()
        repeat(3) {
            val result = setup.connection.sendRequest("test/method")
            results.add(result)
        }

        results[0].id shouldBe IntRequestId(0)
        results[1].id shouldBe IntRequestId(1)
        results[2].id shouldBe IntRequestId(2)

        responseJob.cancel()
        setup.cleanup()
    }

    test("should handle handler errors gracefully") {
        val setup = createTestSetup()

        setup.connection.handleServerRequest("error/method") { _ ->
            throw RuntimeException("Handler error")
        }

        val request = RequestMessage(
            id = IntRequestId(1),
            method = "error/method",
            params = null
        )
        val requestJson = json.encodeToString(request)
        setup.clientToServer.writeMessage(requestJson)

        val written = setup.serverToClient.readFrame()
        written shouldContain "Internal error"
        written shouldContain "Handler error"

        setup.cleanup()
    }

    test("should decode typed response") {
        val setup = createTestSetup()

        val responseJob = setup.scope.launch {
            val _ = setup.serverToClient.readFrame()

            val response = ResponseMessage(
                id = IntRequestId(0),
                result = buildJsonObject {
                    put("name", "Test")
                    put("value", 42)
                },
                error = null
            )
            val responseJson = json.encodeToString(response)
            setup.clientToServer.writeMessage(responseJson)
        }

        val result = setup.connection.sendRequest<JsonObject, LSPAny?>("test/method", null)

        result.toString() shouldContain "\"name\":\"Test\""
        result.toString() shouldContain "\"value\":42"

        responseJob.cancel()
        setup.cleanup()
    }
})

private class TestStream {
    private val channel = Channel<ByteArray>(Channel.UNLIMITED)

    fun writeMessage(message: String) {
        val content = message.encodeToByteArray()
        val header = "$CONTENT_LEN_HEADER${content.size}$HEADER_DELIMITER".encodeToByteArray()
        channel.trySend(header + content)
    }

    fun close() {
        channel.close()
    }

    suspend fun readMessage(json: Json): Message? {
        val frame = channel.receiveCatching().getOrNull() ?: return null
        return JsonRpcReader(Buffer().apply { write(frame) }, json).readMessage()
    }

    fun asSink(): RawSink = object : RawSink {
        private val writeBuffer = Buffer()

        override fun write(source: Buffer, byteCount: Long) {
            val _ = source.readAtMostTo(writeBuffer, byteCount)
        }

        override fun flush() {
            if (writeBuffer.size > 0) {
                val bytes = ByteArray(writeBuffer.size.toInt())
                writeBuffer.readTo(bytes)
                channel.trySend(bytes)
            }
        }

        override fun close() {
            flush()
            channel.close()
        }
    }

    suspend fun readFrame(): String = withTimeout(5000.milliseconds) {
        channel.receive().decodeToString()
    }
}
