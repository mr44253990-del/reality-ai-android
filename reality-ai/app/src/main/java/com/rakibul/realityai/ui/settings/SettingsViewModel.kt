package com.rakibul.realityai.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.realityai.data.local.SettingsStore
import com.rakibul.realityai.domain.model.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsStore,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun updateProvider(provider: String) {
        viewModelScope.launch { settingsStore.updateProvider(provider) }
    }

    fun updateModel(model: String) {
        viewModelScope.launch { settingsStore.updateModel(model) }
    }

    fun updateBaseUrl(baseUrl: String) {
        viewModelScope.launch { settingsStore.updateBaseUrl(baseUrl) }
    }

    fun saveApiKey(apiKey: String) {
        viewModelScope.launch { settingsStore.saveApiKey(apiKey) }
    }

    fun clearApiKey() {
        viewModelScope.launch { settingsStore.clearApiKey() }
    }

    fun updateOfflineOnly(offlineOnly: Boolean) {
        viewModelScope.launch { settingsStore.updateOfflineOnly(offlineOnly) }
    }

    fun updateOnDeviceModelsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateOnDeviceModelsEnabled(enabled) }
    }
}
