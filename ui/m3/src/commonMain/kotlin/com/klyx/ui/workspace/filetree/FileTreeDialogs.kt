package com.klyx.ui.workspace.filetree

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction

@Composable
fun FileTreeDialogs(state: FileTreeState) {
    when (val d = state.dialog) {
        null -> Unit

        is FileTreeDialog.NewEntry -> NameDialog(
            title = if (d.isDirectory) "New Folder" else "New File",
            initial = "",
            confirmLabel = "Create",
            validate = { state.validateName(d.parent, it) },
            onDismiss = state::dismissDialog,
            onConfirm = {
                state.dismissDialog()
                state.create(d.parent, it.trim(), d.isDirectory)
            },
        )

        is FileTreeDialog.Rename -> NameDialog(
            title = "Rename",
            initial = d.row.entry.name,
            confirmLabel = "Rename",
            validate = { state.validateName(d.row.parent, it, ignorePath = d.row.path) },
            onDismiss = state::dismissDialog,
            onConfirm = {
                state.dismissDialog()
                if (it.trim() != d.row.entry.name) state.rename(d.row, it.trim())
            },
        )

        is FileTreeDialog.ConfirmDelete -> AlertDialog(
            onDismissRequest = state::dismissDialog,
            title = { Text("Delete") },
            text = {
                Text(
                    if (d.row.isDirectory) {
                        "Delete \"${d.row.entry.name}\" and everything inside it? This can't be undone."
                    } else {
                        "Delete \"${d.row.entry.name}\"? This can't be undone."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.dismissDialog()
                        state.delete(d.row)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = state::dismissDialog) {
                    Text("Cancel")
                }
            },
        )

        is FileTreeDialog.Failure -> AlertDialog(
            onDismissRequest = state::dismissDialog,
            title = { Text("Operation failed") },
            text = { Text(d.message) },
            confirmButton = {
                TextButton(onClick = state::dismissDialog) {
                    Text("OK")
                }
            },
        )
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    validate: (String) -> String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val state = rememberTextFieldState(
        initialText = initial,
        initialSelection = TextRange(
            start = 0,
            end = initial.lastIndexOf('.').takeIf { it > 0 } ?: initial.length
        )
    )

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focus.requestFocus()
    }

    val error by remember(state) {
        derivedStateOf {
            validate(state.text.toString())
        }
    }
    val showError = error != null && state.text.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                isError = showError,
                supportingText = { if (showError) Text(error.orEmpty()) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { performDefaultAction ->
                    val text = state.text.toString()
                    if (validate(text) == null) {
                        performDefaultAction()
                        onConfirm(text)
                    }
                },
                modifier = Modifier
                    .focusRequester(focus)
                    .onPreviewKeyEvent {
                        if (it.type == KeyEventType.KeyDown && it.key == Key.Enter && error == null) {
                            onConfirm(state.text.toString())
                            true
                        } else {
                            false
                        }
                    }
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(state.text.toString()) },
                enabled = error == null
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
