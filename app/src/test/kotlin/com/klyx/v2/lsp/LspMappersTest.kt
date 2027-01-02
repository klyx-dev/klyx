package com.klyx.v2.lsp

import com.itsvks.haumea.language.diagnostic.DiagnosticSeverity as HaumeaSeverity
import com.itsvks.haumea.language.inlay.InlayHintKind as HaumeaInlayKind
import com.itsvks.haumea.syntax.StyleId
import com.klyx.core.settings.CustomLspServer
import com.klyx.lsp.CodeLens
import com.klyx.lsp.Color as LspColor
import com.klyx.lsp.ColorInformation
import com.klyx.lsp.Command
import com.klyx.lsp.CompletionItem
import com.klyx.lsp.Diagnostic
import com.klyx.lsp.DiagnosticSeverity
import com.klyx.lsp.DocumentSymbol
import com.klyx.lsp.InlayHint
import com.klyx.lsp.InlayHintKind
import com.klyx.lsp.Location
import com.klyx.lsp.OffsetRange
import com.klyx.lsp.ParameterInformation
import com.klyx.lsp.Position
import com.klyx.lsp.Range
import com.klyx.lsp.SemanticTokensLegend
import com.klyx.lsp.SignatureHelp
import com.klyx.lsp.SignatureInformation
import com.klyx.lsp.SymbolKind
import com.klyx.lsp.types.asLeft
import com.klyx.lsp.types.asRight
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.io.File

class LspMappersTest : FunSpec({
    test("maps LSP Diagnostic and InlayHint to Haumea types") {
        val diag = Diagnostic(
            range = Range(Position(2, 4), Position(2, 10)),
            message = "Unresolved reference".asLeft(),
            severity = DiagnosticSeverity.Warning,
            source = "kotlin-lsp",
        )
        val mappedDiag = diag.toHaumea()
        mappedDiag.severity shouldBe HaumeaSeverity.Warning
        mappedDiag.range.startLine shouldBe 2
        mappedDiag.range.startColumn shouldBe 4
        mappedDiag.range.endColumn shouldBe 10
        mappedDiag.message shouldBe "Unresolved reference"
        mappedDiag.source shouldBe "kotlin-lsp"

        val hint = InlayHint(
            position = Position(1, 8),
            label = ": String".asLeft(),
            kind = InlayHintKind.Type,
            paddingLeft = true,
        )
        val mappedHint = hint.toHaumea()
        mappedHint.line shouldBe 1
        mappedHint.column shouldBe 8
        mappedHint.label shouldBe ": String"
        mappedHint.kind shouldBe HaumeaInlayKind.Type
        mappedHint.paddingLeft shouldBe true
    }

    test("LspRegistry overrides defaults with custom servers") {
        LspRegistry.replaceCustomServers(
            listOf(
                CustomLspServer(
                    languageId = "kotlin",
                    extensions = listOf(".kt", "kts"),
                    command = "custom-kt-lsp",
                    port = 9999,
                    manualSocket = true,
                ),
            ),
        )
        try {
            val spec = LspRegistry.specForFileName("Main.kt")!!
            spec.command shouldBe "custom-kt-lsp"
            spec.effectivePort() shouldBe 9999
            spec.transport shouldBe LspTransport.TcpSocket
        } finally {
            LspRegistry.replaceCustomServers(emptyList())
        }
    }

    test("fileToRfcUri and normalizeLspUri produce matching RFC 8089 file URIs") {
        val dir = File("/tmp/klyx lsp test/src/main.rs")
        val rfc = fileToRfcUri(dir)
        rfc shouldBe "file:///tmp/klyx%20lsp%20test/src/main.rs"
        normalizeLspUri("file:/tmp/klyx%20lsp%20test/src/main.rs") shouldBe normalizeLspUri(rfc)
    }

    test("rankLspCompletions keeps prefix matches above self:: and sorts by sortText") {
        extractIdentifierPrefix("    pr", 0, 6) shouldBe "pr"
        val items = listOf(
            CompletionItem(label = "self::foo", filterText = "self::foo", sortText = "0000"),
            CompletionItem(label = "print!", filterText = "print", sortText = "0010"),
            CompletionItem(label = "println!", filterText = "println", sortText = "0005"),
            CompletionItem(label = "expr", filterText = "expr", sortText = "0001"),
            CompletionItem(label = "xyz", filterText = "xyz", sortText = "0000"),
        )
        val ranked = rankLspCompletions(items, "pr")
        ranked.map { it.label } shouldBe listOf("println!", "print!", "expr")
    }

    test("decodeSemanticTokens decodes relative deltas and maps StyleIds") {
        val legend = SemanticTokensLegend(
            tokenTypes = listOf("function", "variable", "unknown"),
            tokenModifiers = emptyList(),
        )
        // line 1 col 4 len 3 function; line 1 col 8 len 1 variable; line 3 col 2 len 4 unknown
        val data = listOf(1u, 4u, 3u, 0u, 0u, 0u, 4u, 1u, 1u, 0u, 2u, 2u, 4u, 2u, 0u)
        val tokens = decodeSemanticTokens(data, legend)
        tokens.size shouldBe 2
        tokens[0].line shouldBe 1
        tokens[0].startColumn shouldBe 4
        tokens[0].endColumn shouldBe 7
        tokens[0].styleId shouldBe StyleId.Function
        tokens[1].line shouldBe 1
        tokens[1].startColumn shouldBe 8
        tokens[1].endColumn shouldBe 9
        tokens[1].styleId shouldBe StyleId.Variable
    }

    test("maps CodeLens, ColorInformation, SignatureHelp, DocumentSymbol, and Locations") {
        val lens = CodeLens(
            range = Range(Position(4, 0), Position(4, 5)),
            command = Command(title = "3 references", command = "lsp.showRefs"),
        ).toHaumea()!!
        lens.line shouldBe 4
        lens.title shouldBe "3 references"
        lens.command shouldBe "lsp.showRefs"

        val color = ColorInformation(
            range = Range(Position(0, 0), Position(0, 7)),
            color = LspColor(red = 1f, green = 0.5f, blue = 0f, alpha = 1f),
        ).toHaumea()
        color.color.red shouldBe 1f
        color.color.blue shouldBe 0f

        val sig = SignatureHelp(
            signatures = listOf(
                SignatureInformation(
                    label = "fn add(a: i32, b: i32)",
                    documentation = "Adds two numbers".asLeft(),
                    parameters = listOf(
                        ParameterInformation(label = OffsetRange(7, 13).asRight(), documentation = null),
                        ParameterInformation(label = "b: i32".asLeft(), documentation = null),
                    ),
                    activeParameter = 1u,
                ),
            ),
            activeSignature = 0u,
            activeParameter = 0u,
        ).toHaumea()!!
        sig.activeParameter shouldBe 1
        sig.signatures[0].parameters[0].label shouldBe "a: i32"
        sig.signatures[0].parameters[0].labelRange shouldBe (7..<13)
        sig.signatures[0].parameters[1].label shouldBe "b: i32"

        val symbols = flattenDocumentSymbols(
            listOf(
                DocumentSymbol(
                    name = "Foo",
                    detail = null,
                    kind = SymbolKind.Struct,
                    tags = null,
                    deprecated = null,
                    range = Range(Position(0, 0), Position(5, 1)),
                    selectionRange = Range(Position(0, 7), Position(0, 10)),
                    children = listOf(
                        DocumentSymbol(
                            name = "bar",
                            detail = "fn()",
                            kind = SymbolKind.Method,
                            tags = null,
                            deprecated = null,
                            range = Range(Position(1, 4), Position(3, 5)),
                            selectionRange = Range(Position(1, 7), Position(1, 10)),
                            children = null,
                        ),
                    ),
                ),
            ).asLeft(),
        )
        symbols.map { it.name to it.depth } shouldBe listOf("Foo" to 0, "bar" to 1)

        val locs = extractLocations(
            listOf(Location("file:///a.rs", Range(Position(2, 3), Position(2, 6)))).asLeft(),
        )
        locs.single() shouldBe LspLocation("file:///a.rs", 2, 3)
    }
})
