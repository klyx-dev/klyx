package com.klyx.core

import android.util.Log

private const val DEFAULT_TAG = "Klyx"

fun log(message: String, tag: String = DEFAULT_TAG) {
    Log.d(tag, message)
}

fun info(message: String, tag: String = DEFAULT_TAG) {
    Log.i(tag, message)
}

fun warn(message: String, tr: Throwable? = null, tag: String = DEFAULT_TAG) {
    Log.w(tag, message, tr)
}
