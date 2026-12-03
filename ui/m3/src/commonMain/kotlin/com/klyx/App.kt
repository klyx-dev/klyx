package com.klyx

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.dokar.sonner.ToastSwipeDirections
import com.dokar.sonner.Toaster
import com.dokar.sonner.ToasterState
import com.klyx.runtime.settings.SettingsStore
import com.klyx.runtime.settings.ThemeMode
import com.klyx.ui.navigation.LocalNavigator
import com.klyx.ui.navigation.ProvideNavigator
import com.klyx.ui.navigation.Settings
import com.klyx.ui.navigation.WorkspaceSceneStrategy
import com.klyx.ui.navigation.Workspaces
import com.klyx.ui.settings.SettingsScreen
import com.klyx.ui.theme.AppTheme
import com.klyx.ui.workspace.WorkspaceScreen
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.seconds

@Composable
fun App() {
    val settingsStore = koinInject<SettingsStore>()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
    }

    AppTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
        ProvideNavigator {
            val navigator = LocalNavigator.current
            val toaster = koinInject<ToasterState>()

            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                NavDisplay(
                    modifier = Modifier.fillMaxSize(),
                    backStack = navigator.backStack,
                    onBack = navigator::back,
                    sceneStrategies = listOf(WorkspaceSceneStrategy),
                    transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                    popTransitionSpec = { EnterTransition.None togetherWith fadeOut(tween(220)) },
                    predictivePopTransitionSpec = { EnterTransition.None togetherWith fadeOut(tween(220)) },
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                        rememberToasterNavEntryDecorator(toaster)
                    ),
                    entryProvider = entryProvider {
                        entry<Workspaces> {
                            WorkspaceScreen()
                        }

                        entry<Settings> {
                            SettingsScreen(onBack = navigator::back)
                        }
                    }
                )

                Toaster(
                    state = toaster,
                    richColors = true,
                    swipeDirections = ToastSwipeDirections.Horizontal + ToastSwipeDirections.Down,
                    darkTheme = darkTheme
                )
            }
        }
    }
}

val LocalToaster = staticCompositionLocalOf<ToasterState> {
    error("No ToasterState provided")
}

@Composable
private fun <T : Any> rememberToasterNavEntryDecorator(toaster: ToasterState): NavEntryDecorator<T> {
    return remember(toaster) {
        NavEntryDecorator {
            CompositionLocalProvider(LocalToaster provides toaster) {
                it.Content()
            }
        }
    }
}
