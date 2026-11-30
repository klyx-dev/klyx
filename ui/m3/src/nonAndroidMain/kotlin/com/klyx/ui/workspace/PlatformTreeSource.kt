package com.klyx.ui.workspace

import com.klyx.ui.workspace.filetree.FileTreeSource
import io.github.vinceglb.filekit.PlatformFile

internal actual fun platformTreeSource(root: PlatformFile): FileTreeSource = LocalFileTreeSource(root)

internal actual fun retainWorkspaceFileAccess(file: PlatformFile) = Unit
