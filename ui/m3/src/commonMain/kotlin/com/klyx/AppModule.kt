package com.klyx

import com.dokar.sonner.ToasterState
import com.klyx.core.CoreModule
import com.klyx.lsp.LspModule
import com.klyx.runtime.RuntimeModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module
import org.koin.core.annotation.Singleton

@Module(includes = [CoreModule::class, RuntimeModule::class, LspModule::class])
@ComponentScan("com.klyx")
object AppModule

@Singleton
fun toasterState(): ToasterState {
    return ToasterState(
        coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        onDismissed = null
    )
}
