package com.klyx.runtime.fs

import android.os.Environment
import io.github.vinceglb.filekit.utils.toKotlinxPath

val systemHomeDirectory = Environment.getExternalStorageDirectory().toKotlinxPath()
