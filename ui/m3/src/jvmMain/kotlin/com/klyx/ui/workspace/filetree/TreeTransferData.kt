package com.klyx.ui.workspace.filetree

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropTransferAction
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.DragAndDropTransferable
import java.awt.datatransfer.StringSelection

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun treeTransferData() = DragAndDropTransferData(
    transferable = DragAndDropTransferable(StringSelection("")),
    supportedActions = listOf(DragAndDropTransferAction.Move),
)
