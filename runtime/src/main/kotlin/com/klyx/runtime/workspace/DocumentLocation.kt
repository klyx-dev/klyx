package com.klyx.runtime.workspace

import com.klyx.core.io.FileRef
import kotlinx.io.files.Path

sealed interface DocumentLocation {
    data class Project(val projectId: ProjectId, val relativePath: Path) : DocumentLocation
    data class Platform(val file: FileRef) : DocumentLocation
}
