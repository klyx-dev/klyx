package com.klyx.ui.settings.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.klyx.core.resources.FontOption
import com.klyx.runtime.settings.Settings

@Composable
internal fun EditorFontPreview(s: Settings) {
    val editor = s.editor.toEditorSettings(readOnly = true)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Text(
            text = "fun main() {\n    println(\"Hello, Klyx!\")\n}",
            modifier = Modifier.padding(12.dp),
            fontFamily = FontOption.fromId(s.fontName).family(),
            fontSize = editor.fontSizeSp.sp,
            lineHeight = (editor.fontSizeSp * editor.lineSpacingMult).sp
        )
    }
}
