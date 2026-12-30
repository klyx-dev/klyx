package com.klyx.ui.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.klyx.lsp.EditorLsp
import com.klyx.lsp.TermuxBridge
import com.klyx.lsp.TermuxPermissionConsent
import com.klyx.lsp.ensureSession
import com.klyx.runtime.editor.EditorStore
import com.klyx.runtime.workspace.Workspace
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
internal fun TermuxPermissionDialog() {
    val consent = koinInject<TermuxPermissionConsent>()
    val lsp = koinInject<EditorLsp>()
    val workspace = koinInject<Workspace>()
    val editors = koinInject<EditorStore>()

    val visible by consent.showPrompt.collectAsState()

    var dontAskAgain by remember(visible) { mutableStateOf(false) }
    var awaitingPermission by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (
                event == Lifecycle.Event.ON_RESUME &&
                awaitingPermission &&
                TermuxBridge.hasRunCommandPermission()
            ) {
                awaitingPermission = false

                scope.launch {
                    workspace.documents.value.values
                        .toList()
                        .forEach { document ->
                            if (editors.controllersFor(document.id).isNotEmpty()) {
                                lsp.ensureSession(document)
                            }
                        }
                }
            }
        }

        lifecycle.addObserver(observer)

        onDispose {
            lifecycle.removeObserver(observer)
        }
    }

    if (!visible) return

    fun dismiss() {
        scope.launch {
            consent.dismiss(dontAskAgain)
        }
    }

    TermuxPermissionContent(
        dontAskAgain = dontAskAgain,
        onDontAskAgainChange = { dontAskAgain = it },
        onDismiss = ::dismiss,
        onContinue = {
            scope.launch {
                consent.dismiss(dontAskAgain)
                awaitingPermission = true

                if (!TermuxBridge.requestRunCommandPermission()) {
                    val _ = TermuxBridge.openAppSettings()
                }
            }
        },
    )
}

@Composable
private fun TermuxPermissionContent(
    dontAskAgain: Boolean,
    onDontAskAgainChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onContinue: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 400.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Terminal,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Enable language servers",
                            style = typography.headlineSmall,
                        )

                        Text(
                            text = "Allow Klyx to run language servers through Termux for a smarter coding experience.",
                            style = typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    LanguageServerFeatures()

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )

                        Text(
                            text = "This permission allows Klyx to execute commands in Termux. You can continue editing without granting it.",
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .toggleable(
                            value = dontAskAgain,
                            role = Role.Checkbox,
                            onValueChange = onDontAskAgainChange,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Checkbox(
                        checked = dontAskAgain,
                        onCheckedChange = null,
                    )

                    Text(
                        text = "Don't ask again",
                        style = typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(
                        space = 8.dp,
                        alignment = Alignment.End,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Not now")
                    }

                    Button(onClick = onContinue) {
                        Text("Continue")

                        Spacer(Modifier.width(8.dp))

                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageServerFeatures() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PermissionFeature(
                icon = Icons.Outlined.AutoAwesome,
                title = "Code completion",
                description = "Intelligent suggestions as you type",
            )

            PermissionFeature(
                icon = Icons.Outlined.ErrorOutline,
                title = "Live diagnostics",
                description = "Detect errors and warnings",
            )

            PermissionFeature(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                title = "Inline documentation",
                description = "Explore symbols without leaving the editor",
            )
        }
    }
}

@Composable
private fun PermissionFeature(
    icon: ImageVector,
    title: String,
    description: String,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(22.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = typography.titleSmall,
            )

            Text(
                text = description,
                style = typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
