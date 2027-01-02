package com.klyx

import com.klyx.core.CoreModule
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module

@Module(includes = [CoreModule::class])
@ComponentScan("com.klyx")
object AppModule
