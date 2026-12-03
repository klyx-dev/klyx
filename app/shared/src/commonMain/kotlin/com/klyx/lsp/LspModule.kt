package com.klyx.lsp

import com.klyx.runtime.RuntimeModule
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module

@Module(includes = [RuntimeModule::class])
@ComponentScan("com.klyx.lsp")
object LspModule
