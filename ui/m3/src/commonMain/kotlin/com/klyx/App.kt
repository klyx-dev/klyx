package com.klyx

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.dokar.sonner.ToastSwipeDirections
import com.dokar.sonner.Toaster
import com.dokar.sonner.ToasterState
import com.klyx.ui.navigation.LocalNavigator
import com.klyx.ui.navigation.ProvideNavigator
import com.klyx.ui.navigation.Workspaces
import com.klyx.ui.theme.AppTheme
import com.klyx.ui.workspace.WorkspaceScreen
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.seconds

@Composable
fun App() {
    AppTheme {
        ProvideNavigator {
            val navigator = LocalNavigator.current
            val toaster = koinInject<ToasterState>()

            LaunchedEffect(Unit) {
                delay(3.seconds)
                toaster.show("Welcome to the app!")
            }

            Box(modifier = Modifier.fillMaxSize()) {
                NavDisplay(
                    modifier = Modifier.fillMaxSize(),
                    backStack = navigator.backStack,
                    onBack = { navigator.back() },
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                        rememberToasterNavEntryDecorator(toaster)
                    ),
                    entryProvider = entryProvider {
                        entry<Workspaces> {
                            WorkspaceScreen()
                        }
                    }
                )

                Toaster(
                    state = toaster,
                    richColors = true,
                    swipeDirections = ToastSwipeDirections.Horizontal + ToastSwipeDirections.Down,
                    darkTheme = isSystemInDarkTheme()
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
