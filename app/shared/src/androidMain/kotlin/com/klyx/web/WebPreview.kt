package com.klyx.web

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

private enum class PreviewMode { Page, Debug }

@Composable
internal actual fun WebPreview(site: PreviewSite, action: PreviewAction, finish: (String?) -> Unit) {
    val context = LocalContext.current
    var mode by remember(site, action) {
        mutableStateOf(if (action == PreviewAction.Run) PreviewMode.Debug else null)
    }

    val browser = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finish(null)
    }

    LaunchedEffect(site, mode) {
        val selected = mode ?: return@LaunchedEffect
        try {
            val provider = CustomTabsClient.getPackageName(context, listOf("com.android.chrome"), true)
                ?: CustomTabsClient.getPackageName(context, emptyList())
                ?: error("Install Chrome or another browser that supports Custom Tabs.")
            val inspector = if (selected == PreviewMode.Debug) {
                withContext(Dispatchers.IO) {
                    val eruda = context.assets.open("eruda/eruda.js").use { it.readBytes() }
                    val styles = context.assets.open("eruda/styles.js").use { it.readBytes() }
                    eruda + '\n'.code.toByte() + styles
                }
            } else null

            servePreview(site, inspector) { url ->
                val tab = CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .setUrlBarHidingEnabled(true)
                    .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
                    .build()
                tab.intent.setPackage(provider)
                tab.intent.data = Uri.parse(url)
                browser.launch(tab.intent)
                awaitCancellation()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            finish(e.message ?: "Could not launch the website preview.")
        }
    }

    if (mode == null) {
        AlertDialog(
            onDismissRequest = { finish(null) },
            title = { Text(site.filename) },
            text = {
                Column {
                    Text("Open a local preview in a browser tab. Debug adds an inspector for elements, styles and the console.")
                    Spacer(modifier = Modifier.height(4.dp))

                    Button(onClick = { mode = PreviewMode.Page }, modifier = Modifier.fillMaxWidth()) {
                        Text("Preview")
                    }
                    OutlinedButton(onClick = { mode = PreviewMode.Debug }, modifier = Modifier.fillMaxWidth()) {
                        Text("Debug with Eruda")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { finish(null) }) { Text("Cancel") } },
        )
    }
}
