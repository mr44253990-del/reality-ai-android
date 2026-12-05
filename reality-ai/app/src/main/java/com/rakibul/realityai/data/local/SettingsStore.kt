package com.rakibul.realityai.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rakibul.realityai.domain.model.AiProvider
import com.rakibul.realityai.domain.model.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reality_ai_settings",
)

/**
 * Provider / model / base-URL configuration backed by Preferences
 * DataStore. The API key is AES/GCM-encrypted with [CryptoHelper] before
 * it is written and decrypted only when read back for use; it is never
 * logged and never hard-coded anywhere in the app.
 */
@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext context: Context,
    private val cryptoHelper: CryptoHelper,
) {
    private val dataStore: DataStore<Preferences> = context.settingsDataStore

    companion object {
        private val KEY_PROVIDER = stringPreferencesKey("provider")
        private val KEY_MODEL = stringPreferencesKey("model")
        private val KEY_BASE_URL = stringPreferencesKey("base_url")
        private val KEY_API_KEY_ENCRYPTED = stringPreferencesKey("api_key_encrypted")
        private val KEY_OFFLINE_ONLY = booleanPreferencesKey("offline_only")
        private val KEY_ON_DEVICE_MODELS = booleanPreferencesKey("on_device_models")
    }

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            provider = prefs[KEY_PROVIDER] ?: AiProvider.OFFLINE,
            model = prefs[KEY_MODEL] ?: "",
            baseUrl = prefs[KEY_BASE_URL] ?: "",
            hasApiKey = !prefs[KEY_API_KEY_ENCRYPTED].isNullOrBlank(),
            offlineOnly = prefs[KEY_OFFLINE_ONLY] ?: true,
            onDeviceModelsEnabled = prefs[KEY_ON_DEVICE_MODELS] ?: true,
        )
    }

    /** Decrypted API key, or null when none is saved. Callers must not log it. */
    suspend fun getApiKey(): String? {
        val encrypted = dataStore.data.first()[KEY_API_KEY_ENCRYPTED]
        return cryptoHelper.decrypt(encrypted)
    }

    suspend fun updateProvider(provider: String) {
        dataStore.edit { it[KEY_PROVIDER] = provider }
    }

    suspend fun updateModel(model: String) {
        dataStore.edit { it[KEY_MODEL] = model.trim() }
    }

    suspend fun updateBaseUrl(baseUrl: String) {
        dataStore.edit { it[KEY_BASE_URL] = baseUrl.trim() }
    }

    suspend fun saveApiKey(apiKey: String) {
        val encrypted = cryptoHelper.encrypt(apiKey.trim())
        dataStore.edit {
            if (encrypted == null) it.remove(KEY_API_KEY_ENCRYPTED) else it[KEY_API_KEY_ENCRYPTED] = encrypted
        }
    }

    suspend fun clearApiKey() {
        dataStore.edit { it.remove(KEY_API_KEY_ENCRYPTED) }
    }

    suspend fun updateOfflineOnly(offlineOnly: Boolean) {
        dataStore.edit { it[KEY_OFFLINE_ONLY] = offlineOnly }
    }

    suspend fun updateOnDeviceModelsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_ON_DEVICE_MODELS] = enabled }
    }
}
