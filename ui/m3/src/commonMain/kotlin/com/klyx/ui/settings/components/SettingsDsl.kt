package com.klyx.ui.settings.components

import androidx.compose.runtime.Composable

@DslMarker
annotation class SettingsDsl

internal class SettingEntry(
    val title: String,
    val description: String,
    val content: @Composable () -> Unit,
)

internal class SettingGroup(val title: String, val entries: List<SettingEntry>)

@SettingsDsl
class SettingsPageScope internal constructor() {

    internal val groups = mutableListOf<SettingGroup>()

    fun group(title: String, content: SettingsGroupScope.() -> Unit) {
        val scope = SettingsGroupScope().apply(content)
        if (scope.entries.isNotEmpty()) groups += SettingGroup(title, scope.entries.toList())
    }
}

@SettingsDsl
class SettingsGroupScope internal constructor() {
    internal val entries = mutableListOf<SettingEntry>()

    fun custom(title: String, description: String = "", content: @Composable () -> Unit) {
        entries += SettingEntry(title, description, content)
    }

    fun toggle(
        title: String,
        description: String = "",
        checked: Boolean,
        enabled: Boolean = true,
        onCheckedChange: (Boolean) -> Unit
    ) {
        custom(title, description) { SettingsToggle(title, description, checked, enabled, onCheckedChange) }
    }

    fun <T> dropdown(
        title: String,
        value: T,
        options: List<T>,
        description: String = "",
        label: (T) -> String = { it.toString() },
        onValueChange: (T) -> Unit
    ) {
        custom(title, description) { SettingsDropdown(title, description, value, options, label, onValueChange) }
    }

    fun slider(
        title: String,
        value: Float,
        range: ClosedFloatingPointRange<Float>,
        description: String = "",
        suffix: String = "",
        steps: Int = 0,
        onValueChange: (Float) -> Unit
    ) {
        custom(title, description) { SettingsSlider(title, description, value, range, suffix, steps, onValueChange) }
    }

    fun info(title: String, description: String = "", value: String = "") {
        custom(title, description) { SettingsInfo(title, description, value) }
    }
}

internal fun SettingEntry.matches(query: String): Boolean =
    query.isBlank() || title.contains(query, ignoreCase = true) || description.contains(query, ignoreCase = true)
