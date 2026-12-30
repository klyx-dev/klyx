package com.klyx.platform

import androidx.compose.ui.platform.LocalContext

typealias PlatformContext = android.content.Context

inline val LocalPlatformContext get() = LocalContext
