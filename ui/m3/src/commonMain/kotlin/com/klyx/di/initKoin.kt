package com.klyx.di

import com.klyx.core.CoreModule
import com.klyx.runtime.RuntimeModule
import org.koin.core.KoinApplication
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.includes
import org.koin.plugin.module.dsl.startKoin
import org.koin.core.annotation.KoinApplication as AKoinApplication

@AKoinApplication(modules = [CoreModule::class, RuntimeModule::class])
class KoinApp

@IgnorableReturnValue
fun initApp(config: KoinAppDeclaration? = null): KoinApplication {
    val koinApplication = startKoin<KoinApp> { includes(config) }
    return startApp(koinApplication)
}
