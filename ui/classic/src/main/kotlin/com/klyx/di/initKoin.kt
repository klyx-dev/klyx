package com.klyx.di

import com.klyx.AppModule
import com.klyx.ui.theme.ThemeRegistry
import org.koin.core.KoinApplication
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.includes
import org.koin.plugin.module.dsl.startKoin
import org.koin.core.annotation.KoinApplication as AKoinApplication

@AKoinApplication(modules = [AppModule::class])
class KoinApp

@IgnorableReturnValue
fun initApp(config: KoinAppDeclaration? = null): KoinApplication {
    val koinApplication = startKoin<KoinApp> { includes(config) }
    return startApp(koinApplication, ThemeRegistry::initialize)
}
