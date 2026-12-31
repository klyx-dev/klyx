package com.klyx.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface Screen

@Serializable
data object Workspaces : Screen

@Serializable
data object Settings : Screen
