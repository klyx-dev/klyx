package com.klyx

import com.klyx.core.BuildConfig

object BuildInfo {
    const val COMMIT: String = BuildConfig.COMMIT
    const val SHORT_COMMIT: String = BuildConfig.SHORT_COMMIT
    const val BRANCH: String = BuildConfig.BRANCH
}
