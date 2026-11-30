package com.klyx.ui.workspace

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klyx.lsp.DiagnosticSeverity
import com.klyx.lsp.EditorLsp
import com.klyx.lsp.LspDocumentUtils
import com.klyx.lsp.LspSessionState
import com.klyx.lsp.messageText
import com.klyx.lsp.restartSession
import com.klyx.runtime.workspace.Document
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
internal fun WorkspaceStatusBar(
    document: Document?,
    readOnly: Boolean,
    modifier: Modifier = Modifier,
) {
    val lsp = koinInject<EditorLsp>()
    val colors = MaterialTheme.colorScheme

    val sessions by lsp.activeSessions.collectAsStateWithLifecycle()
    val tasks by lsp.client.progressItems.collectAsStateWithLifecycle()
    val diagnostics by lsp.client.diagnostics.collectAsStateWithLifecycle()
    val activeId by lsp.editorStore.activeDocumentId.collectAsStateWithLifecycle()
    val cursor by lsp.editorStore.activeCursor.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()

    var showServers by remember { mutableStateOf(false) }
    var showProblems by remember(document?.id) { mutableStateOf(false) }

    val language = document?.let(LspDocumentUtils::languageIdOf)
    val session = sessions[language]

    val uri = document?.let {
        LspDocumentUtils.uriOfOrNull(it, lsp.workspace)
    }

    val problems = remember(uri, diagnostics) {
        val normalized = uri?.let(lsp.client::normalizeUri)

        if (normalized == null) {
            emptyList()
        } else {
            diagnostics.entries.firstOrNull {
                lsp.client.normalizeUri(it.key) == normalized
            }?.value.orEmpty()
        }
    }

    val errors = problems.count {
        it.severity == DiagnosticSeverity.Error || it.severity == null
    }

    val warnings = problems.count {
        it.severity == DiagnosticSeverity.Warning
    }

    val warningColor = StatusBarDefaults.warningColor()
    val task = tasks.values.firstOrNull()

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surfaceContainerLow,
    ) {
        Column {
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.outlineVariant.copy(alpha = 0.6f),
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
            ) {
                val compact = maxWidth < 520.dp
                val veryCompact = maxWidth < 340.dp

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 32.dp else 28.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (document != null) {
                        ProblemsStatus(
                            errors = errors,
                            warnings = warnings,
                            warningColor = warningColor,
                            onClick = { showProblems = true },
                        )
                    }

                    if (task != null) {
                        if (document != null) {
                            StatusSeparator()
                        }

                        StatusBarItem(
                            onClick = { showServers = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            StatusProgress()

                            if (!compact) {
                                StatusText(
                                    text = buildString {
                                        append(task.title)

                                        task.percentage?.let {
                                            append(" · $it%")
                                        }
                                    },
                                    modifier = Modifier.weight(
                                        weight = 1f,
                                        fill = false,
                                    ),
                                )
                            } else if (!veryCompact) {
                                task.percentage?.let {
                                    StatusText("$it%")
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    if (readOnly && document != null) {
                        StatusBarItem {
                            StatusIcon(
                                icon = Icons.Outlined.Lock,
                                description = "Read-only",
                            )

                            if (!compact) {
                                StatusText("Read-only")
                            }
                        }

                        StatusSeparator()
                    }

                    cursor?.takeIf {
                        document != null && activeId == document.id
                    }?.let { (val line, val column) ->
                        StatusBarItem {
                            StatusText(
                                if (compact) {
                                    "${line + 1}:${column + 1}"
                                } else {
                                    "Ln ${line + 1}, Col ${column + 1}"
                                },
                            )
                        }

                        StatusSeparator()
                    }

                    StatusBarItem(onClick = { showServers = true }) {
                        LspStatusIndicator(session)

                        StatusText(
                            text = languageLabel(language, compact),
                            modifier = Modifier.widthIn(max = if (compact) 80.dp else 160.dp),
                        )
                    }
                }
            }
        }
    }

    if (showServers) {
        StatusDialog(
            title = "Language Servers",
            onDismiss = { showServers = false },
        ) {
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    StatusSectionTitle("Active servers")
                }

                if (sessions.isEmpty()) {
                    item {
                        StatusEmptyText("No language servers running.")
                    }
                }

                items(
                    items = sessions.entries.toList(),
                    key = { "server:${it.key}" },
                ) { entry ->
                    val id = entry.key
                    val state = entry.value

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LspStatusIndicator(state)

                        Column(Modifier.weight(1f)) {
                            Text(
                                text = languageLabel(id),
                                style = MaterialTheme.typography.bodyMedium,
                            )

                            Text(
                                text = state.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                        }

                        TextButton(
                            onClick = {
                                scope.launch {
                                    val _ = lsp.restartSession(id)
                                }
                            },
                            enabled = document != null &&
                                    id == language &&
                                    activeId == document.id &&
                                    state != LspSessionState.Starting,
                        ) {
                            Text("Restart")
                        }
                    }
                }

                item {
                    HorizontalDivider()
                }

                item {
                    StatusSectionTitle("Background tasks")
                }

                if (tasks.isEmpty()) {
                    item {
                        StatusEmptyText("No background tasks running.")
                    }
                }

                items(
                    items = tasks.entries.toList(),
                    key = { "task:${it.key}" },
                ) { entry ->
                    (val title, val message, val percentage) = entry.value

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )

                            percentage?.let {
                                StatusText("$it%")
                            }
                        }

                        if (percentage != null) {
                            LinearProgressIndicator(
                                progress = {
                                    (percentage.toFloat() / 100f).coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        message
                            ?.takeIf { it.isNotBlank() }
                            ?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                    }
                }
            }
        }
    }

    if (showProblems) {
        StatusDialog(
            title = "Problems",
            onDismiss = { showProblems = false },
        ) {
            if (problems.isEmpty()) {
                StatusEmptyText("No problems in this file.")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(problems) { problem ->
                        val (line, character) = problem.range.start
                        val severity = problem.severity ?: DiagnosticSeverity.Error

                        val color = when (severity) {
                            DiagnosticSeverity.Error -> colors.error
                            DiagnosticSeverity.Warning -> warningColor
                            else -> colors.primary
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatusIcon(
                                icon = if (severity == DiagnosticSeverity.Warning) {
                                    Icons.Outlined.WarningAmber
                                } else {
                                    Icons.Outlined.ErrorOutline
                                },
                                color = color,
                                description = severity.toString(),
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = problem.messageText(),
                                    style = MaterialTheme.typography.bodyMedium,
                                )

                                Text(
                                    text = "Ln ${line + 1u}, Col ${character + 1u}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBarItem(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    val background by animateColorAsState(
        targetValue = if (hovered && onClick != null) {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(120),
        label = "StatusBarItemBackground",
    )

    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(background)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        content = content,
    )
}

@Composable
private fun StatusText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun StatusIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    description: String? = null,
) {
    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = color,
        modifier = modifier.size(13.dp),
    )
}

@Composable
private fun StatusSeparator() {
    Box(
        modifier = Modifier
            .height(12.dp)
            .width(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    )
}

@Composable
private fun StatusProgress() {
    CircularProgressIndicator(
        modifier = Modifier.size(12.dp),
        color = MaterialTheme.colorScheme.primary,
        strokeWidth = 1.5.dp,
    )
}

@Composable
private fun ProblemsStatus(
    errors: Int,
    warnings: Int,
    warningColor: Color,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    val errorColor = if (errors > 0) {
        colors.error
    } else {
        colors.onSurfaceVariant
    }

    val resolvedWarningColor = if (warnings > 0) {
        warningColor
    } else {
        colors.onSurfaceVariant
    }

    StatusBarItem(
        modifier = Modifier.semantics {
            contentDescription = "Problems, $errors errors and $warnings warnings"
        },
        onClick = onClick,
    ) {
        StatusIcon(
            icon = Icons.Outlined.ErrorOutline,
            color = errorColor,
        )

        StatusText(
            text = errors.toString(),
            color = errorColor,
        )

        Spacer(Modifier.width(2.dp))

        StatusIcon(
            icon = Icons.Outlined.WarningAmber,
            color = resolvedWarningColor,
        )

        StatusText(
            text = warnings.toString(),
            color = resolvedWarningColor,
        )
    }
}

@Composable
private fun LspStatusIndicator(
    state: LspSessionState?,
) {
    val colors = MaterialTheme.colorScheme

    if (state == LspSessionState.Starting) {
        StatusProgress()
        return
    }

    val color = when {
        state == null -> colors.onSurfaceVariant.copy(alpha = 0.5f)
        state == LspSessionState.Error -> colors.error
        state.name.equals("Running", ignoreCase = true) ||
                state.name.equals("Ready", ignoreCase = true) -> StatusBarDefaults.successColor()

        else -> colors.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .size(6.dp)
            .background(color, CircleShape)
            .semantics {
                contentDescription = state?.name ?: "No language server"
            },
    )
}

private object StatusBarDefaults {

    @Composable
    fun warningColor(): Color =
        if (isSystemInDarkThemeForStatusBar()) {
            Color(0xFFE5B567)
        } else {
            Color(0xFF946200)
        }

    @Composable
    fun successColor(): Color =
        if (isSystemInDarkThemeForStatusBar()) {
            Color(0xFF89C6A3)
        } else {
            Color(0xFF287A48)
        }
}

@Composable
private fun isSystemInDarkThemeForStatusBar(): Boolean =
    MaterialTheme.colorScheme.surface.luminance() < 0.5f

private fun languageLabel(
    language: String?,
    compact: Boolean = false,
): String = when (language) {
    null -> if (compact) "LSP" else "Language servers"
    "plaintext" -> "Plain text"
    "javascript" -> "JavaScript"
    "typescript" -> "TypeScript"
    "javascriptreact" -> "JavaScript JSX"
    "typescriptreact" -> "TypeScript JSX"
    "cpp" -> "C++"
    "csharp" -> "C#"
    "json" -> "JSON"
    "yaml" -> "YAML"
    "html" -> "HTML"
    "css" -> "CSS"
    else -> language.replaceFirstChar { it.uppercase() }
}

@Composable
private fun StatusSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun StatusEmptyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun StatusDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = content,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
