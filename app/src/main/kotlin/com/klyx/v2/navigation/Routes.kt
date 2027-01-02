package com.klyx.v2.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Editor : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object SettingsAppearance : Route

    @Serializable
    data object SettingsFont : Route

    @Serializable
    data object SettingsDisplay : Route

    @Serializable
    data object SettingsCursor : Route

    @Serializable
    data object SettingsMinimap : Route

    @Serializable
    data object SettingsInlineDiagnostics : Route

    @Serializable
    data object SettingsIndentation : Route

    @Serializable
    data object SettingsBehavior : Route

    @Serializable
    data object SettingsLsp : Route

    @Serializable
    data object SettingsLicenses : Route

    @Serializable
    data object SettingsLogs : Route

    @Serializable
    data object SettingsCrashes : Route
}
