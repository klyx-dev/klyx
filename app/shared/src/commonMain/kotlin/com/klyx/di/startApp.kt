package com.klyx.di

import com.klyx.core.App
import com.klyx.core.action.ActionRegistrationManager
import com.klyx.core.init.InitializerManager
import com.klyx.runtime.workspace.WorkspaceSessionManager
import kotlinx.coroutines.launch
import org.koin.core.KoinApplication

fun startApp(koinApplication: KoinApplication, initializeDesign: suspend () -> Unit = {}): KoinApplication {
    val koin = koinApplication.koin
    val app = App.init(koinApplication)
    val initializerManager = InitializerManager(
        initializers = koin.getAll(),
        scope = app.backgroundScope
    )

    app.initializer = initializerManager
    app.backgroundScope.launch {
        initializeDesign()
        initializerManager.start()
    }

    val disposable = koin.get<ActionRegistrationManager>().register()
    app.addDisposable(disposable)

    val job = koin.get<WorkspaceSessionManager>().start()
    app.addDisposable { job.cancel() }
    return koinApplication
}
