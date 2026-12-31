package com.klyx.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.lumkit.sweeteditor.SweetEditorController

@Composable
internal fun EditorField(
    placeholder: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    autoFocus: Boolean = true,
    numeric: Boolean = false,
    error: Boolean = false,
    onEnter: (Boolean) -> Unit,
) {
    val focus = remember { FocusRequester() }

    LaunchedEffect(autoFocus) {
        if (autoFocus) focus.requestFocus()
    }

    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(20.dp)) } },
        textStyle = MaterialTheme.typography.bodyMedium,
        singleLine = true,
        isError = error,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onEnter(false) }),
        modifier = modifier
            .focusRequester(focus)
            .onPreviewKeyEvent {
                if (it.key != Key.Enter && it.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                if (it.type == KeyEventType.KeyDown) onEnter(it.isShiftPressed)
                true
            },
    )
}

@Composable
private fun CommandDialog(
    title: String,
    onDismiss: () -> Unit,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        EditorPopupSurface(
            modifier = Modifier
                .padding(12.dp)
                .widthIn(max = if (compact) 380.dp else 560.dp)
                .fillMaxWidth()
                .onPreviewKeyEvent {
                    if (it.key != Key.Escape) return@onPreviewKeyEvent false
                    if (it.type == KeyEventType.KeyDown) onDismiss()
                    true
                }
        ) {
            Column(modifier = Modifier.padding(bottom = 12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                content()
            }
        }
    }
}

@Composable
internal fun CommandPalette(
    commands: List<WorkspaceShortcut>,
    bindings: Map<String, String>,
    onSelect: (WorkspaceShortcut) -> Unit,
    onDismiss: () -> Unit,
) {
    CommandDialog(title = "Command palette", onDismiss = onDismiss) {
        CommandList(commands, bindings, onSelect)
    }
}

@Composable
internal fun CommandList(
    commands: List<WorkspaceShortcut>,
    bindings: Map<String, String>,
    onSelect: (WorkspaceShortcut) -> Unit,
) {
    val list = rememberLazyListState()
    var query by remember { mutableStateOf("") }
    val matches = commands.filter { it.title.contains(query.trim(), ignoreCase = true) }
    var index by remember(query, matches) { mutableIntStateOf(0) }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(index, query) {
        if (matches.isEmpty()) return@LaunchedEffect
        val layout = list.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
        if (item == null || item.offset < 0 || item.offset + item.size > layout.viewportEndOffset) {
            list.scrollToItem(index)
        }
    }

    EditorField(
        placeholder = "Search commands",
        value = query,
        onChange = { query = it },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .onPreviewKeyEvent {
                val step = when (it.key) {
                    Key.DirectionDown -> 1
                    Key.DirectionUp -> -1
                    else -> return@onPreviewKeyEvent false
                }
                if (matches.isNotEmpty() && it.type == KeyEventType.KeyDown) index = (index + step).mod(matches.size)
                true
            },
        icon = Icons.Outlined.Search,
    ) {
        matches.getOrNull(index)?.let(onSelect)
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyColumn(
        modifier = Modifier
            .heightIn(max = 336.dp)
            .fillMaxWidth(),
        state = list,
        contentPadding = PaddingValues(horizontal = 8.dp)
    ) {
        if (matches.isEmpty()) item {
            Text("No matching commands", Modifier.padding(16.dp), color = colors.onSurfaceVariant)
        }

        itemsIndexed(matches, key = { _, command -> command.name }) { position, command ->
            val active = position == index
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(EditorPopupDefaults.Shape)
                    .background(if (active) colors.secondaryContainer else Color.Transparent)
                    .semantics { selected = active }
                    .clickable { onSelect(command) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = command.icon(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (active) colors.primary else colors.onSurfaceVariant
                )

                Text(
                    text = command.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (active) colors.onSecondaryContainer else colors.onSurface,
                )

                command.menuLabel(bindings)?.let {
                    Text(
                        text = it,
                        modifier = Modifier
                            .background(colors.surface, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun WorkspaceShortcut.icon(): ImageVector = when (this) {
    WorkspaceShortcut.PreviewWebsite -> Icons.Outlined.PlayArrow
    WorkspaceShortcut.OpenFile -> Icons.Outlined.Description
    WorkspaceShortcut.OpenProject -> Icons.Outlined.FolderOpen
    WorkspaceShortcut.Settings -> Icons.Outlined.Settings
    WorkspaceShortcut.Next -> Icons.AutoMirrored.Outlined.ArrowForward
    WorkspaceShortcut.Previous -> Icons.AutoMirrored.Outlined.ArrowBack
    WorkspaceShortcut.TogglePin -> Icons.Outlined.PushPin
    WorkspaceShortcut.CloseTab -> Icons.Outlined.Close
    WorkspaceShortcut.ToggleWrap -> Icons.AutoMirrored.Outlined.WrapText
    WorkspaceShortcut.Find -> Icons.Outlined.Search
    WorkspaceShortcut.Replace -> Icons.Outlined.FindReplace
    WorkspaceShortcut.GoToLine -> Icons.Outlined.Tag
    WorkspaceShortcut.MoveUp, WorkspaceShortcut.InsertAbove -> Icons.Outlined.ArrowUpward
    WorkspaceShortcut.MoveDown, WorkspaceShortcut.InsertBelow -> Icons.Outlined.ArrowDownward
    WorkspaceShortcut.CopyUp, WorkspaceShortcut.CopyDown -> Icons.Outlined.ContentCopy
    WorkspaceShortcut.DeleteLine -> Icons.Outlined.DeleteOutline
    WorkspaceShortcut.FoldAll -> Icons.Outlined.UnfoldLess
    WorkspaceShortcut.UnfoldAll -> Icons.Outlined.UnfoldMore
    WorkspaceShortcut.Save, WorkspaceShortcut.SaveAll -> Icons.Outlined.Save
    WorkspaceShortcut.Format -> Icons.AutoMirrored.Outlined.FormatAlignLeft
    WorkspaceShortcut.ShowDocumentation -> Icons.AutoMirrored.Outlined.MenuBook
    WorkspaceShortcut.RestartServer -> Icons.Outlined.Refresh
    WorkspaceShortcut.Palette -> Icons.Outlined.Terminal
}

@Composable
internal fun GoToLineDialog(editor: SweetEditorController, onDismiss: () -> Unit) {
    var input by remember { mutableStateOf("") }
    val count = editor.getTotalLineCount()
    val line = input.trim().toIntOrNull()?.takeIf { it in 1..count }
    val invalid = input.isNotBlank() && line == null

    fun go() {
        if (line == null) return
        editor.gotoPosition(line - 1, 0)
        onDismiss()
    }

    CommandDialog(title = "Go to line", onDismiss = onDismiss, compact = true) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EditorField(
                placeholder = "Line number",
                value = input,
                onChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Outlined.Tag,
                numeric = true,
                error = invalid,
                onEnter = { go() }
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (invalid) "Enter a number from 1 to $count" else "Lines 1–$count",
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                    color = if (invalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Button(onClick = ::go, enabled = line != null) {
                    Text("Go")
                }
            }
        }
    }
}
