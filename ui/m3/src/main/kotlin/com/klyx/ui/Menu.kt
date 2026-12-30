package com.klyx.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CheckableDropdownMenuItem
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import kotlin.time.Duration.Companion.milliseconds

@DslMarker
annotation class MenuDsl

internal typealias MenuItemContent = @Composable (MenuItemContext) -> Unit

internal class MenuItemContext(
    val index: Int,
    val count: Int,
    val interactionSource: MutableInteractionSource,
    val onDismissRequest: () -> Unit,
    val levelState: MenuLevelState
) {
    fun click(dismiss: Boolean, action: () -> Unit) {
        if (dismiss) onDismissRequest()
        action()
    }
}

@MenuDsl
class MenuScope internal constructor() {
    internal val groups = mutableListOf<MenuGroupScope>()

    fun group(
        label: String? = null,
        content: MenuGroupScope.() -> Unit
    ) {
        val group = MenuGroupScope(label).apply(content)

        if (group.items.isNotEmpty()) {
            groups += group
        }
    }
}

@MenuDsl
class MenuGroupScope internal constructor(
    internal val label: String?
) {
    internal val items = mutableListOf<MenuItemContent>()

    fun item(
        text: @Composable () -> Unit,
        leadingIcon: (@Composable () -> Unit)? = null,
        trailingContent: (@Composable () -> Unit)? = null,
        supportingText: (@Composable () -> Unit)? = null,
        enabled: Boolean = true,
        dismissOnClick: Boolean = true,
        onClick: () -> Unit
    ) {
        items += { ctx ->
            DropdownMenuItem(
                text = text,
                leadingIcon = leadingIcon,
                trailingContent = trailingContent,
                supportingText = supportingText,
                enabled = enabled,
                interactionSource = ctx.interactionSource,
                shape = menuItemShape(ctx.index, ctx.count),
                onClick = {
                    ctx.click(dismissOnClick, onClick)
                }
            )
        }
    }

    fun item(
        text: String,
        icon: ImageVector? = null,
        enabled: Boolean = true,
        dismissOnClick: Boolean = true,
        onClick: () -> Unit
    ) = item(
        text = { Text(text) },
        leadingIcon = menuIcon(icon),
        enabled = enabled,
        dismissOnClick = dismissOnClick,
        onClick = onClick
    )

    fun item(
        @StringRes text: Int,
        icon: ImageVector? = null,
        enabled: Boolean = true,
        dismissOnClick: Boolean = true,
        onClick: () -> Unit
    ) = item(
        text = { Text(stringResource(text)) },
        leadingIcon = menuIcon(icon),
        enabled = enabled,
        dismissOnClick = dismissOnClick,
        onClick = onClick
    )

    fun item(
        text: String,
        icon: ImageVector? = null,
        shortcut: String? = null,
        enabled: Boolean = true,
        dismissOnClick: Boolean = true,
        onClick: () -> Unit
    ) = item(
        text = { Text(text) },
        leadingIcon = menuIcon(icon),
        trailingContent = menuShortcut(shortcut),
        enabled = enabled,
        dismissOnClick = dismissOnClick,
        onClick = onClick
    )

    fun item(
        @StringRes text: Int,
        icon: ImageVector? = null,
        shortcut: String? = null,
        enabled: Boolean = true,
        dismissOnClick: Boolean = true,
        onClick: () -> Unit
    ) = item(
        text = { Text(stringResource(text)) },
        leadingIcon = menuIcon(icon),
        trailingContent = menuShortcut(shortcut),
        enabled = enabled,
        dismissOnClick = dismissOnClick,
        onClick = onClick
    )

    fun checkable(
        text: String,
        checked: Boolean,
        icon: ImageVector? = null,
        checkedIcon: ImageVector = Icons.Default.Check,
        enabled: Boolean = true,
        dismissOnClick: Boolean = false,
        onCheckedChange: (Boolean) -> Unit
    ) {
        items += { ctx ->
            CheckableDropdownMenuItem(
                text = { Text(text) },
                checked = checked,
                enabled = enabled,
                leadingIcon = menuIcon(icon),
                checkedLeadingIcon = menuIcon(checkedIcon),
                interactionSource = ctx.interactionSource,
                shapes = MenuDefaults.itemShape(
                    ctx.index,
                    ctx.count
                ),
                onCheckedChange = { value ->
                    ctx.click(dismissOnClick) {
                        onCheckedChange(value)
                    }
                }
            )
        }
    }

    fun selectable(
        text: String,
        selected: Boolean,
        icon: ImageVector? = null,
        selectedIcon: ImageVector = Icons.Default.Check,
        enabled: Boolean = true,
        dismissOnClick: Boolean = true,
        onClick: () -> Unit
    ) {
        items += { ctx ->
            SelectableDropdownMenuItem(
                text = { Text(text) },
                selected = selected,
                enabled = enabled,
                leadingIcon = menuIcon(icon),
                selectedLeadingIcon = menuIcon(selectedIcon),
                interactionSource = ctx.interactionSource,
                shapes = MenuDefaults.itemShape(
                    ctx.index,
                    ctx.count
                ),
                onClick = {
                    ctx.click(dismissOnClick, onClick)
                }
            )
        }
    }

    fun submenu(
        text: String,
        icon: ImageVector? = null,
        enabled: Boolean = true,
        openOnHover: Boolean = true,
        content: MenuScope.() -> Unit
    ) {
        items += { ctx ->
            SubmenuItem(
                text = text,
                icon = icon,
                enabled = enabled,
                openOnHover = openOnHover,
                context = ctx,
                content = content
            )
        }
    }

    fun custom(
        content: @Composable () -> Unit
    ) {
        items += { content() }
    }
}

@Composable
fun MenuShortcut(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun menuShortcut(shortcut: String?): (@Composable () -> Unit)? {
    if (shortcut == null) return null
    return { MenuShortcut(shortcut) }
}

@Composable
private fun menuItemShape(index: Int, count: Int): Shape =
    when {
        count == 1 -> MenuDefaults.itemShape(0, 1).selectedShape
        index == 0 -> MenuDefaults.leadingItemShape
        index == count - 1 -> MenuDefaults.trailingItemShape
        else -> MenuDefaults.middleItemShape
    }

private fun menuIcon(icon: ImageVector?): (@Composable () -> Unit)? {
    if (icon == null) return null

    return {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(MenuDefaults.LeadingIconSize)
        )
    }
}

@Composable
fun Menu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: MenuScope.() -> Unit
) {
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest
    ) {
        MenuContent(
            interactionSource = interactionSource,
            onDismissRequest = onDismissRequest,
            content = content
        )
    }
}

@Composable
private fun MenuContent(
    interactionSource: MutableInteractionSource,
    onDismissRequest: () -> Unit,
    content: MenuScope.() -> Unit
) {
    val levelState = remember { MenuLevelState() }
    val groups = MenuScope().apply(content).groups

    val scale by animateFloatAsState(
        targetValue = if (levelState.hasExpandedSubmenu) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "MenuScale"
    )

    Column(
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    ) {
        groups.forEachIndexed { groupIndex, group ->
            DropdownMenuGroup(
                shapes = MenuDefaults.groupShape(
                    index = groupIndex,
                    count = groups.size
                ),
                interactionSource = interactionSource
            ) {
                group.items.forEachIndexed { index, item ->
                    val itemInteractionSource = remember { MutableInteractionSource() }

                    item(
                        MenuItemContext(
                            index = index,
                            count = group.items.size,
                            interactionSource = itemInteractionSource,
                            onDismissRequest = onDismissRequest,
                            levelState = levelState
                        )
                    )
                }
            }

            if (groupIndex != groups.lastIndex) {
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            }
        }
    }
}

@Composable
private fun SubmenuItem(
    text: String,
    icon: ImageVector?,
    enabled: Boolean,
    openOnHover: Boolean,
    context: MenuItemContext,
    content: MenuScope.() -> Unit
) {
    val interactionSource = context.interactionSource
    val popupInteractionSource = remember { MutableInteractionSource() }

    val itemHovered by interactionSource.collectIsHoveredAsState()
    val popupHovered by popupInteractionSource.collectIsHoveredAsState()

    val key = remember { Any() }
    val levelState = context.levelState

    val hovered = itemHovered || popupHovered

    LaunchedEffect(hovered, enabled, openOnHover) {
        if (!enabled) {
            levelState.close(key)
            return@LaunchedEffect
        }

        if (!openOnHover) return@LaunchedEffect

        if (hovered) {
            delay(100.milliseconds)
            levelState.open(key)
        } else {
            delay(200.milliseconds)
            levelState.close(key)
        }
    }

    val expanded = enabled && levelState.isExpanded(key)

    Box {
        var side by remember { mutableStateOf(SubmenuSide.Right) }

        val positionProvider = rememberSubmenuPositionProvider(
            overlap = 15.dp,
            margin = 4.dp,
            onSideChanged = { side = it }
        )

        DropdownMenuItem(
            text = { Text(text) },
            enabled = enabled,
            leadingIcon = menuIcon(icon),
            interactionSource = interactionSource,
            shape = menuItemShape(
                index = context.index,
                count = context.count
            ),
            trailingContent = {
                Icon(
                    imageVector = when (side) {
                        SubmenuSide.Left -> Icons.AutoMirrored.Filled.KeyboardArrowLeft
                        SubmenuSide.Right -> Icons.AutoMirrored.Filled.KeyboardArrowRight
                    },
                    contentDescription = null,
                    modifier = Modifier.size(MenuDefaults.TrailingIconSize)
                )
            },
            onClick = {
                if (expanded) {
                    levelState.close(key)
                } else {
                    levelState.open(key)
                }
            }
        )

        DropdownMenuPopup(
            expanded = expanded,
            popupPositionProvider = positionProvider,
            properties = PopupProperties(focusable = false),
            onDismissRequest = { levelState.close(key) }
        ) {
            Column(modifier = Modifier.hoverable(popupInteractionSource)) {
                MenuContent(
                    interactionSource = interactionSource,
                    onDismissRequest = {
                        levelState.close(key)
                        context.onDismissRequest()
                    },
                    content = content
                )
            }
        }
    }
}

enum class SubmenuSide {
    Left,
    Right
}

class SubmenuPositionProvider(
    private val overlap: Int = 0,
    private val margin: Int = 0,
    private val onSideChanged: (SubmenuSide) -> Unit = {}
) : DropdownMenuPopupPositionProvider {

    override var transformOrigin by mutableStateOf(TransformOrigin.Center)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val width = popupContentSize.width
        val height = popupContentSize.height

        val right = anchorBounds.right - overlap
        val left = anchorBounds.left - width + overlap

        val rightSpace = windowSize.width - margin - right
        val leftSpace = anchorBounds.left + overlap - margin

        val preferRight = layoutDirection == LayoutDirection.Ltr

        val side = when {
            preferRight && rightSpace >= width -> SubmenuSide.Right
            !preferRight && leftSpace >= width -> SubmenuSide.Left

            rightSpace >= width -> SubmenuSide.Right
            leftSpace >= width -> SubmenuSide.Left

            rightSpace >= leftSpace -> SubmenuSide.Right
            else -> SubmenuSide.Left
        }

        val x = when (side) {
            SubmenuSide.Right -> right
            SubmenuSide.Left -> left
        }.coerceIn(
            minimumValue = margin,
            maximumValue = (windowSize.width - width - margin).coerceAtLeast(margin)
        )

        val y = anchorBounds.top.coerceIn(
            minimumValue = margin,
            maximumValue = (windowSize.height - height - margin).coerceAtLeast(margin)
        )

        transformOrigin = TransformOrigin(
            pivotFractionX = when (side) {
                SubmenuSide.Right -> 0f
                SubmenuSide.Left -> 1f
            },
            pivotFractionY = 0f
        )

        onSideChanged(side)
        return IntOffset(x, y)
    }
}

@Composable
fun rememberSubmenuPositionProvider(
    overlap: Dp = 8.dp,
    margin: Dp = 4.dp,
    onSideChanged: (SubmenuSide) -> Unit = {}
): SubmenuPositionProvider {
    val density = LocalDensity.current
    val callback by rememberUpdatedState(onSideChanged)

    return remember(density, overlap, margin) {
        SubmenuPositionProvider(
            overlap = with(density) { overlap.roundToPx() },
            margin = with(density) { margin.roundToPx() },
            onSideChanged = { callback(it) }
        )
    }
}

@Stable
internal class MenuLevelState {
    var activeSubmenu by mutableStateOf<Any?>(null)
        private set

    val hasExpandedSubmenu: Boolean
        get() = activeSubmenu != null

    fun open(key: Any) {
        activeSubmenu = key
    }

    fun close(key: Any) {
        if (activeSubmenu == key) {
            activeSubmenu = null
        }
    }

    fun isExpanded(key: Any): Boolean {
        return activeSubmenu == key
    }

    fun dismiss() {
        activeSubmenu = null
    }
}

fun <T> MenuGroupScope.selectableGroup(
    options: Iterable<T>,
    selected: T,
    label: (T) -> String = { it.toString() },
    dismissOnClick: Boolean = true,
    onSelectedChange: (T) -> Unit
) {
    options.forEach { option ->
        selectable(
            text = label(option),
            selected = option == selected,
            dismissOnClick = dismissOnClick
        ) {
            onSelectedChange(option)
        }
    }
}
