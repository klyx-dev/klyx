package com.klyx.v2.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itsvks.haumea.text.LineEnding
import com.klyx.core.io.name
import com.klyx.core.io.path
import com.klyx.lsp.Diagnostic
import com.klyx.lsp.DiagnosticSeverity
import com.klyx.v2.lsp.LspProgress
import com.klyx.v2.lsp.LspRegistry
import com.klyx.v2.lsp.LspStatus
import com.klyx.v2.lsp.messageText
import com.klyx.v2.workspace.EditorTab
import kotlinx.coroutines.launch

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val CardShape = RoundedCornerShape(20.dp)

@Composable
fun EditorStatusBar(
    tab: EditorTab?,
    lspStatus: LspStatus?,
    diagnostics: List<Diagnostic>,
    progressItems: Map<String, LspProgress>,
    onJumpToDiagnostic: (line: Int, column: Int) -> Unit,
    onToggleLineEnding: () -> Unit,
    onToggleIndentMode: () -> Unit,
    onRestartServer: (languageId: String) -> Unit,
    onStopServer: (languageId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val isDark = colors.surface.luminance() < 0.5f
    val warningColor = if (isDark) Color(0xFFFFB74D) else Color(0xFFEF6C00)
    val runningColor = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)

    var showProblemsSheet by remember(tab?.id) { mutableStateOf(false) }
    var showServersSheet by remember { mutableStateOf(false) }

    val errors = remember(diagnostics) {
        diagnostics.count { it.severity == DiagnosticSeverity.Error || it.severity == null }
    }
    val warnings = remember(diagnostics) {
        diagnostics.count { it.severity == DiagnosticSeverity.Warning }
    }
    val activeProgress = progressItems.values.firstOrNull()
    val spec = remember(tab?.file?.path) {
        tab?.file?.let { LspRegistry.specForFileName(it.name) }
    }

    Surface(
        color = colors.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            if (activeProgress != null) {
                val pct = activeProgress.percentage
                if (pct != null && pct in 0..100) {
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                }
            } else {
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (tab != null) {
                    StatusItemChip(
                        onClick = { showProblemsSheet = true },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = "Errors",
                            tint = if (errors > 0) colors.error else colors.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = errors.toString(),
                            style = typography.labelSmall.copy(fontSize = 11.sp),
                            color = if (errors > 0) colors.error else colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Warnings",
                            tint = if (warnings > 0) warningColor else colors.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = warnings.toString(),
                            style = typography.labelSmall.copy(fontSize = 11.sp),
                            color = if (warnings > 0) warningColor else colors.onSurfaceVariant,
                        )
                    }

                    if (spec != null) {
                        StatusItemChip(
                            onClick = { showServersSheet = true },
                        ) {
                            when (lspStatus) {
                                LspStatus.Starting -> {
                                    CircularProgressIndicator(
                                        strokeWidth = 1.5.dp,
                                        modifier = Modifier.size(11.dp),
                                    )
                                }

                                is LspStatus.Running -> {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(runningColor),
                                    )
                                }

                                is LspStatus.Failed -> {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(colors.error),
                                    )
                                }

                                LspStatus.Stopped, null -> {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(colors.onSurfaceVariant.copy(alpha = 0.45f)),
                                    )
                                }
                            }
                            val label = when {
                                activeProgress != null -> activeProgress.title
                                lspStatus is LspStatus.Running -> lspStatus.serverName ?: spec.languageId
                                lspStatus == LspStatus.Starting -> "Starting"
                                lspStatus is LspStatus.Failed -> "LSP error"
                                else -> "LSP"
                            }
                            Text(
                                text = label,
                                style = typography.labelSmall.copy(fontSize = 11.sp),
                                color = if (lspStatus is LspStatus.Failed) colors.error else colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val pos = tab.state.cursorPosition()
                        StatusTextItem("Ln ${pos.line + 1}, Col ${pos.column + 1}")

                        val indentText = if (tab.state.settings.useTabs) {
                            "Tabs: ${tab.state.settings.indentSize}"
                        } else {
                            "Spaces: ${tab.state.settings.indentSize}"
                        }
                        StatusItemChip(onClick = onToggleIndentMode) {
                            Text(
                                text = indentText,
                                style = typography.labelSmall.copy(fontSize = 11.sp),
                                color = colors.onSurfaceVariant,
                            )
                        }

                        val eol = when (tab.state.lineEnding) {
                            LineEnding.LF -> "LF"
                            LineEnding.CRLF -> "CRLF"
                        }
                        StatusItemChip(onClick = onToggleLineEnding) {
                            Text(
                                text = eol,
                                style = typography.labelSmall.copy(fontSize = 11.sp),
                                color = colors.onSurfaceVariant,
                            )
                        }

                        val langLabel = when (val id = tab.state.language.id.lowercase()) {
                            "plaintext", "" -> "Plain Text"
                            "cpp" -> "C++"
                            "csharp" -> "C#"
                            "javascript" -> "JavaScript"
                            "typescript" -> "TypeScript"
                            else -> id.replaceFirstChar { it.uppercase() }
                        }
                        StatusTextItem(langLabel)
                    }
                } else {
                    Text(
                        text = "Ready",
                        style = typography.labelSmall.copy(fontSize = 11.sp),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }

    if (tab != null) {
        ProblemsSheet(
            visible = showProblemsSheet,
            title = tab.title,
            diagnostics = diagnostics,
            warningColor = warningColor,
            runningColor = runningColor,
            onDismiss = { showProblemsSheet = false },
            onSelect = { diag ->
                onJumpToDiagnostic(
                    diag.range.start.line.toInt() + 1,
                    diag.range.start.character.toInt() + 1,
                )
            },
        )
    }

    LspStatusSheet(
        visible = showServersSheet,
        languageId = spec?.languageId,
        serverCommand = spec?.command,
        status = lspStatus ?: LspStatus.Stopped,
        progress = activeProgress,
        runningColor = runningColor,
        onDismiss = { showServersSheet = false },
        onRestart = { spec?.let { onRestartServer(it.languageId) } },
        onStop = { spec?.let { onStopServer(it.languageId) } },
    )
}

@Composable
private fun StatusItemChip(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        content()
    }
}

@Composable
private fun StatusTextItem(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

@Composable
private fun StatusSheetCloseButton(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.size(34.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close",
                tint = colors.onSurface,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProblemsSheet(
    visible: Boolean,
    title: String,
    diagnostics: List<Diagnostic>,
    warningColor: Color,
    runningColor: Color,
    onDismiss: () -> Unit,
    onSelect: (Diagnostic) -> Unit,
) {
    if (!visible) return

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
    )
    val scope = rememberCoroutineScope()
    val dismissWithAnimation: (() -> Unit) -> Unit = { afterDismiss ->
        if (sheetState.targetValue != SheetValue.Hidden) {
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                if (!sheetState.isVisible) {
                    onDismiss()
                    afterDismiss()
                }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = SheetShape,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            if (diagnostics.isEmpty()) runningColor.copy(alpha = 0.14f) else colors.errorContainer,
                            RoundedCornerShape(12.dp),
                        ),
                ) {
                    Icon(
                        imageVector = if (diagnostics.isEmpty()) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (diagnostics.isEmpty()) runningColor else colors.onErrorContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Problems",
                        style = typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    Text(
                        text = "$title · ${diagnostics.size} ${if (diagnostics.size == 1) "item" else "items"}",
                        style = typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusSheetCloseButton(onClick = { dismissWithAnimation {} })
            }

            if (diagnostics.isEmpty()) {
                Surface(
                    shape = CardShape,
                    color = colors.surfaceContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No problems reported for this file.",
                        style = typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                    )
                }
            } else {
                Surface(
                    shape = CardShape,
                    color = colors.surfaceContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    LazyColumn {
                        itemsIndexed(diagnostics) { index, diag ->
                            val icon = when (diag.severity) {
                                DiagnosticSeverity.Error, null -> Icons.Outlined.ErrorOutline
                                DiagnosticSeverity.Warning -> Icons.Outlined.WarningAmber
                                else -> Icons.Outlined.Info
                            }
                            val tint = when (diag.severity) {
                                DiagnosticSeverity.Error, null -> colors.error
                                DiagnosticSeverity.Warning -> warningColor
                                else -> colors.primary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { dismissWithAnimation { onSelect(diag) } }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(17.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = diag.messageText(),
                                        style = typography.bodyMedium,
                                        color = colors.onSurface,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = colors.surfaceContainerHighest,
                                        ) {
                                            Text(
                                                text = "Ln ${diag.range.start.line.toInt() + 1}, Col ${diag.range.start.character.toInt() + 1}",
                                                style = typography.labelSmall.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.sp,
                                                ),
                                                color = colors.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (!diag.source.isNullOrBlank()) {
                                            Text(
                                                text = diag.source.orEmpty(),
                                                style = typography.labelSmall,
                                                color = colors.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                            if (index < diagnostics.lastIndex) {
                                HorizontalDivider(
                                    color = colors.outlineVariant.copy(alpha = 0.25f),
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LspStatusSheet(
    visible: Boolean,
    languageId: String?,
    serverCommand: String?,
    status: LspStatus,
    progress: LspProgress?,
    runningColor: Color,
    onDismiss: () -> Unit,
    onRestart: () -> Unit,
    onStop: () -> Unit,
) {
    if (!visible || languageId == null) return

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
    )
    val scope = rememberCoroutineScope()
    val dismissWithAnimation: (() -> Unit) -> Unit = { afterDismiss ->
        if (sheetState.targetValue != SheetValue.Hidden) {
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                if (!sheetState.isVisible) {
                    onDismiss()
                    afterDismiss()
                }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    val statusText = when (status) {
        is LspStatus.Running -> "Running"
        LspStatus.Starting -> "Starting…"
        is LspStatus.Failed -> status.reason
        LspStatus.Stopped -> "Stopped"
    }
    val statusColor = when (status) {
        is LspStatus.Running -> runningColor
        is LspStatus.Failed -> colors.error
        else -> colors.onSurfaceVariant
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = SheetShape,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .background(colors.primaryContainer, RoundedCornerShape(12.dp)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Memory,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = (status as? LspStatus.Running)?.serverName ?: serverCommand ?: "Language server",
                        style = typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = languageId,
                        style = typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = colors.onSurfaceVariant,
                    )
                }
                StatusSheetCloseButton(onClick = { dismissWithAnimation {} })
            }

            Surface(
                shape = CardShape,
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (status == LspStatus.Starting) {
                            CircularProgressIndicator(
                                strokeWidth = 1.8.dp,
                                modifier = Modifier.size(12.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusColor),
                            )
                        }
                        Text(
                            text = statusText,
                            style = typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = statusColor,
                        )
                    }
                    if (!serverCommand.isNullOrBlank()) {
                        Text(
                            text = serverCommand,
                            style = typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = colors.onSurfaceVariant,
                        )
                    }
                    if (progress != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${progress.title}${progress.message?.let { " · $it" }.orEmpty()}",
                                style = typography.labelSmall,
                                color = colors.primary,
                            )
                            val pct = progress.percentage
                            if (pct != null && pct in 0..100) {
                                LinearProgressIndicator(
                                    progress = { pct / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape),
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape),
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = CardShape,
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    val isActive = status is LspStatus.Running || status == LspStatus.Starting
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { dismissWithAnimation(onRestart) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (isActive) Icons.Outlined.Refresh else Icons.Outlined.PlayArrow,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (isActive) "Restart server" else "Start server",
                            style = typography.bodyLarge,
                            color = colors.onSurface,
                        )
                    }
                    if (isActive) {
                        HorizontalDivider(
                            color = colors.outlineVariant.copy(alpha = 0.28f),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { dismissWithAnimation(onStop) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Stop,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Stop server",
                                style = typography.bodyLarge,
                                color = colors.error,
                            )
                        }
                    }
                }
            }
        }
    }
}
