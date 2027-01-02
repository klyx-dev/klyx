package com.klyx.web

import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.klyx.v2.workspace.EditorTab
import com.klyx.v2.workspace.Workspace
import kotlinx.coroutines.CancellationException
import org.koin.compose.koinInject

enum class PreviewAction { Run, ChooseMode }

fun Modifier.webPreviewGestures(onPreview: (PreviewAction) -> Unit): Modifier = combinedClickable(
    role = Role.Button,
    onClick = { onPreview(PreviewAction.Run) },
    onLongClickLabel = "Choose preview mode",
    onLongClick = { onPreview(PreviewAction.ChooseMode) },
)

private data class PreviewRequest(val tab: EditorTab, val action: PreviewAction)

@Composable
fun rememberWebPreview(): (EditorTab, PreviewAction) -> Unit {
    var preview by remember { mutableStateOf<PreviewRequest?>(null) }
    val workspace = koinInject<Workspace>()
    var error by remember { mutableStateOf<String?>(null) }

    preview?.let { (val tab, val action) ->
        var site by remember(tab.id) { mutableStateOf<PreviewSite?>(null) }
        LaunchedEffect(tab.id) {
            try {
                site = workspace.previewSite(tab)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                preview = null
                error = e.message ?: "Cannot open this page."
            }
        }

        site?.let {
            WebPreview(it, action) { message ->
                preview = null
                error = message
            }
        }
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Website preview") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }

    return { tab, action -> preview = PreviewRequest(tab, action) }
}
