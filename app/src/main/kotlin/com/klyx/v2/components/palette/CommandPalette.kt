package com.klyx.v2.components.palette

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.klyx.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandPalette(
    visible: Boolean,
    commands: List<PaletteItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    files: List<PaletteItem> = emptyList(),
    symbols: List<PaletteItem> = emptyList(),
    onGoToLine: (Int) -> Unit = {},
    onSearchText: (String) -> Unit = {},
) {
    if (!visible) return

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
    )
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val dismissWithAnimation: (() -> Unit) -> Unit = { afterDismiss ->
        if (sheetState.targetValue != SheetValue.Hidden) {
            focusManager.clearFocus()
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
    val focusRequester = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val query = rememberTextFieldState(
        initialText = ">",
        initialSelection = TextRange(1),
    )

    val parsed = remember {
        derivedStateOf { PaletteMode.fromQuery(query.text.toString()) }
    }
    val [mode, cleanQuery] = parsed.value

    val results = remember(commands, files, symbols, onGoToLine, onSearchText) {
        derivedStateOf {
            val [currentMode, currentQuery] = parsed.value
            when (currentMode) {
                PaletteMode.Commands -> filterPaletteItems(currentQuery, commands)
                PaletteMode.Files -> {
                    val pool = files.ifEmpty { commands }
                    filterPaletteItems(currentQuery, pool)
                }

                PaletteMode.Symbols -> filterPaletteItems(currentQuery, symbols)
                PaletteMode.Line -> {
                    val line = currentQuery.toIntOrNull()
                    if (line != null && line > 0) {
                        listOf(
                            PaletteItem(
                                id = "line.$line",
                                title = "Go to line $line",
                                category = "Navigation",
                                icon = Icons.Outlined.FormatListNumbered,
                                onSelect = { onGoToLine(line) },
                            )
                        )
                    } else {
                        emptyList()
                    }
                }

                PaletteMode.Text -> {
                    if (currentQuery.isNotBlank()) {
                        listOf(
                            PaletteItem(
                                id = "text.search",
                                title = "Search \"$currentQuery\" in project",
                                category = "Text Search",
                                icon = Icons.Outlined.Search,
                                onSelect = { onSearchText(currentQuery) },
                            )
                        )
                    } else {
                        emptyList()
                    }
                }
            }
        }
    }

    val grouped = remember(results) {
        derivedStateOf { results.value.groupBy { it.category } }
    }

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
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(min = 260.dp, max = 560.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.titleMedium,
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
                shape = RoundedCornerShape(50),
                color = colors.surfaceContainerLowest,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        if (query.text.isEmpty()) {
                            Text(
                                text = mode.placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurfaceVariant,
                            )
                        }

                        BasicTextField(
                            state = query,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = colors.onSurface,
                            ),
                            cursorBrush = SolidColor(colors.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            onKeyboardAction = {
                                results.value.firstOrNull()?.let { first ->
                                    dismissWithAnimation(first.onSelect)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }

                    if (query.text.isNotEmpty()) {
                        IconButton(
                            onClick = { query.clearText() },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PaletteMode.entries.forEach { targetMode ->
                    val selected = mode == targetMode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            query.setTextAndPlaceCursorAtEnd(targetMode.prefix + cleanQuery)
                            focusRequester.requestFocus()
                        },
                        label = {
                            Text(
                                text = if (targetMode.prefix.isEmpty()) {
                                    targetMode.label
                                } else {
                                    "${targetMode.prefix} ${targetMode.label}"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                ),
                            )
                        },
                        shape = RoundedCornerShape(50),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = colors.outlineVariant.copy(alpha = 0.5f),
                        ),
                    )
                }
            }

            val groupedItems = grouped.value
            if (groupedItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No matching ${mode.label.lowercase()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            } else {
                val shortcutTextStyle = remember(typography) {
                    typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                }
                val titleTextStyle = remember(typography) {
                    typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                }
                val subtitleTextStyle = typography.labelSmall
                val dividerColor = colors.outlineVariant.copy(alpha = 0.35f)
                val sectionEntries = remember(groupedItems) { groupedItems.entries.toList() }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    sectionEntries.forEachIndexed { sectionIndex, entry ->
                        val category = entry.key
                        val categoryItems = entry.value

                        item(
                            key = "header_${mode.name}_$category",
                            contentType = "header",
                        ) {
                            Text(
                                text = category,
                                style = typography.labelMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    start = 4.dp,
                                    end = 4.dp,
                                    top = if (sectionIndex == 0) 0.dp else 16.dp,
                                    bottom = 8.dp,
                                ),
                            )
                        }

                        itemsIndexed(
                            items = categoryItems,
                            key = { _, item -> "row_${mode.name}_${category}_${item.id}" },
                            contentType = { _, _ -> "row" },
                        ) { index, item ->
                            val isFirst = index == 0
                            val isLast = index == categoryItems.lastIndex
                            val rowShape = when {
                                isFirst && isLast -> SingleCardShape
                                isFirst -> TopCardShape
                                isLast -> BottomCardShape
                                else -> RectangleShape
                            }

                            CommandPaletteRow(
                                item = item,
                                shape = rowShape,
                                showDivider = !isLast,
                                colors = colors,
                                dividerColor = dividerColor,
                                titleStyle = titleTextStyle,
                                subtitleStyle = subtitleTextStyle,
                                shortcutStyle = shortcutTextStyle,
                                onClick = {
                                    dismissWithAnimation(item.onSelect)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private val SingleCardShape = RoundedCornerShape(18.dp)
private val TopCardShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
private val BottomCardShape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
private val IconBadgeShape = RoundedCornerShape(10.dp)
private val ShortcutBadgeShape = RoundedCornerShape(6.dp)

@Composable
private fun CommandPaletteRow(
    item: PaletteItem,
    shape: Shape,
    showDivider: Boolean,
    colors: ColorScheme,
    dividerColor: Color,
    titleStyle: TextStyle,
    subtitleStyle: TextStyle,
    shortcutStyle: TextStyle,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainer)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .background(colors.surfaceContainerHighest, IconBadgeShape),
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = titleStyle,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.subtitle.isNullOrBlank()) {
                    Text(
                        text = item.subtitle,
                        style = subtitleStyle,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val shortcut = item.shortcut
            if (!shortcut.isNullOrBlank()) {
                Spacer(Modifier.width(12.dp))

                Text(
                    text = shortcut,
                    style = shortcutStyle,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier
                        .background(colors.surfaceContainerHighest, ShortcutBadgeShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(
                color = dividerColor,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
