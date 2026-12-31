package com.klyx.runtime.document

import com.klyx.core.utils.relativeTo
import com.klyx.core.io.FileRef

internal fun isWorkspaceSessionFile(file: FileRef, sessionFile: FileRef): Boolean =
    runCatching { file.relativeTo(sessionFile).toString() == "." }.getOrDefault(false)
