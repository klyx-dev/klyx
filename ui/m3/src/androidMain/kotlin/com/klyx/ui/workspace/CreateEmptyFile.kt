package com.klyx.ui.workspace

import kotlinx.io.files.Path
import java.io.File

internal actual fun createEmptyFile(path: Path) {
    check(File(path.toString()).createNewFile()) { "An entry named ${path.name} already exists." }
}
