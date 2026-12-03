package com.klyx

import androidx.compose.runtime.Composable

@Composable
internal fun MainActivity.RenderApp() {
    App(
        onExit = ::finish,
        enableOnboarding = true,
        storageAccessGranted = storagePermissionGranted,
        onRequestStorageAccess = ::requestStoragePermission,
    )
}
