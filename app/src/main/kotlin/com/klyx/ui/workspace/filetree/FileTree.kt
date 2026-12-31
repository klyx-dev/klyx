package com.klyx.ui.workspace.filetree

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropSourceModifierNode
import androidx.compose.ui.draganddrop.DragAndDropStartTransferScope
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.io.files.Path
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FileTree(
    state: FileTreeState,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    rowHeight: Dp = 28.dp,
    indent: Dp = 14.dp,
    onFileClick: (FileTreeEntry) -> Unit = {},
    menuItems: (FileTreeRow?) -> List<FileTreeMenuItem> = { state.defaultMenu(it) },
    icon: @Composable (FileTreeRow) -> Unit = { DefaultFileTreeIcon(it) }
) {
    val rows by state.rows.collectAsState()
    val rowsRef = rememberUpdatedState(rows)
    val onFileClickRef = rememberUpdatedState(onFileClick)
    val menuItemsRef = rememberUpdatedState(menuItems)

    val rowHeightPx = with(LocalDensity.current) { rowHeight.roundToPx().toFloat() }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val focused = remember { mutableStateOf(false) }
    var viewportHeight by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf<MenuRequest?>(null) }
    val drag = remember(state, listState, rowHeightPx) {
        DragState(state, listState, rowsRef, rowHeightPx)
    }

    val scheme = MaterialTheme.colorScheme
    val colors = TreeColors(
        text = scheme.onSurface,
        chevron = scheme.onSurfaceVariant,
        error = scheme.error,
        selectedFocused = scheme.secondaryContainer,
        selectedUnfocused = scheme.surfaceVariant.copy(alpha = 0.6f),
        dropTint = scheme.primary.copy(alpha = 0.15f),
        dropBorder = scheme.primary,
        dragSource = scheme.onSurface.copy(alpha = 0.08f),
    )
    val textStyle = MaterialTheme.typography.bodyMedium

    val openMenu = remember(state) {
        { row: FileTreeRow?, at: Offset ->
            row?.let { state.select(it.path) }
            menu = MenuRequest(at, menuItemsRef.value(row))
        }
    }
    val activate = remember(state) {
        { row: FileTreeRow? ->
            focusRequester.requestFocus()
            state.select(row?.path)
            if (row != null) {
                if (row.isDirectory) state.toggle(row) else onFileClickRef.value(row.entry)
            }
        }
    }

    // scroll newly created / renamed / moved entries into view once their row exists
    val revealPath = state.revealPath
    LaunchedEffect(rows, revealPath) {
        if (revealPath != null) {
            val i = rows.indexOfFirst { it.path == revealPath }
            if (i >= 0) {
                listState.ensureVisible(i, rowHeightPx)
                state.consumeReveal(revealPath)
            }
        }
    }

    // auto-scroll while dragging near the edges.
    val dragging = drag.source != null && drag.pointer.isSpecified
    LaunchedEffect(dragging) {
        if (!dragging) return@LaunchedEffect

        while (isActive && drag.pointer.isSpecified) {
            val y = drag.pointer.y
            val h = viewportHeight.toFloat()
            val edge = rowHeightPx * 1.5f
            val dy = when {
                y < edge -> -((edge - y) / edge).coerceIn(0f, 1f) * 28f
                y > h - edge -> ((y - (h - edge)) / edge).coerceIn(0f, 1f) * 28f
                else -> 0f
            }
            if (dy != 0f) {
                listState.scrollBy(dy)
                drag.refreshTarget()
            }
            withFrameNanos {}
        }
    }

    // hovering a collapsed folder while dragging expands it after a short delay.
    LaunchedEffect(drag.target) {
        val path = drag.target ?: return@LaunchedEffect
        delay(700.milliseconds)
        val r = rowsRef.value.firstOrNull { it.path == path }
        if (r != null && r.isDirectory && !r.expanded) state.expand(r)
    }

    val ptrState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = state::refreshAll,
        state = ptrState,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                modifier = Modifier.align(Alignment.TopCenter),
                state = ptrState,
                isRefreshing = state.refreshing,
            )
        },
        modifier = modifier
            .onSizeChanged { viewportHeight = it.height }
            .drawBehind {
                if (!state.showRoot && drag.target == state.root) {
                    drawRoundRect(
                        color = colors.dropBorder,
                        topLeft = Offset(1f, 1f),
                        size = Size(size.width - 2f, size.height - 2f),
                        style = Stroke(2.dp.toPx()),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                }
            }
    ) {
        val density = LocalDensity.current
        val measurer = rememberTextMeasurer()
        val shadowColor = scheme.secondaryContainer
        val shadowText = textStyle.copy(color = scheme.onSecondaryContainer)

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val viewportWidth = maxWidth
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focused.value = it.hasFocus }
                    .onKeyEvent { event ->
                        state.handleKeyEvent(
                            event = event,
                            rows = rowsRef.value,
                            listState = listState,
                            rowHeightPx = rowHeightPx,
                            scope = scope,
                            onFileClick = onFileClickRef.value,
                            openMenu = openMenu
                        )
                    }
                    .focusable()
                    .pointerInput(drag) { contextClickGestures(drag, rowsRef, openMenu) }
                    .then(
                        TreePressInput(
                            onTap = { at -> activate(rowsRef.value.getOrNull(drag.hitIndex(at.y))) },
                            onHold = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onMenu = { at -> openMenu(rowsRef.value.getOrNull(drag.hitIndex(at.y)), at) },
                            onTransfer = transfer@{ at ->
                                val row = rowsRef.value.getOrNull(drag.hitIndex(at.y)) ?: return@transfer
                                if (!state.canDrag(row)) return@transfer

                                val width = with(density) { 160.dp.toPx() }
                                val inset = with(density) { 8.dp.toPx() }

                                val label = measurer.measure(
                                    text = row.label,
                                    style = shadowText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    constraints = Constraints(maxWidth = (width - 2 * inset).toInt()),
                                )
                                drag.start(row)
                                state.select(row.path)

                                if (
                                    !startDragAndDropTransfer(treeTransferData(), Size(width, rowHeightPx)) {
                                        drawRoundRect(shadowColor, cornerRadius = CornerRadius(4.dp.toPx()))
                                        drawText(label, topLeft = Offset(inset, (size.height - label.size.height) / 2))
                                    }
                                ) {
                                    drag.cancel()
                                }
                            },
                        )
                    )
                    .horizontalScroll(rememberScrollState())
                    .widthIn(min = viewportWidth),
            ) {
                items(
                    items = rows,
                    key = { it.path.toString() },
                    contentType = { if (it.isDirectory) 0 else 1 },
                ) { row ->
                    FileTreeRowItem(
                        viewportWidth = viewportWidth,
                        row = row,
                        state = state,
                        drag = drag,
                        focused = focused,
                        rowHeight = rowHeight,
                        indent = indent,
                        colors = colors,
                        textStyle = textStyle,
                        icon = icon,
                        onActivate = activate,
                    )
                }
            }
        }

        TreeDropTargets(drag, listState, rowHeight, viewportHeight, rowHeightPx)

        menu?.let { m ->
            Box(
                modifier = Modifier.offset {
                    IntOffset(m.at.x.roundToInt(), m.at.y.roundToInt())
                }
            ) {
                DropdownMenuPopup(
                    expanded = true,
                    onDismissRequest = {
                        menu = null
                        focusRequester.requestFocus()
                    }
                ) {
                    val groups = remember(m) {
                        val groups = mutableListOf<MutableList<FileTreeMenuItem>>()
                        for (item in m.items) {
                            if (groups.isEmpty() || item.separatorBefore) groups.add(mutableListOf())
                            groups.last().add(item)
                        }
                        groups
                    }
                    groups.forEachIndexed { groupIndex, group ->
                        if (groupIndex > 0) Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                        DropdownMenuGroup(
                            shapes = MenuDefaults.groupShape(groupIndex, groups.size),
                            interactionSource = remember { MutableInteractionSource() },
                        ) {
                            group.forEachIndexed { index, item ->
                                DropdownMenuItem(
                                    shape = MenuDefaults.itemShape(index, group.size).shape,
                                    text = {
                                        Text(
                                            item.label,
                                            color = if (item.destructive) scheme.error else Color.Unspecified,
                                        )
                                    },
                                    enabled = item.enabled,
                                    onClick = {
                                        menu = null
                                        item.onClick()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    FileTreeDialogs(state = state)
}

private fun FileTreeState.handleKeyEvent(
    event: KeyEvent,
    rows: List<FileTreeRow>,
    listState: LazyListState,
    rowHeightPx: Float,
    scope: CoroutineScope,
    onFileClick: (FileTreeEntry) -> Unit,
    openMenu: (FileTreeRow?, Offset) -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyDown || rows.isEmpty()) return false

    val selectedIndex = rows.indexOfFirst { it.path == selected }
    val row = rows.getOrNull(selectedIndex)
    val pageSize = (listState.layoutInfo.visibleItemsInfo.size - 1).coerceAtLeast(1)

    fun selectIndex(index: Int) {
        val target = index.coerceIn(rows.indices)
        select(rows[target].path)
        scope.launch { listState.ensureVisible(target, rowHeightPx) }
    }

    when (event.key) {
        Key.DirectionDown -> selectIndex(selectedIndex + 1)
        Key.DirectionUp -> selectIndex(selectedIndex - 1)
        Key.PageDown -> selectIndex(selectedIndex + pageSize)
        Key.PageUp -> selectIndex(selectedIndex - pageSize)
        Key.MoveHome -> selectIndex(0)
        Key.MoveEnd -> selectIndex(rows.lastIndex)

        Key.DirectionRight -> when {
            row == null -> selectIndex(0)
            row.isDirectory && !row.expanded -> expand(row)
            row.isDirectory && selectedIndex < rows.lastIndex && rows[selectedIndex + 1].depth > row.depth ->
                selectIndex(selectedIndex + 1)
            else -> return false
        }

        Key.DirectionLeft -> {
            if (row == null) return false
            if (row.isDirectory && row.expanded) {
                collapse(row)
            } else {
                val parent = row.visualParent ?: return false
                val parentIndex = rows.indexOfFirst { it.path == parent }
                if (parentIndex < 0) return false
                selectIndex(parentIndex)
            }
        }

        Key.Enter, Key.NumPadEnter -> {
            if (row == null) return false
            if (row.isDirectory) toggle(row) else onFileClick(row.entry)
        }

        Key.F2 -> {
            if (row == null || !canRename(row)) return false
            requestRename(row)
        }

        Key.Delete, Key.Backspace -> {
            if (event.key == Key.Backspace && !event.isMetaPressed) return false
            if (row == null || !canDelete(row)) return false
            requestDelete(row)
        }

        Key.Menu, Key.F10 -> {
            if (event.key == Key.F10 && !event.isShiftPressed) return false
            val rowOffset = selectedIndex.coerceAtLeast(0) - listState.firstVisibleItemIndex
            val y = rowOffset * rowHeightPx - listState.firstVisibleItemScrollOffset + rowHeightPx
            openMenu(row, Offset(rowHeightPx * 2f, y))
        }

        else -> return false
    }
    return true
}

@Immutable
private data class TreeColors(
    val text: Color,
    val chevron: Color,
    val error: Color,
    val selectedFocused: Color,
    val selectedUnfocused: Color,
    val dropTint: Color,
    val dropBorder: Color,
    val dragSource: Color,
)

private class MenuRequest(val at: Offset, val items: List<FileTreeMenuItem>)

@Composable
private fun FileTreeRowItem(
    viewportWidth: Dp,
    row: FileTreeRow,
    state: FileTreeState,
    drag: DragState,
    focused: State<Boolean>,
    rowHeight: Dp,
    indent: Dp,
    colors: TreeColors,
    textStyle: TextStyle,
    icon: @Composable (FileTreeRow) -> Unit,
    onActivate: (FileTreeRow?) -> Unit,
) {
    Row(
        modifier = Modifier
            .widthIn(min = viewportWidth)
            .height(rowHeight)
            .padding(horizontal = 2.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .drawBehind {
                if (drag.source?.path == row.path) drawRect(colors.dragSource)
                if (state.selected == row.path) {
                    drawRect(if (focused.value) colors.selectedFocused else colors.selectedUnfocused)
                }
                if (drag.target == row.path) {
                    drawRect(colors.dropTint)
                    drawRoundRect(
                        colors.dropBorder,
                        cornerRadius = CornerRadius(4.dp.toPx()),
                        style = Stroke(1.dp.toPx())
                    )
                }
            }
            .semantics(mergeDescendants = true) {
                onClick {
                    onActivate(row)
                    true
                }
            }
            .padding(start = 8.dp + indent * row.depth, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.isDirectory) {
            Chevron(row.expanded, row.loading, colors.chevron)
        } else {
            Spacer(Modifier.width(16.dp))
        }

        Spacer(Modifier.width(2.dp))
        icon(row)
        Spacer(Modifier.width(4.dp))

        Text(
            text = row.label,
            style = textStyle,
            color = if (row.failed) colors.error else colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Chevron(expanded: Boolean, loading: Boolean, color: Color) {
    val targetAngle = if (expanded) 90f else 0f
    val rotation by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = tween(durationMillis = 150),
        label = "Folder chevron rotation"
    )

    if (loading && rotation == targetAngle) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp).padding(1.dp),
            strokeWidth = 1.5.dp,
            color = color
        )
        Spacer(modifier = Modifier.width(2.dp))
    } else {
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = rotation },
            tint = color
        )
    }
}

@Composable
fun DefaultFileTreeIcon(row: FileTreeRow, modifier: Modifier = Modifier) {
    val image = when {
        !row.isDirectory -> remember(row.entry.name) { fileIcon(row.entry.name) }
        row.expanded -> Icons.Outlined.FolderOpen
        else -> Icons.Outlined.Folder
    }
    Icon(
        imageVector = image,
        contentDescription = null,
        modifier = modifier.size(18.dp),
        tint = if (row.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun fileIcon(name: String): ImageVector = when (name.substringAfterLast('.', "").lowercase()) {
    "kt", "kts", "java", "js", "jsx", "ts", "tsx", "py", "rs", "go", "c", "cpp", "h",
    "html", "css", "xml" -> Icons.Outlined.Code

    "json", "toml", "yaml", "yml", "properties", "ini", "conf" -> Icons.Outlined.Settings
    "sh", "bash", "zsh", "bat", "ps1" -> Icons.Outlined.Terminal
    "md", "txt", "pdf", "rst" -> Icons.Outlined.Description
    "png", "jpg", "jpeg", "gif", "svg", "webp", "ico" -> Icons.Outlined.Image
    "wav", "mp3", "ogg", "flac" -> Icons.Outlined.AudioFile
    "mp4", "mov", "webm", "mkv" -> Icons.Outlined.VideoFile
    "zip", "tar", "gz", "jar", "aar", "7z" -> Icons.Outlined.FolderZip
    else -> Icons.AutoMirrored.Outlined.InsertDriveFile
}

@Stable
private class DragState(
    private val state: FileTreeState,
    private val listState: LazyListState,
    private val rows: State<List<FileTreeRow>>,
    private val rowHeightPx: Float,
) {
    var source: FileTreeRow? by mutableStateOf(null)
        private set
    var pointer: Offset by mutableStateOf(Offset.Zero)
        private set

    //directory that would receive the drop, or null when the drop is invalid
    var target: Path? by mutableStateOf(null)
        private set

    private var sourceIndex = -1

    fun hitIndex(y: Float) =
        listState.firstVisibleItemIndex + floor((y + listState.firstVisibleItemScrollOffset) / rowHeightPx).toInt()

    fun start(row: FileTreeRow) {
        source = row
        sourceIndex = rows.value.indexOfFirst { it.path == row.path }
        pointer = Offset.Unspecified
        target = null
    }

    fun move(at: Offset) {
        pointer = at
        refreshTarget()
    }

    fun refreshTarget() {
        val src = source ?: return
        val list = rows.value
        val hover = hitIndex(pointer.y)
        val hovered = list.getOrNull(hover)
        val targetPath = when {
            hovered == null -> state.root
            hovered.isDirectory -> hovered.path
            else -> hovered.parent
        }

        var s = sourceIndex
        if (list.getOrNull(s)?.path != src.path) s = list.indexOfFirst { it.path == src.path }
        sourceIndex = s

        var valid = targetPath != src.path && targetPath != src.parent
        if (valid && s >= 0 && hovered != null) {
            // rows directly below the source with a greater depth are its descendants.
            var end = s + 1
            while (end < list.size && list[end].depth > src.depth) end++
            if (hover in s until end) valid = false
        }
        target = if (valid) targetPath else null
    }

    fun leave() {
        pointer = Offset.Unspecified
        target = null
    }

    fun drop(): Boolean {
        val s = source
        val t = target
        cancel()
        if (s == null || t == null) return false
        state.move(s, t)
        return true
    }

    fun cancel() {
        source = null
        target = null
        sourceIndex = -1
    }
}

@Composable
private fun TreeDropTargets(
    drag: DragState,
    listState: LazyListState,
    rowHeight: Dp,
    viewportHeight: Int,
    rowHeightPx: Float,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        Column(
            modifier = Modifier
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .offset { IntOffset(0, -listState.firstVisibleItemScrollOffset) }
        ) {
            repeat((viewportHeight / rowHeightPx).toInt() + 2) { slot ->
                val target = remember(drag, slot, rowHeightPx) {
                    object : DragAndDropTarget {
                        fun hover() {
                            val y = (slot + 0.5f) * rowHeightPx - listState.firstVisibleItemScrollOffset
                            drag.move(Offset(0f, y))
                        }

                        override fun onEntered(event: DragAndDropEvent) = hover()
                        override fun onMoved(event: DragAndDropEvent) = hover()
                        override fun onExited(event: DragAndDropEvent) = drag.leave()
                        override fun onEnded(event: DragAndDropEvent) = drag.cancel()
                        override fun onDrop(event: DragAndDropEvent): Boolean {
                            hover()
                            return drag.drop()
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .requiredHeight(rowHeight)
                        .dragAndDropTarget(
                            shouldStartDragAndDrop = { drag.source != null },
                            target = target,
                        )
                )
            }
        }
    }
}

private data class TreePressInput(
    val onTap: (Offset) -> Unit,
    val onHold: () -> Unit,
    val onMenu: (Offset) -> Unit,
    val onTransfer: DragAndDropStartTransferScope.(Offset) -> Unit,
) : ModifierNodeElement<TreePressNode>() {

    override fun create() = TreePressNode(this)

    override fun update(node: TreePressNode) {
        node.input = this
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "treePressInput"
    }
}

private class TreePressNode(var input: TreePressInput) : DelegatingNode() {
    private var origin: Offset? = null
    private var transferred = false

    private val source = delegate(
        DragAndDropSourceModifierNode { offset ->
            val at = origin ?: offset
            if (at.isSpecified) {
                transferred = true
                input.onTransfer(this, at)
            }
        }
    )

    init {
        delegate(SuspendingPointerInputModifierNode {
            awaitEachGesture {
                val down = awaitFirstDown()
                if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                origin = down.position
                transferred = false
                try {
                    val releasedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        val up = waitForUpOrCancellation()
                        if (up != null && !transferred) {
                            up.consume()
                            input.onTap(down.position)
                        }
                        true
                    }
                    if (releasedEarly == true || transferred) return@awaitEachGesture
                    input.onHold()
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed || event.changes.size != 1 || transferred) break
                        change.consume()
                        if (!change.pressed) {
                            input.onMenu(down.position)
                            break
                        }
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                            if (source.isRequestDragAndDropTransferRequired) {
                                source.requestDragAndDropTransfer(down.position)
                            }
                            break
                        }
                    }
                } finally {
                    origin = null
                }
            }
        })
    }
}

private suspend fun PointerInputScope.contextClickGestures(
    drag: DragState,
    rows: State<List<FileTreeRow>>,
    onMenu: (FileTreeRow?, Offset) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.type == PointerType.Mouse && currentEvent.buttons.isSecondaryPressed) {
            down.consume()
            onMenu(rows.value.getOrNull(drag.hitIndex(down.position.y)), down.position)
            waitForUpOrCancellation(PointerEventPass.Initial)
        }
    }
}

private suspend fun LazyListState.ensureVisible(index: Int, itemSizePx: Float) {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null) {
        val above = index < firstVisibleItemIndex
        scrollToItem(index)
        if (!above) {
            // came from above: the item is now at the top, move it to the bottom edge instead
            val viewport = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
            scrollBy(-(viewport - itemSizePx).coerceAtLeast(0f))
        }
        return
    }

    when {
        item.offset < 0 -> scrollBy(item.offset.toFloat())
        item.offset + item.size > info.viewportEndOffset -> {
            scrollBy((item.offset + item.size - info.viewportEndOffset).toFloat())
        }
    }
}
