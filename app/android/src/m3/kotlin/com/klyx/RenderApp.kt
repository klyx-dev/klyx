package com.klyx

import androidx.compose.runtime.Composable
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

@Suppress("UnusedReceiverParameter")
@Composable
internal fun MainActivity.RenderApp() {
    App()
}

suspend fun test() {
    runCatching {
        delay(2.seconds)
    }

    try {
        delay(2.seconds)
    } catch (e: Throwable) {
        //
    }
}
