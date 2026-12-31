package com.klyx.ui.workspace

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.klyx.core.resources.FontOption
import com.klyx.lsp.HoverState
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.highlightedCodeBlock
import com.mikepenz.markdown.compose.elements.highlightedCodeFence
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.markdownPadding

@Composable
internal fun HoverDocumentation(
    hover: HoverState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    EditorPopupSurface(
        modifier = modifier.widthIn(
            min = 240.dp,
            max = 440.dp,
        ),
    ) {
        Column {
            DocumentationHeader(onDismiss)

            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))

            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    if (hover.isMarkdown) {
                        HoverMarkdown(hover.content)
                    } else {
                        Text(
                            text = hover.content,
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 19.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentationHeader(onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )

        Text(
            text = "Documentation",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )

        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(4.dp))
                .clickable(
                    role = Role.Button,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Dismiss documentation",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun HoverMarkdown(content: String) {
    val typography = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme

    val body = typography.bodySmall.copy(
        fontSize = 12.sp,
        lineHeight = 18.sp,
    )

    val monospace = FontOption.JetBrainsMono.family()

    Markdown(
        content = content,
        modifier = Modifier.fillMaxWidth(),
        padding = markdownPadding(
            block = 2.dp,
            list = 2.dp,
            listItemTop = 1.dp,
            listItemBottom = 1.dp,
        ),
        typography = markdownTypography(
            h1 = typography.titleMedium,
            h2 = typography.titleSmall,
            h3 = typography.titleSmall,
            h4 = typography.labelLarge,
            h5 = typography.labelLarge,
            h6 = typography.labelMedium,
            text = body,
            paragraph = body,
            ordered = body,
            bullet = body,
            list = body,
            table = body,
            quote = body.copy(fontStyle = FontStyle.Italic),
            code = body.copy(
                fontFamily = monospace,
                lineHeight = 16.sp,
            ),
            inlineCode = body.copy(
                fontFamily = monospace,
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
}
