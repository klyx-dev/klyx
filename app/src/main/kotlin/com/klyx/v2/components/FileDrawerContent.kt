package com.klyx.v2.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.klyx.core.io.FileRef
import com.klyx.core.io.name
import com.klyx.core.io.path
import com.klyx.ui.workspace.filetree.FileTree
import com.klyx.ui.workspace.filetree.FileTreeState
import com.klyx.ui.workspace.treeSource
import com.klyx.v2.icons.FolderOpen

private val DrawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
private val ActionPillShape = RoundedCornerShape(50)

@Composable
fun FileDrawerContent(
    projectRoot: FileRef?,
    onOpenFile: (FileRef) -> Unit,
    onOpenFolderPicker: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenProjectPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val scope = rememberCoroutineScope()
    val scrollStates = rememberSaveableStateHolder()
    val treeStates = remember { mutableStateMapOf<String, FileTreeState>() }

    val activeTreeState = projectRoot?.let { root ->
        treeStates.getOrPut(root.path) {
            FileTreeState(
                source = treeSource(root),
                scope = scope,
                showRoot = false,
            )
        }
    }

    ModalDrawerSheet(
        modifier = modifier
            .width(304.dp)
            .fillMaxHeight()
            .imePadding(),
        drawerContainerColor = colors.surfaceContainerLow,
        drawerShape = DrawerShape,
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        onClick = if (projectRoot == null) onOpenFolderPicker else onOpenProjectPicker,
                    )
                    .padding(start = 18.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = projectRoot?.name?.ifBlank { "Project" } ?: "Klyx",
                        style = typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Switch project",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Spacer(Modifier.height(2.dp))

                Text(
                    text = projectRoot?.displayPath() ?: "Tap to choose a project folder",
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (activeTreeState != null) {
                val canCreate = activeTreeState.canCreate()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Files",
                        style = typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )

                    Surface(
                        shape = ActionPillShape,
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                        ) {
                            if (canCreate) {
                                DrawerToolbarIcon(
                                    icon = Icons.AutoMirrored.Outlined.NoteAdd,
                                    contentDescription = "New file in root",
                                    onClick = { activeTreeState.requestNewFile(activeTreeState.root) },
                                )
                                DrawerToolbarIcon(
                                    icon = Icons.Outlined.CreateNewFolder,
                                    contentDescription = "New folder in root",
                                    onClick = { activeTreeState.requestNewFolder(activeTreeState.root) },
                                )
                                ToolbarDivider()
                            }
                            DrawerToolbarIcon(
                                icon = Icons.Outlined.UnfoldLess,
                                contentDescription = "Collapse all",
                                onClick = activeTreeState::collapseAll,
                            )
                            DrawerToolbarIcon(
                                icon = Icons.Outlined.Refresh,
                                contentDescription = "Refresh",
                                onClick = activeTreeState::refreshAll,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.32f))

            if (projectRoot == null || activeTreeState == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "No folder open",
                        style = typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "Choose a project folder to browse its files here.",
                        style = typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )

                    Spacer(Modifier.height(20.dp))

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            DrawerActionRow(
                                icon = FolderOpen,
                                title = "Open Folder",
                                subtitle = "Browse a directory",
                                onClick = onOpenFolderPicker,
                            )
                            HorizontalDivider(
                                color = colors.outlineVariant.copy(alpha = 0.35f),
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                            DrawerActionRow(
                                icon = Icons.Outlined.Description,
                                title = "Open File",
                                subtitle = "Pick a single file",
                                onClick = onOpenFilePicker,
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 6.dp),
                ) {
                    scrollStates.SaveableStateProvider(projectRoot.path) {
                        FileTree(
                            state = activeTreeState,
                            onFileClick = { entry -> onOpenFile(entry.file) },
                            rowHeight = 32.dp,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerToolbarIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(30.dp)
            .clip(ActionPillShape)
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .height(14.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    )
}

@Composable
private fun DrawerActionRow(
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
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .background(colors.surfaceContainerHighest, RoundedCornerShape(10.dp)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(17.dp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Text(
                text = subtitle,
                style = typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp),
        )
    }
}
