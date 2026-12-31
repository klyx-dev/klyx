package com.klyx.runtime.fs

import android.os.Environment
import com.klyx.core.io.toKotlinxPath

val systemHomeDirectory = Environment.getExternalStorageDirectory().toKotlinxPath()
