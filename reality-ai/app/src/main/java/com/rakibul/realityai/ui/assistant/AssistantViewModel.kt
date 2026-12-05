package com.rakibul.realityai.ui.assistant

import com.google.gson.Gson
import com.rakibul.realityai.data.ai.AiChatResult
import com.rakibul.realityai.data.ai.AiProviderFactory
import com.rakibul.realityai.data.ai.ChatMessageData
import com.rakibul.realityai.data.ai.LocalToolExecutor
import com.rakibul.realityai.data.ai.ToolCallRecord
import com.rakibul.realityai.data.ai.assistantToolDefinitions
import com.rakibul.realityai.data.knowledge.KnowledgeGraphRepository
import com.rakibul.realityai.data.local.ChatMessage
import com.rakibul.realityai.data.local.ChatMessageDao
import com.rakibul.realityai.data.local.SettingsStore
import com.rakibul.realityai.data.vision.ScannerContextStore
import com.rakibul.realityai.domain.model.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

/**
 * AI assistant. Provider-independent: the cloud answer comes only from
 * the configured provider, and when none is configured the assistant
 * says so clearly and still offers on-device help. Tool calls are
 * executed locally and stored as visible "tool" messages.
 */
@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val chatDao: ChatMessageDao,
    private val settingsStore: SettingsStore,
    private val providerFactory: AiProviderFactory,
    private val scannerContext: ScannerContextStore,
    private val tools: LocalToolExecutor,
    private val graph: KnowledgeGraphRepository,
) : ViewModel() {

    val messages: Flow<List<ChatMessage>> = chatDao.observeAll()
    val settings: Flow<AppSettings> = settingsStore.settings

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private val _providerStatus = MutableStateFlow("Checking provider…")
    val providerStatus: StateFlow<String> = _providerStatus.asStateFlow()

    private val gson = Gson()

    init {
        viewModelScope.launch {
            _providerStatus.value = providerFactory.describeStatus()
        }
        viewModelScope.launch {
            settingsStore.settings.collect {
                _providerStatus.value = providerFactory.describeStatus()
            }
        }
    }

    fun sendMessage(text: String, attachCameraContext: Boolean) {
        val clean = text.trim()
        if (clean.isBlank() || _sending.value) return
        viewModelScope.launch {
            _sending.value = true
            try {
                insert(ChatMessage(UUID.randomUUID().toString(), "user", clean, null, System.currentTimeMillis()))
                val provider = providerFactory.currentProvider()
                if (provider == null) {
                    insert(
                        ChatMessage(
                            id = UUID.randomUUID().toString(),
                            role = "assistant",
                            content = "No AI provider is configured yet, so I can't give a cloud answer. " +
                                providerFactory.describeStatus() +
                                " On-device help still works: open the Scanner to see the world, " +
                                "or use \"Search memory\" below to look through what is saved.",
                            toolCallJson = null,
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                    return@launch
                }
                val history = chatDao.getAll()
                    .filter { it.role != "tool" }
                    .takeLast(20)
                    .map { ChatMessageData(role = it.role, content = it.content) }
                val request = buildList {
                    add(
                        ChatMessageData(
                            role = "system",
                            content = "You are Reality AI, a helpful on-device-first assistant. " +
                                "Answer concisely. Only use the camera context and history given; " +
                                "say when you do not know something. " +
                                "Use the provided tools when the user asks to save, search, remind or export.",
                        ),
                    )
                    if (attachCameraContext) {
                        scannerContext.latest.value?.let { scan ->
                            add(
                                ChatMessageData(
                                    role = "system",
                                    content = "Camera context (latest scan): labels: " +
                                        scan.labels.joinToString(", ") { it.text } +
                                        "; text read: ${scan.ocrText.ifBlank { "(none)" }}.",
                                ),
                            )
                        }
                    }
                    addAll(history)
                }
                when (val result = provider.chat(request, assistantToolDefinitions())) {
                    is AiChatResult.Failure -> {
                        insert(
                            ChatMessage(
                                UUID.randomUUID().toString(), "assistant",
                                "I couldn't reach the AI provider: ${result.message}",
                                null, System.currentTimeMillis(),
                            ),
                        )
                    }
                    is AiChatResult.Success -> {
                        result.toolCalls.forEach { call ->
                            val record = tools.execute(call.name, call.argumentsJson)
                            insert(
                                ChatMessage(
                                    UUID.randomUUID().toString(), "tool", record.result,
                                    gson.toJson(record), System.currentTimeMillis(),
                                ),
                            )
                        }
                        val reply = when {
                            result.text.isNotBlank() -> result.text.trim()
                            result.toolCalls.isNotEmpty() -> "Done — I ran ${result.toolCalls.size} tool call(s); see the tool results above."
                            else -> "The provider returned an empty reply."
                        }
                        insert(
                            ChatMessage(UUID.randomUUID().toString(), "assistant", reply, null, System.currentTimeMillis()),
                        )
                    }
                }
            } finally {
                _sending.value = false
            }
        }
    }

    /** On-device help available with no provider: keyword search of saved memories. */
    fun searchMemoryNow(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val hits = graph.searchNodes(clean)
            val reply = if (hits.isEmpty()) {
                "No saved memories match \"$clean\"."
            } else {
                "Found ${hits.size} memor(ies) for \"$clean\":\n" +
                    hits.joinToString("\n") { "- ${it.label} (${it.kind}): ${it.summary}" }
            }
            insert(ChatMessage(UUID.randomUUID().toString(), "assistant", reply, null, System.currentTimeMillis()))
        }
    }

    fun clearHistory() {
        viewModelScope.launch { chatDao.deleteAll() }
    }

    fun parseToolRecord(message: ChatMessage): ToolCallRecord? {
        val json = message.toolCallJson ?: return null
        return try {
            gson.fromJson(json, ToolCallRecord::class.java)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun insert(message: ChatMessage) = chatDao.insert(message)
}
