package com.klyx.ui.workspace.tab

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class EditorTab<T : Any>(
    val id: T,
    val title: String,
    val isDirty: Boolean = false,
    val isPinned: Boolean = false,
    val description: String? = null,
    val isPreview: Boolean = false
)

@Immutable
data class EditorTabColors(
    val container: Color,
    val activeContainer: Color,
    val inactiveContainer: Color,
    val hoveredContainer: Color,
    val activeContent: Color,
    val inactiveContent: Color,
    val indicator: Color,
    val divider: Color
)

object EditorTabDefaults {

    val Height = 36.dp
    val MaxWidth = 200.dp

    @Composable
    fun colors(
        container: Color = MaterialTheme.colorScheme.surfaceContainerLow,
        activeContainer: Color = MaterialTheme.colorScheme.surface,
        inactiveContainer: Color = Color.Transparent,
        hoveredContainer: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
        activeContent: Color = MaterialTheme.colorScheme.onSurface,
        inactiveContent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
        indicator: Color = MaterialTheme.colorScheme.primary,
        divider: Color = MaterialTheme.colorScheme.outlineVariant
    ) = EditorTabColors(
        container = container,
        activeContainer = activeContainer,
        inactiveContainer = inactiveContainer,
        hoveredContainer = hoveredContainer,
        activeContent = activeContent,
        inactiveContent = inactiveContent,
        indicator = indicator,
        divider = divider
    )
}

@Composable
fun <T : Any> EditorTabBar(
    tabs: List<EditorTab<T>>,
    activeTabId: T?,
    onTabClick: (EditorTab<T>) -> Unit,
    onTabClose: (EditorTab<T>) -> Unit,
    modifier: Modifier = Modifier,
    onTabDoubleClick: (EditorTab<T>) -> Unit = {},
    key: (EditorTab<T>) -> String = { it.id.toString() },
    colors: EditorTabColors = EditorTabDefaults.colors(),
    state: LazyListState = rememberLazyListState(),
    leadingIcon: @Composable (EditorTab<T>) -> Unit = {},
    trailingContent: @Composable RowScope.() -> Unit = {},
    contextMenu: @Composable (
        tab: EditorTab<T>,
        expanded: Boolean,
        onDismissRequest: () -> Unit
    ) -> Unit = { _, _, _ -> }
) {
    val orderedTabs = remember(tabs) {
        val [pinned, unpinned] = tabs.partition { it.isPinned }
        pinned + unpinned
    }

    LaunchedEffect(activeTabId, orderedTabs.map { it.id }) {
        val index = orderedTabs.indexOfFirst { it.id == activeTabId }

        if (index >= 0) {
            val visible = state.layoutInfo.visibleItemsInfo
                .any {
                    it.index == index &&
                            it.offset >= state.layoutInfo.viewportStartOffset &&
                            it.offset + it.size <= state.layoutInfo.viewportEndOffset
                }

            if (!visible) {
                state.animateScrollToItem(index)
            }
        }
    }

    Column(modifier.background(colors.container)) {
        Row(
            modifier = Modifier.height(EditorTabDefaults.Height),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                state = state,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(
                    items = orderedTabs,
                    key = key
                ) { tab ->
                    EditorTabItem(
                        tab = tab,
                        selected = tab.id == activeTabId,
                        colors = colors,
                        onClick = { onTabClick(tab) },
                        onDoubleClick = { onTabDoubleClick(tab) },
                        onClose = { onTabClose(tab) },
                        leadingIcon = { leadingIcon(tab) },
                        contextMenu = { expanded, dismiss ->
                            contextMenu(tab, expanded, dismiss)
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }

            trailingContent()
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.divider)
        )
    }
}

@Composable
private fun <T : Any> EditorTabItem(
    tab: EditorTab<T>,
    selected: Boolean,
    colors: EditorTabColors,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable () -> Unit,
    contextMenu: @Composable (
        expanded: Boolean,
        onDismissRequest: () -> Unit
    ) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    val hovered by interactionSource.collectIsHoveredAsState()

    var menuExpanded by remember { mutableStateOf(false) }

    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.activeContainer
            hovered -> colors.hoveredContainer
            else -> colors.inactiveContainer
        },
        animationSpec = tween(120)
    )

    val contentColor by animateColorAsState(
        targetValue = if (selected || hovered) {
            colors.activeContent
        } else {
            colors.inactiveContent
        },
        animationSpec = tween(120)
    )

    val indicatorAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(150)
    )

    Box(modifier) {
        Box(
            modifier = Modifier
                .height(EditorTabDefaults.Height)
                .widthIn(max = EditorTabDefaults.MaxWidth)
                .width(IntrinsicSize.Max)
                .background(background)
                .hoverable(interactionSource)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                    onDoubleClick = if (tab.isPreview) {
                        { onClick(); onDoubleClick() }
                    } else null,
                    onLongClick = { menuExpanded = true }
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides contentColor
                ) {
                    leadingIcon()
                }

                Text(
                    text = tab.title,
                    color = contentColor,
                    fontSize = 12.sp,
                    fontStyle = if (tab.isPreview) FontStyle.Italic else FontStyle.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (tab.isPinned) {
                    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                        if (tab.isDirty) {
                            Box(Modifier.size(7.dp).background(contentColor, CircleShape))
                        } else {
                            Icon(Icons.Default.PushPin, "Pinned tab", tint = contentColor,
                                modifier = Modifier.size(12.dp))
                        }
                    }
                } else {
                    TabCloseButton(
                        dirty = tab.isDirty,
                        visible = selected || hovered || tab.isDirty,
                        contentColor = contentColor,
                        onClick = onClose
                    )
                }
            }

            // Active tab indicator
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        colors.indicator.copy(alpha = indicatorAlpha)
                    )
            )

            // Vertical separator
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(colors.divider)
            )
        }

        contextMenu(
            menuExpanded,
            { menuExpanded = false }
        )
    }
}

@Composable
private fun TabCloseButton(
    dirty: Boolean,
    visible: Boolean,
    contentColor: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    val background by animateColorAsState(
        if (hovered) {
            contentColor.copy(alpha = 0.12f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(100)
    )

    Box(
        modifier = Modifier
            .size(20.dp)
            .background(
                color = background,
                shape = RoundedCornerShape(4.dp)
            )
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = "Close tab",
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = when {
                dirty && !hovered -> CloseButtonState.Dirty
                visible || hovered -> CloseButtonState.Close
                else -> CloseButtonState.Hidden
            },
            transitionSpec = {
                fadeIn(tween(100)) togetherWith fadeOut(tween(100))
            }
        ) { state ->
            when (state) {
                CloseButtonState.Dirty -> {
                    Box(
                        Modifier
                            .size(7.dp)
                            .background(contentColor, CircleShape)
                    )
                }

                CloseButtonState.Close -> {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close tab",
                        tint = contentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }

                CloseButtonState.Hidden -> {
                    Spacer(Modifier.size(14.dp))
                }
            }
        }
    }
}

private enum class CloseButtonState {
    Dirty,
    Close,
    Hidden
}
