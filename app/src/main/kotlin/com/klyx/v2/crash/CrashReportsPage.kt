package com.klyx.v2.crash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.klyx.v2.settings.SettingsCard
import com.klyx.v2.settings.SettingsDivider
import com.klyx.v2.settings.SettingsNavRow
import com.klyx.v2.settings.SettingsScaffold
import com.klyx.v2.settings.SettingsSectionLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CrashReportsSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    var reports by remember { mutableStateOf<List<CrashReport>>(emptyList()) }
    var selectedReport by remember { mutableStateOf<CrashReport?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshTick) {
        reports = withContext(Dispatchers.IO) {
            CrashReporter.listHistory(context)
        }
    }

    SettingsScaffold(
        title = "Crash reports",
        onBack = onBack,
        modifier = modifier,
    ) {
        if (reports.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "No crash reports",
                        style = typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "If Klyx crashes or exits unexpectedly, reports will appear here so you can inspect or share them.",
                        style = typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            item(key = "history_label", contentType = "label") {
                SettingsSectionLabel("Saved reports (${reports.size})")
            }

            item(key = "history_card", contentType = "card") {
                SettingsCard {
                    reports.forEachIndexed { index, report ->
                        CrashReportRow(
                            report = report,
                            onClick = { selectedReport = report },
                        )
                        if (index < reports.lastIndex) {
                            SettingsDivider()
                        }
                    }
                }
            }

            item(key = "clear_card", contentType = "card") {
                SettingsCard {
                    SettingsNavRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Clear all crash reports",
                        iconTint = colors.error,
                        titleColor = colors.error,
                        showChevron = false,
                        onClick = {
                            CrashReporter.clearHistory(context)
                            refreshTick++
                        },
                    )
                }
            }
        }
    }

    CrashReportSheet(
        report = selectedReport,
        title = "Crash report",
        onDismiss = { selectedReport = null },
        onCopy = { selectedReport?.let { CrashReporter.copyReport(context, it) } },
        onShare = { selectedReport?.let { CrashReporter.shareReport(context, it) } },
        onOpenIssue = { selectedReport?.let { CrashReporter.openGitHubIssue(context, it) } },
        onDelete = {
            selectedReport?.let { report ->
                CrashReporter.deleteReport(context, report.id)
                refreshTick++
            }
        },
    )
}

@Composable
private fun CrashReportRow(
    report: CrashReport,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .background(colors.errorContainer.copy(alpha = 0.7f), CircleShape),
        ) {
            Icon(
                imageVector = Icons.Outlined.BugReport,
                contentDescription = null,
                tint = colors.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = report.exceptionClass.substringAfterLast('.').ifBlank { report.kindLabel() },
                    style = typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.Monospace,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = colors.surfaceContainerHighest,
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = report.kindLabel(),
                        style = typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            Text(
                text = "${report.timestamp} · ${report.message.ifBlank { "(no message)" }}",
                style = typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
        )
    }
}
