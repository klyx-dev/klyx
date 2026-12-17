package com.klyx.web

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.Dialog
import platform.WebKit.WKWebView

@Composable
internal actual fun WebPreview(site: PreviewSite, action: PreviewAction, finish: (String?) -> Unit) {
    Dialog(onDismissRequest = { finish(null) }) {
        Column {
            TextButton(onClick = { finish(null) }) { Text("Close preview") }
            UIKitView(
                factory = {
                    WKWebView().apply {
                        val _ = loadFileURL(site.entry.nsUrl, allowingReadAccessToURL = (site.root ?: site.entry).nsUrl)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
