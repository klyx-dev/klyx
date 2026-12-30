package com.klyx.ui.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal object EditorPopupDefaults {
    val Shape = RoundedCornerShape(8.dp)
    val Elevation = 6.dp
    val BorderWidth = 1.dp
}

@Composable
internal fun EditorPopupSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier,
        shape = EditorPopupDefaults.Shape,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        shadowElevation = EditorPopupDefaults.Elevation,
        border = BorderStroke(
            width = EditorPopupDefaults.BorderWidth,
            color = colors.outlineVariant,
        ),
        content = content,
    )
}
