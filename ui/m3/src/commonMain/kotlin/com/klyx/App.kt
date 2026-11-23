package com.klyx

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
@Suppress("UNUSED_PARAMETER")
fun App(
    onExit: () -> Unit = {},
    enableOnboarding: Boolean = false,
    storageAccessGranted: Boolean = true,
    onRequestStorageAccess: (() -> Unit)? = null,
) {
    MaterialTheme {
        Surface {
            Text("Klyx")
        }
    }
}
