package com.klyx.ui.workspace.filetree

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import platform.Foundation.NSItemProvider
import platform.UIKit.UIDragItem

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun treeTransferData() = DragAndDropTransferData(
    items = listOf(UIDragItem(itemProvider = NSItemProvider())),
)
