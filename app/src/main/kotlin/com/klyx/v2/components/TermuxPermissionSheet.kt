package com.klyx.v2.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.klyx.lsp.TermuxBridge
import com.klyx.lsp.hasRunCommandPermission
import com.klyx.lsp.openAppSettings
import kotlinx.coroutines.launch

private val PermissionSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val PermissionCardShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermuxPermissionSheet(
    visible: Boolean,
    onDismiss: (dontAskAgain: Boolean) -> Unit,
    onPermissionGranted: () -> Unit,
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted || hasRunCommandPermission()) {
            onPermissionGranted()
        } else {
            val activity = context.findActivity()
            val canShowRationale = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                TermuxBridge.RUN_COMMAND_PERMISSION,
            )

            if (!canShowRationale) {
                Toast.makeText(
                    context,
                    "Enable Termux Run Command permission in App Permissions",
                    Toast.LENGTH_LONG,
                ).show()
                openAppSettings()
            }
        }
    }

    if (!visible) return

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden),
    )
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    var dontAskAgain by remember(visible) { mutableStateOf(false) }

    val closeSheet: (() -> Unit) -> Unit = { after ->
        scope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            if (!sheetState.isVisible) {
                onDismiss(dontAskAgain)
                after()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { onDismiss(dontAskAgain) },
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = PermissionSheetShape,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .background(colors.primaryContainer, CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Terminal,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Termux permission required",
                        style = typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Allow Klyx to start language servers via Termux",
                        style = typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = colors.surfaceContainerHighest.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable { closeSheet {} },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Surface(
                shape = PermissionCardShape,
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    TermuxFeatureRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "Code completion",
                        description = "Intelligent suggestions as you type",
                    )
                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.25f),
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                    TermuxFeatureRow(
                        icon = Icons.Outlined.ErrorOutline,
                        title = "Live diagnostics",
                        description = "Detect errors and warnings while editing",
                    )
                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.25f),
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                    TermuxFeatureRow(
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        title = "Hover docs & navigation",
                        description = "Explore symbols, references, and quick fixes",
                    )
                }
            }

            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp),
                )
                Text(
                    text = "Grants com.termux.permission.RUN_COMMAND so Klyx can launch installed language servers. You can keep editing without it.",
                    style = typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .toggleable(
                        value = dontAskAgain,
                        role = Role.Checkbox,
                        onValueChange = { dontAskAgain = it },
                    )
                    .padding(horizontal = 4.dp),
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
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { closeSheet {} }) {
                    Text("Not now")
                }

                Button(
                    onClick = {
                        closeSheet {
                            permissionLauncher.launch(TermuxBridge.RUN_COMMAND_PERMISSION)
                        }
                    },
                ) {
                    Text("Grant")
                    Spacer(Modifier.width(6.dp))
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

@Composable
private fun TermuxFeatureRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = typography.titleSmall,
                color = colors.onSurface,
            )
            Text(
                text = description,
                style = typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
