package com.klyx.editor

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
import io.github.lumkit.sweeteditor.EditorCursorRect
import kotlin.math.roundToInt

class CompletionPopupPositionProvider(
    private val anchor: EditorCursorRect,
    private val marginPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val cursorWindowX = anchorBounds.left + anchor.x.roundToInt()
        val cursorWindowY = anchorBounds.top + anchor.y.roundToInt()
        val cursorHeight = anchor.height.roundToInt().coerceAtLeast(1)

        val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
        val x = cursorWindowX.coerceIn(marginPx, maxX)

        val belowY = cursorWindowY + cursorHeight + 4
        val maxY = (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx)
        val minY = marginPx

        val y = if (belowY <= maxY) {
            belowY
        } else {
            val spaceAbove = cursorWindowY - minY
            val spaceBelow = windowSize.height - (cursorWindowY + cursorHeight) - marginPx
            if (popupContentSize.height in (spaceBelow + 1)..spaceAbove) {
                (cursorWindowY - popupContentSize.height - 4).coerceAtLeast(minY)
            } else {
                maxY
            }
        }

        return IntOffset(x, y)
    }
}
