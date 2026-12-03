package com.klyx.ui.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun SettingsPage(
    title: String,
    description: String,
    groups: List<SettingGroup>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item("heading") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (groups.isEmpty()) item("empty") {
            Text(
                "No matching settings.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        groups.forEachIndexed { index, group ->
            item("group:$index:${group.title}") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = group.title,
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        group.entries.forEachIndexed { i, entry ->
                            key(entry.title, i) {
                                val top = if (i == 0) 16.dp else 4.dp
                                val bottom = if (i == group.entries.lastIndex) 16.dp else 4.dp
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(
                                        topStart = top,
                                        topEnd = top,
                                        bottomStart = bottom,
                                        bottomEnd = bottom
                                    ),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    entry.content()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
