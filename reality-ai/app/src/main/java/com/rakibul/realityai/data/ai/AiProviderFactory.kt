package com.rakibul.realityai.data.ai

import com.rakibul.realityai.data.local.SettingsStore
import com.rakibul.realityai.domain.model.AiProvider as AiProviderConfig
import com.rakibul.realityai.domain.model.AppSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Builds the configured [AiProvider] from the user's settings, or returns
 * null when nothing usable is configured. The API key is read decrypted
 * from the encrypted SettingsStore and is never logged or stored here.
 *
 * Rules (kept honest on purpose):
 * - Provider "offline" or the "Offline only" switch on -> no provider.
 * - OpenAI-compatible / Gemini need a saved API key; Ollama needs none
 *   (it talks to a local server) but needs a base URL.
 * - A blank base URL / model falls back to the documented default for the
 *   chosen provider; the UI shows those defaults so nothing is hidden.
 */
@Singleton
class AiProviderFactory @Inject constructor(
    private val settingsStore: SettingsStore,
) : AiProviderSource {

    override suspend fun currentProvider(): AiProvider? {
        val settings = settingsStore.settings.first()
        if (!isConfigured(settings)) return null
        val baseUrl = settings.baseUrl.ifBlank { defaultBaseUrl(settings.provider) }
            ?: return null
        val model = settings.model.ifBlank { defaultModel(settings.provider) }
        val apiKey = settingsStore.getApiKey()
        if (settings.provider != AiProviderConfig.OLLAMA && apiKey.isNullOrBlank()) return null
        return OpenAiCompatibleProvider(baseUrl = baseUrl, model = model, apiKey = apiKey)
    }

    override suspend fun isConfigured(): Boolean =
        isConfigured(settingsStore.settings.first())

    fun isConfigured(settings: AppSettings): Boolean {
        if (settings.provider == AiProviderConfig.OFFLINE || settings.offlineOnly) return false
        if (settings.provider == AiProviderConfig.OLLAMA) return true
        // OpenAI-compatible and Gemini need a saved key.
        return settings.hasApiKey
    }

    /** Short status line for the assistant / agents screens. Never includes the key. */
    suspend fun describeStatus(): String {
        val settings = settingsStore.settings.first()
        return when {
            settings.provider == AiProviderConfig.OFFLINE ->
                "No AI provider selected (Offline only). Choose a provider in Settings."
            settings.offlineOnly ->
                "Offline only is switched on. Turn it off in Settings to use the cloud provider."
            settings.provider == AiProviderConfig.OLLAMA ->
                "Ollama (local server) selected. No API key needed."
            !settings.hasApiKey ->
                "Provider ${AiProviderConfig.displayName(settings.provider)} selected, but no API key is saved. Add one in Settings."
            else ->
                "Provider ${AiProviderConfig.displayName(settings.provider)} configured " +
                    "(model: ${settings.model.ifBlank { defaultModel(settings.provider) }})."
        }
    }

    companion object {
        fun defaultBaseUrl(provider: String): String? = when (provider) {
            AiProviderConfig.OPENAI_COMPATIBLE -> "https://api.openai.com/v1/"
            AiProviderConfig.GEMINI -> "https://generativelanguage.googleapis.com/v1beta/openai/"
            AiProviderConfig.OLLAMA -> "http://10.0.2.2:11434/v1/"
            else -> null
        }

        fun defaultModel(provider: String): String = when (provider) {
            AiProviderConfig.OPENAI_COMPATIBLE -> "gpt-4o-mini"
            AiProviderConfig.GEMINI -> "gemini-2.0-flash"
            AiProviderConfig.OLLAMA -> "llama3.1"
            else -> ""
        }
    }
}
