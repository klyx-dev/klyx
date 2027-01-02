package com.klyx.v2.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.klyx.core.io.FileRef
import com.klyx.core.io.name
import com.klyx.core.io.path
import com.klyx.v2.icons.FolderOpen
import kotlinx.coroutines.launch

private val SheetCardShape = RoundedCornerShape(18.dp)
private val SheetIconBadgeShape = RoundedCornerShape(10.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectPickerSheet(
    visible: Boolean,
    projects: List<FileRef>,
    activeProject: FileRef?,
    onDismiss: () -> Unit,
    onOpenFolder: () -> Unit,
    onOpenFile: () -> Unit,
    onNewScratch: () -> Unit,
    onSelectProject: (FileRef) -> Unit,
    onRemoveProject: (FileRef) -> Unit,
    modifier: Modifier = Modifier,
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
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = colors.onSurfaceVariant.copy(alpha = 0.4f),
            )
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Projects",
                    style = typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    modifier = Modifier.align(Alignment.Center),
                )

                Surface(
                    onClick = { dismissWithAnimation {} },
                    shape = CircleShape,
                    color = colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .size(36.dp)
                        .align(Alignment.CenterEnd),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = colors.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Surface(
                shape = SheetCardShape,
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    PickerActionRow(
                        icon = FolderOpen,
                        title = "Open Folder",
                        subtitle = "Choose a project directory",
                        onClick = { dismissWithAnimation(onOpenFolder) },
                    )
                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.35f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    PickerActionRow(
                        icon = Icons.Outlined.Description,
                        title = "Open File",
                        subtitle = "Open a single file from storage",
                        onClick = { dismissWithAnimation(onOpenFile) },
                    )
                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.35f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    PickerActionRow(
                        icon = Icons.AutoMirrored.Outlined.NoteAdd,
                        title = "New Scratch File",
                        subtitle = "Create a temporary tab",
                        onClick = { dismissWithAnimation(onNewScratch) },
                    )
                }
            }

            if (projects.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Open Projects",
                        style = typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )

                    Surface(
                        shape = SheetCardShape,
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            projects.forEachIndexed { index, project ->
                                val isActive = activeProject?.path == project.path
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            dismissWithAnimation { onSelectProject(project) }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(
                                                color = if (isActive) {
                                                    colors.secondaryContainer
                                                } else {
                                                    colors.surfaceContainerHighest
                                                },
                                                shape = SheetIconBadgeShape,
                                            ),
                                    ) {
                                        Icon(
                                            imageVector = FolderOpen,
                                            contentDescription = null,
                                            tint = if (isActive) {
                                                colors.onSecondaryContainer
                                            } else {
                                                colors.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    Spacer(Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = project.name.ifBlank { "Folder" },
                                            style = typography.bodyMedium,
                                            fontWeight = if (isActive) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Medium
                                            },
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = project.displayPath(),
                                            style = typography.labelSmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    if (isActive) {
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Active project",
                                            tint = colors.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    Spacer(Modifier.width(6.dp))

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { onRemoveProject(project) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Remove project",
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }

                                if (index < projects.lastIndex) {
                                    HorizontalDivider(
                                        color = colors.outlineVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .background(colors.surfaceContainerHighest, SheetIconBadgeShape),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun FileRef.displayPath(): String = when (this) {
    is FileRef.Local -> file.path
    is FileRef.Saf -> uri.lastPathSegment
        ?.substringAfter(':', missingDelimiterValue = uri.lastPathSegment.orEmpty())
        ?.ifBlank { uri.toString() }
        ?: uri.toString()
}
