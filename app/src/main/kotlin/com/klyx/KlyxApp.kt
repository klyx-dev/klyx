package com.klyx

import android.app.Application
import com.klyx.core.log
import com.klyx.di.initApp
import com.klyx.v2.crash.CrashReporter
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger

class KlyxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        log("KlyxApp", "onCreate")

        CrashReporter.install(this)
        CrashReporter.capturePreviousExit(this)

        initApp {
            androidLogger()
            androidContext(this@KlyxApp)
        }
    }
}
