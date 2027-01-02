package com.klyx.ui.workspace.filetree

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val LocationCardShape = RoundedCornerShape(12.dp)

@Composable
fun FileTreeDialogs(state: FileTreeState) {
    when (val d = state.dialog) {
        null -> Unit

        is FileTreeDialog.NewEntry -> NameSheet(
            icon = if (d.isDirectory) {
                Icons.Outlined.CreateNewFolder
            } else {
                Icons.AutoMirrored.Outlined.NoteAdd
            },
            title = if (d.isDirectory) "New folder" else "New file",
            subtitle = if (d.isDirectory) "Choose a name for the new folder" else "Choose a name for the new file",
            locationPath = state.displayLocation(d.parent),
            placeholder = if (d.isDirectory) "my_folder" else "my_file.rs",
            initial = "",
            confirmLabel = "Create",
            validate = { state.validateName(d.parent, it) },
            onDismiss = state::dismissDialog,
            onConfirm = {
                state.create(d.parent, it.trim(), d.isDirectory)
            },
        )

        is FileTreeDialog.Rename -> NameSheet(
            icon = Icons.Outlined.DriveFileRenameOutline,
            title = "Rename",
            subtitle = "Enter a new name for \"${d.row.entry.name}\"",
            locationPath = state.displayLocation(d.row.parent),
            placeholder = "New name",
            initial = d.row.entry.name,
            confirmLabel = "Rename",
            validate = { state.validateName(d.row.parent, it, ignorePath = d.row.path) },
            onDismiss = state::dismissDialog,
            onConfirm = {
                if (it.trim() != d.row.entry.name) state.rename(d.row, it.trim())
            },
        )

        is FileTreeDialog.ConfirmDelete -> ConfirmDeleteSheet(
            name = d.row.entry.name,
            locationPath = state.displayLocation(d.row.parent),
            isDirectory = d.row.isDirectory,
            onDismiss = state::dismissDialog,
            onConfirm = { state.delete(d.row) },
        )

        is FileTreeDialog.Failure -> FailureSheet(
            message = d.message,
            onDismiss = state::dismissDialog,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameSheet(
    icon: ImageVector,
    title: String,
    subtitle: String,
    locationPath: String,
    placeholder: String,
    initial: String,
    confirmLabel: String,
    validate: (String) -> String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
    )
    val scope = rememberCoroutineScope()
    val dismissWithAnimation: (() -> Unit) -> Unit = { afterDismiss ->
        if (sheetState.targetValue != SheetValue.Hidden) {
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                if (!sheetState.isVisible) {
                    onDismiss()
                    afterDismiss()
                }
            }
        }
    }

    val textState = rememberTextFieldState(
        initialText = initial,
        initialSelection = TextRange(
            start = 0,
            end = initial.lastIndexOf('.').takeIf { it > 0 } ?: initial.length,
        ),
    )

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focus.requestFocus()
    }

    val error by remember(textState) {
        derivedStateOf { validate(textState.text.toString()) }
    }
    val showError = error != null && textState.text.isNotEmpty()
    val typedName by remember(textState) {
        derivedStateOf { textState.text.toString().trim() }
    }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = SheetShape,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .background(colors.primaryContainer, RoundedCornerShape(12.dp)),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    Text(
                        text = subtitle,
                        style = typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SheetCloseButton(onClick = { dismissWithAnimation {} })
            }

            LocationPreviewCard(
                locationPath = locationPath,
                entryName = typedName,
                isError = showError,
            )

            OutlinedTextField(
                state = textState,
                lineLimits = TextFieldLineLimits.SingleLine,
                placeholder = { Text(placeholder) },
                isError = showError,
                supportingText = if (showError) {
                    { Text(error.orEmpty()) }
                } else {
                    null
                },
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { performDefaultAction ->
                    val text = textState.text.toString()
                    if (validate(text) == null) {
                        performDefaultAction()
                        dismissWithAnimation { onConfirm(text) }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onPreviewKeyEvent {
                        if (it.type == KeyEventType.KeyDown && it.key == Key.Enter && error == null) {
                            val text = textState.text.toString()
                            dismissWithAnimation { onConfirm(text) }
                            true
                        } else {
                            false
                        }
                    },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { dismissWithAnimation {} },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val text = textState.text.toString()
                        dismissWithAnimation { onConfirm(text) }
                    },
                    enabled = error == null,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Text(confirmLabel)
                }
            }
        }
    }
}

@Composable
private fun LocationPreviewCard(
    locationPath: String,
    entryName: String,
    isError: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Surface(
        shape = LocationCardShape,
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.onSurfaceVariant)) {
                        append(locationPath)
                    }
                    if (entryName.isNotEmpty()) {
                        withStyle(SpanStyle(color = colors.onSurfaceVariant.copy(alpha = 0.7f))) {
                            append("/")
                        }
                        withStyle(
                            SpanStyle(
                                color = if (isError) colors.error else colors.primary,
                                fontWeight = FontWeight.Medium,
                            ),
                        ) {
                            append(entryName)
                        }
                    }
                },
                style = typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SheetCloseButton(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.size(34.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close",
                tint = colors.onSurface,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfirmDeleteSheet(
    name: String,
    locationPath: String,
    isDirectory: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
    )
    val scope = rememberCoroutineScope()
    val dismissWithAnimation: (() -> Unit) -> Unit = { afterDismiss ->
        if (sheetState.targetValue != SheetValue.Hidden) {
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                if (!sheetState.isVisible) {
                    onDismiss()
                    afterDismiss()
                }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = SheetShape,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (isDirectory) "Delete folder?" else "Delete file?",
                style = typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            LocationPreviewCard(
                locationPath = locationPath,
                entryName = name,
                isError = true,
            )
            Text(
                text = if (isDirectory) {
                    "This folder and everything inside it will be permanently deleted."
                } else {
                    "This file will be permanently deleted."
                },
                style = typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { dismissWithAnimation {} },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = { dismissWithAnimation(onConfirm) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.error,
                        contentColor = colors.onError,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Text("Delete")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FailureSheet(
    message: String,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
    )
    val scope = rememberCoroutineScope()
    val dismissWithAnimation: () -> Unit = {
        if (sheetState.targetValue != SheetValue.Hidden) {
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                if (!sheetState.isVisible) {
                    onDismiss()
                }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = SheetShape,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Operation failed",
                style = typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                text = message,
                style = typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = dismissWithAnimation,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                Text("OK")
            }
        }
    }
}
