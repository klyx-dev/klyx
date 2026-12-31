package com.klyx

import android.app.Application
import android.util.Log
import com.klyx.di.initApp
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger

class KlyxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Log.i("KlyxApp", "onCreate")

        CrashReporter.install(this)
        CrashReporter.capturePreviousExit(this)

        initApp {
            androidLogger()
            androidContext(this@KlyxApp)
        }
    }
}
