package com.klyx.lsp

import com.klyx.core.App
import com.klyx.core.applicationContext
import com.klyx.core.io.FileRef
import com.klyx.core.io.path
import java.io.File

internal fun isAppPrivateFile(file: FileRef): Boolean {
    val context = App.global.applicationContext
    val roots = listOf(context.dataDir, context.createDeviceProtectedStorageContext().dataDir)
    return isPathInDirectories(File(file.path).canonicalPath, roots.map { it.canonicalPath })
}
