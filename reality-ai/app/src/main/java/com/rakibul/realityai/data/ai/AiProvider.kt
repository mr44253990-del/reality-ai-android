package com.rakibul.realityai.data.ai

/**
 * Provider-independent AI interface. Every cloud call in the app goes
 * through this; on-device code never talks to a vendor SDK directly, and
 * no API key is ever hard-coded — the key comes from the encrypted
 * SettingsStore via [AiProviderFactory].
 */
interface AiProvider {
    val displayName: String

    /**
     * Sends a chat conversation. [tools] lists the local tools the model may
     * ask to call; the model may return [AiChatResult.Success.toolCalls]
     * instead of (or as well as) text. Callers must execute those tools
     * themselves and show the calls to the user.
     */
    suspend fun chat(
        messages: List<ChatMessageData>,
        tools: List<AiToolDefinition> = emptyList(),
    ): AiChatResult
}

/** One chat turn. Roles: "system", "user", "assistant". */
data class ChatMessageData(val role: String, val content: String)

/** A local tool the model may request. [parametersJson] is a JSON Schema object. */
data class AiToolDefinition(
    val name: String,
    val description: String,
    val parametersJson: String,
)

/** One tool call requested by the model. */
data class ToolCallRequest(val name: String, val argumentsJson: String)

sealed interface AiChatResult {
    data class Success(
        val text: String,
        val toolCalls: List<ToolCallRequest> = emptyList(),
    ) : AiChatResult

    data class Failure(val message: String) : AiChatResult
}

/** Source of the currently configured provider, or null when none is usable. */
interface AiProviderSource {
    /** Returns a provider, or null when no provider is configured / usable. */
    suspend fun currentProvider(): AiProvider?

    /** True when a provider is configured and ready to answer. */
    suspend fun isConfigured(): Boolean
}
