package com.klyx.runtime.workspace

import com.klyx.core.io.FileRef
import com.klyx.core.io.name

data class Project(
    val id: ProjectId,
    val root: FileRef,
    val name: String = root.name,
)
