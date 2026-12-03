package com.klyx.ui.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.klyx.platform.Platform
import com.klyx.platform.currentPlatform
import com.klyx.runtime.settings.CustomLspServer
import com.klyx.runtime.settings.Settings
import com.klyx.ui.workspace.WorkspaceShortcut
import com.klyx.ui.workspace.normalizeWorkspaceShortcut

@Composable
internal fun ShortcutSetting(
    shortcut: WorkspaceShortcut,
    bindings: Map<String, String>,
    onChange: (String) -> Unit,
) {
    val value = shortcut.binding(bindings)
    val default = shortcut.binding(emptyMap())
    var draft by remember(value) { mutableStateOf(value) }
    val normalized = normalizeWorkspaceShortcut(draft)
    val conflict = normalized?.takeIf { it.isNotEmpty() }?.let { binding ->
        WorkspaceShortcut.entries.firstOrNull { it != shortcut && it.binding(bindings) == binding }
    }
    val message = when {
        normalized == null -> "Use a shortcut such as Ctrl+Shift+S or F8."
        conflict != null -> "Already assigned to ${conflict.title}."
        else -> null
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text(shortcut.title) },
            placeholder = { Text("Unassigned") },
            isError = message != null,
            supportingText = message?.let { { Text(it) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (draft != value || value != default) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (value != default) {
                    TextButton(onClick = { draft = default }) { Text("Default") }
                }
                if (draft != value) {
                    TextButton(onClick = { draft = value }) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            val binding = requireNotNull(normalized)
                            draft = binding
                            onChange(binding)
                        },
                        enabled = message == null,
                    ) { Text("Apply") }
                }
            }
        }
    }
}

@Composable
internal fun CustomServersEditor(
    servers: List<CustomLspServer>,
    update: ((Settings) -> Settings) -> Unit
) {
    var editing by remember { mutableStateOf<CustomLspServer?>(null) }
    var original by remember { mutableStateOf<CustomLspServer?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (servers.isEmpty()) {
            Text("No custom language servers configured.", style = MaterialTheme.typography.bodySmall)
        }

        servers.forEach { server ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(server.languageId)
                    Text(
                        if (server.manualSocket) "localhost:${server.port}" else server.command,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                TextButton(
                    onClick = {
                        original = server
                        editing = server
                    }
                ) {
                    Text("Edit")
                }

                TextButton(
                    onClick = {
                        update { it.copy(customLspServers = it.customLspServers - server) }
                    }
                ) {
                    Text("Remove")
                }
            }
        }
        TextButton(onClick = { original = null; editing = CustomLspServer("") }) { Text("Add server") }
    }

    editing?.let { server ->
        ServerDialog(server = server, onDismiss = { editing = null }) { replacement ->
            val old = original

            update { settings ->
                val list = settings.customLspServers.toMutableList()
                val index = if (old == null) -1 else list.indexOf(old)
                if (index >= 0) list[index] = replacement else if (old == null) list.add(replacement)
                settings.copy(customLspServers = list)
            }
            editing = null
        }
    }
}

@Composable
private fun ServerDialog(
    server: CustomLspServer,
    onDismiss: () -> Unit,
    onSave: (CustomLspServer) -> Unit
) {
    var language by remember(server) { mutableStateOf(server.languageId) }
    var extensions by remember(server) { mutableStateOf(server.extensions.joinToString(", ")) }
    var command by remember(server) { mutableStateOf(server.command) }
    var args by remember(server) { mutableStateOf(server.args.joinToString("\n")) }
    var port by remember(server) { mutableStateOf(server.port.toString()) }
    var manual by remember(server) { mutableStateOf(server.manualSocket) }
    var contentOnly by remember(server) { mutableStateOf(server.supportsContentOnly) }
    val portNumber = port.toIntOrNull()
    val showPort = manual || currentPlatform == Platform.ANDROID
    val valid = language.isNotBlank() &&
            (if (manual) portNumber in 1..65535 else command.isNotBlank() &&
                    (!showPort || portNumber in 0..65535))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Language server") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(language, { language = it }, label = { Text("Language ID") }, singleLine = true)
                OutlinedTextField(extensions, { extensions = it }, label = { Text("Extensions (comma separated)") })
                SettingsToggle("Manual socket", "Connect to a local server", manual, true) { manual = it }
                if (!manual) {
                    OutlinedTextField(command, { command = it }, label = { Text("Command") }, singleLine = true)
                    OutlinedTextField(args, { args = it }, label = { Text("Arguments (one per line)") })
                }
                if (showPort) {
                    OutlinedTextField(port, { port = it }, label = { Text("Port") }, singleLine = true)
                }
                SettingsToggle(
                    "Content-only support",
                    "Allow documents without file paths",
                    contentOnly,
                    true
                ) { contentOnly = it }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(
                    server.copy(
                        languageId = language.trim(),
                        extensions = extensions.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                        command = command,
                        args = if (args.isEmpty()) emptyList() else args.lines(),
                        port = if (showPort) portNumber ?: 0 else server.port,
                        manualSocket = manual,
                        supportsContentOnly = contentOnly
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
