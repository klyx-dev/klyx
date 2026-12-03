package com.klyx.ui.workspace

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import io.github.lumkit.sweeteditor.SweetEditorController
import io.github.lumkit.sweeteditor.highlight.HighlightDocumentDescriptor
import io.github.lumkit.sweeteditor.highlight.HighlightFeatureFlags
import io.github.lumkit.sweeteditor.highlight.HighlightTheme
import io.github.lumkit.sweeteditor.highlight.SweetLineHighlight
import io.github.lumkit.sweeteditor.highlight.SweetLineHighlightConfig

internal expect val supportsEditorHighlighting: Boolean

@Composable
internal fun DocumentHighlighting(
    controller: SweetEditorController,
    descriptor: HighlightDocumentDescriptor,
    dark: Boolean,
) {
    if (!supportsEditorHighlighting) return

    val palette = remember(dark) { if (dark) HighlightTheme.dark() else HighlightTheme.light() }
    val highlighter = remember(controller, descriptor) {
        SweetLineHighlight(
            SweetLineHighlightConfig(
                document = descriptor,
                features = HighlightFeatureFlags(indentGuides = false),
                theme = palette,
            )
        )
    }
    DisposableEffect(highlighter) {
        highlighter.bind(controller)
        onDispose(highlighter::close)
    }
    LaunchedEffect(highlighter, palette) { highlighter.updateTheme(palette) }
}
