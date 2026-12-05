package com.rakibul.realityai.domain.model

/**
 * User-configurable AI provider settings. No key is ever stored in this
 * model in plain text outside the encrypted store; [hasApiKey] only
 * records whether a key has been saved.
 */
data class AppSettings(
    val provider: String = AiProvider.OFFLINE,
    val model: String = "",
    val baseUrl: String = "",
    val hasApiKey: Boolean = false,
    val offlineOnly: Boolean = true,
    val onDeviceModelsEnabled: Boolean = true,
)

object AiProvider {
    const val OFFLINE = "offline"
    const val OPENAI_COMPATIBLE = "openai_compatible"
    const val GEMINI = "gemini"
    const val OLLAMA = "ollama"

    val all: List<String> = listOf(OFFLINE, OPENAI_COMPATIBLE, GEMINI, OLLAMA)

    fun displayName(provider: String): String = when (provider) {
        OFFLINE -> "Offline only"
        OPENAI_COMPATIBLE -> "OpenAI-compatible API"
        GEMINI -> "Google Gemini"
        OLLAMA -> "Ollama (local server)"
        else -> provider
    }

    /** Features that work with no key at all for each provider choice. */
    fun worksOffline(provider: String): Boolean = provider == OFFLINE || provider == OLLAMA
}
