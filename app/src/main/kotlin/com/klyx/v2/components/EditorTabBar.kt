package com.klyx.v2.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.klyx.v2.workspace.EditorTab

private val TabPillShape = RoundedCornerShape(12.dp)

private const val ActiveBorderColorAlpha = 0.28f
private const val InactiveBorderColorAlpha = 0.35f

@Composable
fun EditorTabBar(
    tabs: List<EditorTab>,
    activeTabId: String?,
    canSave: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onSave: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return

    val listState = rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val activeTitleStyle = remember(typography) {
        typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    }
    val inactiveTitleStyle = remember(typography) {
        typography.labelLarge.copy(fontWeight = FontWeight.Normal)
    }

    LaunchedEffect(activeTabId, tabs.size) {
        val index = tabs.indexOfFirst { it.id == activeTabId }
        if (index >= 0) {
            listState.animateScrollToItem(index)
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 6.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(
                items = tabs,
                key = { it.id },
                contentType = { "tab" },
            ) { tab ->
                val isActive = tab.id == activeTabId
                EditorTabPill(
                    tab = tab,
                    isActive = isActive,
                    colors = colors,
                    titleStyle = if (isActive) activeTitleStyle else inactiveTitleStyle,
                    onClick = { onSelectTab(tab.id) },
                    onClose = { onCloseTab(tab.id) },
                )
            }
        }

        Row(
            modifier = Modifier.padding(end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = TabPillShape,
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = InactiveBorderColorAlpha)),
                modifier = Modifier.height(34.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 32.dp, height = 34.dp)
                            .clickable(enabled = canUndo, onClick = onUndo),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = "Undo",
                            tint = if (canUndo) {
                                colors.onSurface
                            } else {
                                colors.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(17.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(18.dp)
                            .background(colors.outlineVariant.copy(alpha = 0.35f)),
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 32.dp, height = 34.dp)
                            .clickable(enabled = canRedo, onClick = onRedo),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Redo,
                            contentDescription = "Redo",
                            tint = if (canRedo) {
                                colors.onSurface
                            } else {
                                colors.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = canSave,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                Surface(
                    onClick = onSave,
                    shape = TabPillShape,
                    color = colors.primaryContainer.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = ActiveBorderColorAlpha)),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Save,
                            contentDescription = "Save file",
                            tint = colors.primary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }

            Surface(
                onClick = onNewTab,
                shape = TabPillShape,
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = InactiveBorderColorAlpha)),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "New scratch file",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))
}

@Composable
private fun EditorTabPill(
    tab: EditorTab,
    isActive: Boolean,
    colors: ColorScheme,
    titleStyle: TextStyle,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isActive) colors.secondaryContainer else colors.surfaceContainer,
        label = "tabContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) colors.onSecondaryContainer else colors.onSurfaceVariant,
        label = "tabContentColor",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) {
            colors.primary.copy(alpha = ActiveBorderColorAlpha)
        } else {
            colors.outlineVariant.copy(alpha = InactiveBorderColorAlpha)
        },
        label = "tabBorderColor",
    )

    Surface(
        onClick = onClick,
        shape = TabPillShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.height(34.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = if (isActive) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.size(15.dp),
            )

            Spacer(Modifier.width(6.dp))

            Text(
                text = tab.title,
                style = if (tab.isPreview) {
                    titleStyle.copy(fontStyle = FontStyle.Italic)
                } else {
                    titleStyle
                },
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 156.dp),
            )

            if (tab.isDirty) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isActive) colors.primary else colors.onSurfaceVariant),
                )
            }

            Spacer(Modifier.width(4.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close ${tab.title}",
                    tint = contentColor.copy(alpha = if (isActive) 0.9f else 0.65f),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
