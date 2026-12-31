package com.klyx.ui.settings

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.klyx.runtime.settings.Settings
import com.klyx.ui.settings.components.SettingGroup
import com.klyx.ui.settings.components.SettingsPage
import com.klyx.ui.settings.components.SettingsPageScope
import com.klyx.ui.settings.components.matches
import com.klyx.ui.settings.pages.aboutSettings
import com.klyx.ui.settings.pages.appearanceSettings
import com.klyx.ui.settings.pages.editorSettings
import com.klyx.ui.settings.pages.generalSettings
import com.klyx.ui.settings.pages.keybindingSettings
import com.klyx.ui.settings.pages.languageServerSettings
import com.klyx.ui.settings.pages.workspaceSettings
import org.koin.compose.viewmodel.koinViewModel

private sealed interface SettingsDestination {
    data object Categories : SettingsDestination
    data class Category(val category: SettingsCategory) : SettingsDestination
    data object Search : SettingsDestination
}

private val settingsBackStackSaver = listSaver(
    save = { stack -> stack.filterIsInstance<SettingsDestination.Category>().map { it.category.name } },
    restore = { names ->
        listOf(SettingsDestination.Categories) + names.map {
            SettingsDestination.Category(SettingsCategory.valueOf(it))
        }
    },
)

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
    version: String = ""
) {
    val state by viewModel.settings.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    SettingsContent(state, viewModel::update, onBack, version, modifier)

    error?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            title = { Text("Settings error") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissError) { Text("OK") } }
        )
    }
}

@Composable
fun SettingsContent(
    state: Settings,
    onUpdate: ((Settings) -> Settings) -> Unit,
    onBack: () -> Unit,
    version: String = "",
    modifier: Modifier = Modifier
) {
    var backStack by rememberSaveable(stateSaver = settingsBackStackSaver) {
        mutableStateOf(listOf<SettingsDestination>(SettingsDestination.Categories))
    }
    var query by rememberSaveable { mutableStateOf("") }
    val closeSettings by rememberUpdatedState(onBack)
    val pages by rememberUpdatedState(SettingsCategory.entries.associateWith { category ->
        SettingsPageScope().apply {
            when (category) {
                SettingsCategory.General -> generalSettings(state, onUpdate)
                SettingsCategory.Appearance -> appearanceSettings(state, onUpdate)
                SettingsCategory.Editor -> editorSettings(state, onUpdate)
                SettingsCategory.Workspace -> workspaceSettings(state, onUpdate)
                SettingsCategory.LanguageServers -> languageServerSettings(state, onUpdate)
                SettingsCategory.Keybindings -> keybindingSettings(state, onUpdate)
                SettingsCategory.About -> aboutSettings(version)
            }
        }.groups.toList()
    })

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide by rememberUpdatedState(maxWidth >= 720.dp)

        fun backToCategories() {
            backStack = listOf(SettingsDestination.Categories)
        }

        NavDisplay(
            backStack = if (wide) listOf(SettingsDestination.Categories) else backStack,
            onBack = ::backToCategories,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { settingsEnterTransition() },
            popTransitionSpec = { settingsBackTransition() },
            predictivePopTransitionSpec = { settingsBackTransition() },
            entryProvider = entryProvider {
                entry<SettingsDestination.Categories> {
                    SettingsHome(
                        wide = wide,
                        category = (backStack.last() as? SettingsDestination.Category)?.category
                            ?: SettingsCategory.General,
                        pages = pages,
                        query = query,
                        onQueryChange = { query = it },
                        onSelect = {
                            backStack = listOf(SettingsDestination.Categories, SettingsDestination.Category(it))
                        },
                        onBack = {
                            if (query.isNotEmpty()) query = "" else closeSettings()
                        },
                    )
                }

                entry<SettingsDestination.Category> { (category) ->
                    SettingsScaffold(title = category.title, onBack = ::backToCategories) { contentModifier ->
                        SettingsPage(category.title, category.description, pages.getValue(category), contentModifier)
                    }
                }
            },
        )
    }
}

@Composable
private fun SettingsHome(
    wide: Boolean,
    category: SettingsCategory,
    pages: Map<SettingsCategory, List<SettingGroup>>,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelect: (SettingsCategory) -> Unit,
    onBack: () -> Unit,
) {
    val search = query.trim().replace('_', ' ')
    val searching = search.isNotEmpty()
    val currentPages by rememberUpdatedState(pages)
    val selectCategory by rememberUpdatedState(onSelect)
    val results by rememberUpdatedState(if (searching) searchSettings(pages, search) else null)
    val topDestination = if (wide) SettingsDestination.Category(category) else SettingsDestination.Categories
    val destinations = if (searching) listOf(topDestination, SettingsDestination.Search) else listOf(topDestination)

    SettingsScaffold(title = "Settings", onBack = onBack) { contentModifier ->
        Column(contentModifier) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Outlined.Close, "Clear search")
                        }
                    }
                } else {
                    null
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (wide && !searching) {
                    CategoryList(category, true, onSelect, Modifier.width(230.dp).fillMaxHeight())
                    VerticalDivider()
                }
                NavDisplay(
                    backStack = destinations,
                    onBack = { onQueryChange("") },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    transitionSpec = { settingsEnterTransition() },
                    popTransitionSpec = { settingsBackTransition() },
                    predictivePopTransitionSpec = { settingsBackTransition() },
                    entryProvider = entryProvider {
                        entry<SettingsDestination.Categories> {
                            CategoryList(
                                selected = null,
                                compact = false,
                                onSelect = selectCategory,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background),
                            )
                        }
                        entry<SettingsDestination.Category> { destination ->
                            val selected = destination.category
                            SettingsPage(
                                title = selected.title,
                                description = selected.description,
                                groups = currentPages.getValue(selected),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        entry<SettingsDestination.Search> {
                            var lastResults by remember { mutableStateOf(emptyList<SettingGroup>()) }
                            val matches = results
                            if (matches != null) SideEffect { lastResults = matches }
                            SettingsPage(
                                title = "Search results",
                                description = "Settings matching your search",
                                groups = matches ?: lastResults,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
            },
        )
    }) { padding ->
        content(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
        )
    }
}

private fun AnimatedContentTransitionScope<*>.settingsEnterTransition() =
    fadeIn(tween(220)) togetherWith ExitTransition.KeepUntilTransitionsFinished

private fun settingsBackTransition() =
    EnterTransition.None togetherWith fadeOut(tween(220))

private fun searchSettings(pages: Map<SettingsCategory, List<SettingGroup>>, search: String): List<SettingGroup> =
    pages.flatMap { [category, groups] ->
        val categoryMatches = category.title.contains(search, true) || category.description.contains(search, true)
        groups.mapNotNull { group ->
            val entries = if (categoryMatches || group.title.contains(search, true)) group.entries
            else group.entries.filter { it.matches(search) }
            if (entries.isEmpty()) null else SettingGroup("${category.title} · ${group.title}", entries)
        }
    }

@Composable
private fun CategoryList(
    selected: SettingsCategory?,
    compact: Boolean,
    onSelect: (SettingsCategory) -> Unit,
    modifier: Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(if (compact) 8.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)
    ) {
        items(SettingsCategory.entries, key = { it.name }) { category ->
            val active = category == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) MaterialTheme.colorScheme.secondaryContainer else if (compact) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow)
                    .clickable { onSelect(category) }
                    .padding(horizontal = 12.dp, vertical = if (compact) 12.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(category.title, style = MaterialTheme.typography.bodyMedium)

                    if (!compact) {
                        Text(
                            category.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!compact) Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
