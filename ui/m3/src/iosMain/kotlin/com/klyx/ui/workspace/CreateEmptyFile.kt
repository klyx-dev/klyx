package com.klyx.ui.workspace

import kotlinx.io.files.Path
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.O_CREAT
import platform.posix.O_EXCL
import platform.posix.O_WRONLY
import platform.posix.close
import platform.posix.errno
import platform.posix.open
import platform.posix.strerror

@OptIn(ExperimentalForeignApi::class)
internal actual fun createEmptyFile(path: Path) {
    val fd = open(path.toString(), O_CREAT or O_EXCL or O_WRONLY, 438) // 0666, subject to umask
    check(fd >= 0) { "Cannot create ${path.name}: ${strerror(errno)?.toKString()}" }
    check(close(fd) == 0) { "Cannot close ${path.name}: ${strerror(errno)?.toKString()}" }
}
