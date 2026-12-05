package com.rakibul.realityai.data.ai

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * OpenAI-compatible chat-completions provider (OpenAI, Gemini's
 * OpenAI-compatible endpoint, Ollama's /v1, or any compatible server).
 * Built only from settings the user entered; never from a hard-coded key.
 * Field names below match the wire JSON exactly (Gson uses field names).
 */
class OpenAiCompatibleProvider(
    baseUrl: String,
    private val model: String,
    private val apiKey: String?,
    private val gson: Gson = Gson(),
) : AiProvider {

    override val displayName: String = "OpenAI-compatible"

    /** Base URL normalised for Retrofit (must end with "/"). */
    val normalizedBaseUrl: String = baseUrl.trim().trimEnd('/') + "/"

    private val service: OpenAiCompatibleService by lazy {
        val clientBuilder = OkHttpClient.Builder()
        if (!apiKey.isNullOrBlank()) {
            clientBuilder.addInterceptor(Interceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("Authorization", "Bearer $apiKey")
                    .build()
                chain.proceed(request)
            })
        }
        Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(clientBuilder.build())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(OpenAiCompatibleService::class.java)
    }

    /** Builds the exact request body that will be sent. Kept public for tests. */
    fun buildRequest(
        messages: List<ChatMessageData>,
        tools: List<AiToolDefinition>,
    ): ChatCompletionsRequest {
        val toolDtos = tools.map { tool ->
            val parameters = try {
                JsonParser.parseString(tool.parametersJson).asJsonObject
            } catch (_: Exception) {
                JsonObject()
            }
            ChatToolDto(
                function = ChatFunctionDto(
                    name = tool.name,
                    description = tool.description,
                    parameters = parameters,
                ),
            )
        }.ifEmpty { null }
        return ChatCompletionsRequest(
            model = model,
            messages = messages,
            tools = toolDtos,
            temperature = 0.2,
        )
    }

    override suspend fun chat(
        messages: List<ChatMessageData>,
        tools: List<AiToolDefinition>,
    ): AiChatResult {
        if (model.isBlank()) {
            return AiChatResult.Failure("No model is configured. Choose a model in Settings.")
        }
        return try {
            val response = service.chatCompletions(buildRequest(messages, tools))
            val error = response.error
            if (error != null) {
                return AiChatResult.Failure("Provider error: ${error.message ?: "unknown error"}")
            }
            val message = response.choices?.firstOrNull()?.message
                ?: return AiChatResult.Failure("Provider returned an empty reply.")
            val toolCalls = message.tool_calls.orEmpty().mapNotNull { call ->
                val function = call.function ?: return@mapNotNull null
                val name = function.name ?: return@mapNotNull null
                ToolCallRequest(name = name, argumentsJson = function.arguments ?: "{}")
            }
            AiChatResult.Success(
                text = message.content.orEmpty(),
                toolCalls = toolCalls,
            )
        } catch (e: HttpException) {
            AiChatResult.Failure("Provider error (HTTP ${e.code()}): ${e.message()}")
        } catch (e: IOException) {
            AiChatResult.Failure("Network error: could not reach the AI provider (${e.message}).")
        } catch (e: Exception) {
            AiChatResult.Failure("AI request failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }
}

interface OpenAiCompatibleService {
    @POST("chat/completions")
    suspend fun chatCompletions(@Body request: ChatCompletionsRequest): ChatCompletionsResponse
}

data class ChatCompletionsRequest(
    val model: String,
    val messages: List<ChatMessageData>,
    val tools: List<ChatToolDto>? = null,
    val temperature: Double = 0.2,
)

data class ChatToolDto(
    val type: String = "function",
    val function: ChatFunctionDto,
)

data class ChatFunctionDto(
    val name: String,
    val description: String,
    val parameters: JsonObject,
)

data class ChatCompletionsResponse(
    val choices: List<ChoiceDto>? = null,
    val error: ErrorDto? = null,
)

data class ChoiceDto(val message: MessageDto? = null)

data class MessageDto(
    val role: String? = null,
    val content: String? = null,
    val tool_calls: List<ToolCallDto>? = null,
)

data class ToolCallDto(val function: FunctionCallDto? = null)

data class FunctionCallDto(val name: String? = null, val arguments: String? = null)

data class ErrorDto(val message: String? = null)
