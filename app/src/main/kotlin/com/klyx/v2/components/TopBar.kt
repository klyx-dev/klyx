package com.klyx.v2.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.klyx.v2.icons.FolderOpen

@Composable
fun TopBar(
    projectName: String?,
    activeFileName: String?,
    onOpenDrawer: () -> Unit,
    onTitleClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tonalColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = colors.surfaceContainer,
        contentColor = colors.onSurface,
    )
    val containerSize = IconButtonDefaults.smallContainerSize(
        widthOption = IconButtonDefaults.IconButtonWidthOption.Wide
    )
    val iconSize = IconButtonDefaults.extraSmallIconSize

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalIconButton(
            onClick = onOpenDrawer,
            colors = tonalColors,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(containerSize),
        ) {
            Icon(
                imageVector = FolderOpen,
                contentDescription = "Open file explorer",
                modifier = Modifier.size(iconSize),
            )
        }

        Surface(
            onClick = onTitleClick,
            shape = RoundedCornerShape(50),
            color = colors.surfaceContainer,
            modifier = Modifier
                .weight(1f)
                .height(containerSize.height),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = activeFileName ?: projectName ?: "Klyx",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (activeFileName != null && projectName != null) {
                        Text(
                            text = projectName,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        ButtonGroup(
            overflowIndicator = { menuState ->
                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
            },
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            customItem(
                buttonGroupContent = {
                    val leading = ButtonGroupDefaults.connectedLeadingButtonShapes()

                    FilledTonalIconButton(
                        onClick = onSearchClick,
                        colors = tonalColors,
                        shapes = IconButtonDefaults.shapes(
                            shape = leading.shape,
                            pressedShape = leading.pressedShape,
                        ),
                        modifier = Modifier.size(containerSize),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ManageSearch,
                            contentDescription = "Command Palette",
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                menuContent = { state ->
                    DropdownMenuItem(
                        text = { Text("Command Palette") },
                        onClick = {
                            onSearchClick()
                            state.dismiss()
                        },
                    )
                },
            )

            customItem(
                buttonGroupContent = {
                    val trailing = ButtonGroupDefaults.connectedTrailingButtonShapes()
                    FilledTonalIconButton(
                        onClick = onSettingsClick,
                        colors = tonalColors,
                        shapes = IconButtonDefaults.shapes(
                            shape = trailing.shape,
                            pressedShape = trailing.pressedShape,
                        ),
                        modifier = Modifier.size(containerSize),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                menuContent = { state ->
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        onClick = {
                            onSettingsClick()
                            state.dismiss()
                        },
                    )
                },
            )
        }
    }
}
