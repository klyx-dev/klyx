package com.klyx.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.github.vinceglb.filekit.path
import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun WebPreview(site: PreviewSite, action: PreviewAction, finish: (String?) -> Unit) {
    LaunchedEffect(site) {
        try {
            val page = File(site.entry.path)
            if (site.buffers.keys.any { File(it).startsWith(page.parentFile) }) {
                finish("Save your changes first. The browser reads the files on disk.")
                return@LaunchedEffect
            }
            withContext(Dispatchers.IO) { Desktop.getDesktop().browse(page.toURI()) }
            finish(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            finish(e.message ?: "Could not open the default browser.")
        }
    }
}
