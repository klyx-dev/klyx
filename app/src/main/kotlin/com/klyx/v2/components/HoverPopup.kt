package com.klyx.v2.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itsvks.haumea.language.hover.HoverInfo
import com.itsvks.haumea.language.hover.MarkupKind
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.highlightedCodeBlock
import com.mikepenz.markdown.compose.elements.highlightedCodeFence
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.markdownPadding

@Composable
fun HoverPopupContent(
    info: HoverInfo,
    monoFont: FontFamily,
    modifier: Modifier = Modifier,
) {
    val typography = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val body = typography.bodySmall.copy(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = colors.onSurface,
    )

    Column(
        modifier = modifier
            .heightIn(max = 220.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        if (info.kind == MarkupKind.Markdown) {
            Markdown(
                content = info.contents.trim(),
                colors = markdownColor(
                    text = colors.onSurface,
                    codeBackground = colors.surfaceContainerHighest.copy(alpha = 0.65f),
                    inlineCodeBackground = colors.surfaceContainerHighest.copy(alpha = 0.55f),
                    dividerColor = colors.outlineVariant.copy(alpha = 0.35f),
                    tableBackground = colors.surfaceContainer,
                ),
                padding = markdownPadding(
                    block = 2.dp,
                    list = 1.dp,
                    listItemTop = 0.dp,
                    listItemBottom = 0.dp,
                    codeBlock = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                ),
                typography = markdownTypography(
                    h1 = typography.titleSmall.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold),
                    h2 = typography.titleSmall.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold),
                    h3 = typography.labelLarge.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold),
                    h4 = typography.labelLarge.copy(color = colors.onSurface),
                    h5 = typography.labelMedium.copy(color = colors.onSurface),
                    h6 = typography.labelMedium.copy(color = colors.onSurfaceVariant),
                    text = body,
                    paragraph = body,
                    ordered = body,
                    bullet = body,
                    list = body,
                    table = body,
                    quote = body.copy(fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant),
                    code = body.copy(
                        fontFamily = monoFont,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                    ),
                    inlineCode = body.copy(
                        fontFamily = monoFont,
                        color = colors.primary,
                        fontSize = TextUnit.Unspecified,
                    ),
                    textLink = TextLinkStyles(
                        style = SpanStyle(
                            color = colors.primary,
                            textDecoration = TextDecoration.Underline,
                        ),
                    ),
                ),
                components = markdownComponents(
                    codeBlock = highlightedCodeBlock,
                    codeFence = highlightedCodeFence,
                ),
            )
        } else {
            Text(
                text = info.contents.trim(),
                style = body.copy(fontFamily = monoFont),
            )
        }
    }
}
