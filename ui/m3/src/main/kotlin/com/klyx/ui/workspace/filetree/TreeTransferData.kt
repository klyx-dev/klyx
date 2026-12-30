package com.klyx.ui.workspace.filetree

import android.content.ClipData
import androidx.compose.ui.draganddrop.DragAndDropTransferData

internal fun treeTransferData() = DragAndDropTransferData(clipData = ClipData.newPlainText("File tree entry", ""))
