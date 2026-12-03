package com.klyx.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember

class Navigator(val backStack: MutableList<Screen>) {

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    fun navigate(screen: Screen) {
        backStack.add(screen)
    }
}

@Composable
fun rememberNavigator(initialScreen: Screen = Workspaces): Navigator {
    val backStack = remember(initialScreen) { mutableStateListOf(initialScreen) }
    return remember(backStack) { Navigator(backStack) }
}

val LocalNavigator = compositionLocalOf<Navigator> { error("No navigator provided") }

@Composable
fun ProvideNavigator(content: @Composable () -> Unit) {
    val navigator = rememberNavigator()
    CompositionLocalProvider(
        LocalNavigator provides navigator,
        content = content
    )
}
