package com.klyx.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.klyx.runtime.settings.Settings
import com.klyx.runtime.settings.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class SettingsViewModel(private val store: SettingsStore) : ViewModel() {

    val settings = store.settings
    val error: StateFlow<String?>
        field = MutableStateFlow(null)

    fun update(transform: (Settings) -> Settings) {
        viewModelScope.launch {
            try {
                store.update(transform)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error.value = e.message ?: "Could not update settings."
            }
        }
    }

    fun dismissError() {
        error.value = null
    }
}
