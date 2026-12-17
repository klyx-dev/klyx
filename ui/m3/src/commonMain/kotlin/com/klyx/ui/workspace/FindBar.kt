package com.klyx.ui.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import io.github.lumkit.sweeteditor.EditorSearchOptions
import io.github.lumkit.sweeteditor.EditorSearchStatus
import io.github.lumkit.sweeteditor.SweetEditorController
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun FindBar(
    editor: SweetEditorController,
    replace: Boolean,
    readOnly: Boolean,
    onDismiss: () -> Unit,
) {
    var expanded by remember(replace, readOnly) { mutableStateOf(replace && !readOnly) }
    var query by remember(editor) { mutableStateOf(editor.getSelectedText().takeUnless { '\n' in it }.orEmpty()) }
    var replacement by remember { mutableStateOf("") }
    var options by remember { mutableStateOf(EditorSearchOptions()) }
    var state by remember(editor) { mutableStateOf(editor.getSearchState()) }

    fun refresh() {
        state = editor.getSearchState()
    }

    fun navigate(previous: Boolean) {
        if (previous) editor.findPreviousSearchMatch() else editor.findNextSearchMatch()
        refresh()
    }

    DisposableEffect(editor) {
        val unsubscribe = editor.onTextChanged { refresh() }
        onDispose {
            unsubscribe()
            editor.clearSearch()
        }
    }

    LaunchedEffect(editor, query, options) {
        if (query.isEmpty()) editor.clearSearch() else editor.search(query, options)
        refresh()
    }

    LaunchedEffect(editor, state?.status) {
        while (state?.status == EditorSearchStatus.SEARCHING) {
            delay(50.milliseconds)
            refresh()
        }

        if (state?.status == EditorSearchStatus.STALE && query.isNotEmpty()) {
            editor.search(query, options)
            refresh()
        }
    }

    val result = state?.takeIf { it.pattern == query && it.options == options }
    val ready = result?.status == EditorSearchStatus.READY
    val hasMatches = ready && result.matchCount > 0
    val canReplace = hasMatches && result.hasCurrentMatch
    val error = result?.errorMessage.orEmpty().takeIf { query.isNotEmpty() }.orEmpty()

    val status = when {
        query.isEmpty() || error.isNotEmpty() -> ""
        !ready -> "Searching…"
        !hasMatches -> "No matches"
        canReplace -> "${result.currentIndex + 1} of ${result.matchCount}"
        else -> "${result.matchCount} matches"
    }

    fun replaceCurrent() {
        if (!canReplace || readOnly) return
        editor.replaceCurrentSearchMatch(replacement)
        refresh()
    }

    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier.onPreviewKeyEvent {
                if (it.key != Key.Escape) return@onPreviewKeyEvent false
                if (it.type == KeyEventType.KeyDown) onDismiss()
                true
            }
        ) {
            val wide = maxWidth >= 720.dp

            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!readOnly) {
                        IconButton(onClick = { expanded = !expanded }) {
                            if (expanded) {
                                Icon(Icons.Outlined.ExpandLess, contentDescription = "Hide replacement")
                            } else {
                                Icon(Icons.Outlined.ChevronRight, contentDescription = "Show replacement")
                            }
                        }
                    }

                    EditorField(
                        placeholder = "Find",
                        value = query,
                        onChange = { query = it },
                        modifier = Modifier.weight(1f),
                        icon = if (wide) Icons.Outlined.Search else null,
                        error = error.isNotEmpty(),
                        onEnter = { if (hasMatches) navigate(it) },
                    )

                    if (wide) {
                        SearchOptions(
                            options = options,
                            status = status,
                            onChange = { options = it }
                        )
                    }

                    IconButton(onClick = { navigate(true) }, enabled = hasMatches) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = "Previous match",
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(onClick = { navigate(false) }, enabled = hasMatches) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowDownward,
                            contentDescription = "Next match",
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close search",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (!wide) {
                    SearchOptions(
                        options = options,
                        status = status,
                        modifier = Modifier.fillMaxWidth(),
                        onChange = { options = it }
                    )
                }

                if (error.isNotEmpty()) {
                    Text(
                        text = error,
                        modifier = Modifier.padding(8.dp),
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (expanded) {
                    Row(
                        modifier = Modifier.padding(start = if (wide) 48.dp else 0.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        EditorField(
                            placeholder = "Replace with",
                            value = replacement,
                            onChange = { replacement = it },
                            modifier = Modifier.weight(1f),
                            autoFocus = false,
                            onEnter = { replaceCurrent() },
                        )

                        if (this@BoxWithConstraints.maxWidth >= 460.dp) {
                            FilledTonalButton(onClick = ::replaceCurrent, enabled = canReplace) { Text("Replace") }
                        } else {
                            IconButton(onClick = ::replaceCurrent, enabled = canReplace) {
                                Icon(Icons.Outlined.FindReplace, "Replace current match")
                            }
                        }

                        TextButton(
                            enabled = hasMatches,
                            onClick = {
                                editor.replaceAllSearchMatches(replacement)
                                refresh()
                            }
                        ) {
                            Text("Replace all")
                        }
                    }
                }
            }
        }
    }

    HorizontalDivider()
}

@Composable
private fun SearchOptions(
    options: EditorSearchOptions,
    status: String,
    modifier: Modifier = Modifier,
    onChange: (EditorSearchOptions) -> Unit,
) {
    Row(
        modifier = modifier.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilterChip(
            selected = options.caseSensitive,
            onClick = { onChange(options.copy(caseSensitive = !options.caseSensitive)) },
            label = { Text("Case") }
        )

        FilterChip(
            selected = options.wholeWord,
            onClick = { onChange(options.copy(wholeWord = !options.wholeWord)) },
            label = { Text("Word") }
        )

        FilterChip(
            selected = options.useRegex,
            onClick = { onChange(options.copy(useRegex = !options.useRegex)) },
            label = { Text("Regex") }
        )

        Text(
            text = status,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
