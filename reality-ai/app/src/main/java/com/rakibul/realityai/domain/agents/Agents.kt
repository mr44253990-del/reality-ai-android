package com.rakibul.realityai.domain.agents

import com.rakibul.realityai.data.ai.AiChatResult
import com.rakibul.realityai.data.ai.AiProviderSource
import com.rakibul.realityai.data.ai.ChatMessageData
import com.rakibul.realityai.data.ai.LocalToolExecutor
import com.rakibul.realityai.data.knowledge.KnowledgeGraphRepository
import com.rakibul.realityai.data.local.ChatMessageDao
import com.rakibul.realityai.data.local.KnowledgeDao
import com.rakibul.realityai.data.local.SettingsStore
import com.rakibul.realityai.data.local.SpatialAnchorDao
import com.rakibul.realityai.data.spatial.SpatialAnchorRepository
import com.rakibul.realityai.data.vision.ScannerContextStore
import com.rakibul.realityai.data.vision.VisionAnalysisResult
import com.rakibul.realityai.domain.spatial.Vec3
import com.rakibul.realityai.domain.spatial.distanceBetween
import com.rakibul.realityai.domain.spatial.formatDistance
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** The eight orchestrated agent modules. */
enum class AgentRole {
    VISION,
    SPATIAL,
    RESEARCH,
    DIAGNOSTIC,
    TRANSLATION,
    MEMORY,
    REASONING,
    AUTOMATION,
}

data class AgentInput(
    val task: String,
    val context: Map<String, String> = emptyMap(),
    val cameraContext: VisionAnalysisResult? = null,
)

data class AgentOutput(
    val summary: String,
    val details: String = "",
    val data: Map<String, String> = emptyMap(),
)

enum class AgentStatus {
    PENDING,
    RUNNING,
    SUCCEEDED,
    FAILED,
    SKIPPED,
    TIMEOUT,
}

data class AgentRunResult(
    val role: AgentRole,
    val status: AgentStatus,
    val output: AgentOutput?,
    val error: String?,
    val durationMs: Long,
)

/** One agent module: a fixed role, declared tool permissions, typed I/O. */
interface Agent {
    val role: AgentRole
    val description: String
    /** Local tool names this agent may use (empty = no tools). */
    val allowedTools: Set<String>
    suspend fun run(input: AgentInput): AgentOutput
}

/** Reports what the camera most recently saw. Never invents a scan. */
class VisionAgent @Inject constructor(
    private val scannerContext: ScannerContextStore,
) : Agent {
    override val role = AgentRole.VISION
    override val description = "Reports the latest scanner result (labels, objects, OCR)."
    override val allowedTools: Set<String> = emptySet()

    override suspend fun run(input: AgentInput): AgentOutput {
        val result = input.cameraContext ?: scannerContext.latest.value
            ?: return AgentOutput(
                summary = "No camera context yet.",
                details = "Open the Scanner and point the camera at something first — " +
                    "there is no scan to report on.",
            )
        val labels = result.labels.joinToString(", ") { "${it.text} (${(it.confidence * 100).toInt()}%)" }
        return AgentOutput(
            summary = "Camera sees: ${result.bestTitle}",
            details = buildString {
                if (labels.isNotEmpty()) appendLine("Labels: $labels")
                if (result.objects.isNotEmpty()) {
                    appendLine("Objects: ${result.objects.joinToString(", ") { it.label ?: "object" }}")
                }
                if (result.ocrText.isNotBlank()) appendLine("Text read: ${result.ocrText}")
                if (result.errors.isNotEmpty()) appendLine("Detector warnings: ${result.errors.joinToString("; ")}")
            }.trim(),
            data = mapOf("bestTitle" to result.bestTitle),
        )
    }
}

/** Reports saved spatial anchors and measures between them (real AR poses). */
class SpatialAgent @Inject constructor(
    private val anchors: SpatialAnchorRepository,
) : Agent {
    override val role = AgentRole.SPATIAL
    override val description = "Lists saved anchors and measures real distances between them."
    override val allowedTools: Set<String> = emptySet()

    override suspend fun run(input: AgentInput): AgentOutput {
        val all = anchors.getAll()
        if (all.isEmpty()) {
            return AgentOutput(
                summary = "No spatial anchors saved yet.",
                details = "Place anchors in the Spatial screen (AR) or save a room note there.",
            )
        }
        val measured = all.filter { !it.isManualNote }
        val details = buildString {
            appendLine("Saved anchors (${all.size}):")
            all.take(10).forEach {
                appendLine("- ${it.label}" + if (it.isManualNote) " (manual note)" else " at (${it.x}, ${it.y}, ${it.z}) m")
            }
            if (input.context["measure"] == "true" && measured.size >= 2) {
                val a = measured[0]
                val b = measured[1]
                val distance = distanceBetween(Vec3(a.x, a.y, a.z), Vec3(b.x, b.y, b.z))
                appendLine("Distance between \"${a.label}\" and \"${b.label}\": ${formatDistance(distance)}.")
            }
        }.trim()
        return AgentOutput(
            summary = "${all.size} anchor(s) saved (${measured.size} with measured positions).",
            details = details,
        )
    }
}

/** Answers with the configured cloud provider; reports honestly when there is none. */
class ResearchAgent @Inject constructor(
    private val providerSource: AiProviderSource,
) : Agent {
    override val role = AgentRole.RESEARCH
    override val description = "Researches a question with the configured AI provider."
    override val allowedTools: Set<String> = emptySet()

    override suspend fun run(input: AgentInput): AgentOutput {
        val provider = providerSource.currentProvider()
            ?: return AgentOutput(
                summary = "Research unavailable — no AI provider configured.",
                details = "Choose a provider and save an API key in Settings to enable research. " +
                    "Nothing was looked up.",
            )
        val result = provider.chat(
            listOf(
                ChatMessageData("system", "You are a careful research assistant. Answer concisely and say when you are unsure."),
                ChatMessageData("user", input.task),
            ),
        )
        return when (result) {
            is AiChatResult.Success -> AgentOutput(
                summary = result.text.trim().take(300),
                details = result.text.trim(),
            )
            is AiChatResult.Failure -> AgentOutput(
                summary = "Research failed.",
                details = result.message,
            )
        }
    }
}

/** Checks on-device state: provider, counts of stored data. No fake health scores. */
class DiagnosticAgent @Inject constructor(
    private val settingsStore: SettingsStore,
    private val knowledgeDao: KnowledgeDao,
    private val anchorDao: SpatialAnchorDao,
    private val chatDao: ChatMessageDao,
) : Agent {
    override val role = AgentRole.DIAGNOSTIC
    override val description = "Reports provider status and on-device data counts."
    override val allowedTools: Set<String> = emptySet()

    override suspend fun run(input: AgentInput): AgentOutput {
        val settings = settingsStore.settings.first()
        val provider = if (settings.provider == "offline" || settings.offlineOnly) {
            "No cloud provider (offline mode)"
        } else if (settings.hasApiKey) {
            "Provider ${settings.provider} configured"
        } else {
            "Provider ${settings.provider} selected, API key missing"
        }
        val nodes = knowledgeDao.observeAll().first().size
        val anchors = anchorDao.count()
        val messages = chatDao.count()
        return AgentOutput(
            summary = "Diagnostics complete: $nodes knowledge node(s), $anchors anchor(s), $messages chat message(s).",
            details = listOf(provider, "Knowledge nodes: $nodes", "Spatial anchors: $anchors", "Chat messages: $messages")
                .joinToString("\n"),
        )
    }
}

/** Translates text with the configured provider; on-device ML Kit translation is not wired here. */
class TranslationAgent @Inject constructor(
    private val providerSource: AiProviderSource,
) : Agent {
    override val role = AgentRole.TRANSLATION
    override val description = "Translates text with the configured AI provider."
    override val allowedTools: Set<String> = emptySet()

    override suspend fun run(input: AgentInput): AgentOutput {
        val text = input.context["text"] ?: input.task
        val targetLang = input.context["targetLang"] ?: "Bengali"
        val provider = providerSource.currentProvider()
            ?: return AgentOutput(
                summary = "Translation unavailable — no AI provider configured.",
                details = "Choose a provider in Settings to enable translation.",
            )
        val result = provider.chat(
            listOf(
                ChatMessageData("system", "Translate the following text to $targetLang. Return only the translation."),
                ChatMessageData("user", text),
            ),
        )
        return when (result) {
            is AiChatResult.Success -> AgentOutput(
                summary = result.text.trim(),
                details = "Translated to $targetLang.",
            )
            is AiChatResult.Failure -> AgentOutput(
                summary = "Translation failed.",
                details = result.message,
            )
        }
    }
}

/** Saves and searches on-device memories (knowledge graph). */
class MemoryAgent @Inject constructor(
    private val graph: KnowledgeGraphRepository,
) : Agent {
    override val role = AgentRole.MEMORY
    override val description = "Saves and searches on-device memories."
    override val allowedTools: Set<String> = setOf("saveMemory", "searchMemory")

    override suspend fun run(input: AgentInput): AgentOutput {
        return when (input.context["action"]) {
            "save" -> {
                val text = input.context["text"] ?: input.task
                val id = graph.saveMemoryNode(text)
                AgentOutput(summary = "Memory saved.", details = "Saved as knowledge node $id.")
            }
            else -> {
                val query = input.context["query"] ?: input.task
                val hits = graph.searchNodes(query)
                if (hits.isEmpty()) {
                    AgentOutput(summary = "No memories match \"$query\".", details = "")
                } else {
                    AgentOutput(
                        summary = "${hits.size} memor(ies) match \"$query\".",
                        details = hits.joinToString("\n") { "- ${it.label} (${it.kind}): ${it.summary}" },
                    )
                }
            }
        }
    }
}

/** Breaks a task into steps using only local rules. Labelled as a local plan, not AI reasoning. */
class ReasoningAgent @Inject constructor() : Agent {
    override val role = AgentRole.REASONING
    override val description = "Breaks a task into steps with local rules (no cloud model)."
    override val allowedTools: Set<String> = emptySet()

    override suspend fun run(input: AgentInput): AgentOutput {
        val task = input.task.trim()
        val steps = listOf(
            "Understand the request: $task",
            "Check on-device context (latest scan, saved anchors, memories).",
            "Run the relevant agent(s) for the request.",
            "Summarize what was actually found — and say what is still missing.",
        )
        return AgentOutput(
            summary = "[Local plan — no cloud model used] ${steps.size} steps for: $task",
            details = steps.mapIndexed { index, step -> "${index + 1}. $step" }.joinToString("\n"),
        )
    }
}

/**
 * Executes only approved local actions. There is no destructive tool in
 * the approved set, and anything outside it is refused with an explanation.
 * Scheduling a reminder needs explicit confirmation
 * (context["confirmed"] == "true").
 */
class AutomationAgent @Inject constructor(
    private val tools: LocalToolExecutor,
) : Agent {
    override val role = AgentRole.AUTOMATION
    override val description = "Runs approved local actions: save/search memory, reminders, reports."
    override val allowedTools: Set<String> = setOf("saveMemory", "searchMemory", "createReminder", "exportReport")

    override suspend fun run(input: AgentInput): AgentOutput {
        val action = input.context["action"] ?: return AgentOutput(
            summary = "No action specified.",
            details = "Automation only runs approved local actions: ${allowedTools.joinToString(", ")}.",
        )
        if (action !in allowedTools) {
            return AgentOutput(
                summary = "Action \"$action\" is not approved.",
                details = "Automation only runs approved local actions: ${allowedTools.joinToString(", ")}. " +
                    "Nothing was executed.",
            )
        }
        if (action == "createReminder" && input.context["confirmed"] != "true") {
            return AgentOutput(
                summary = "Confirmation needed before scheduling the reminder.",
                details = "Tick the confirmation box in the Agents screen and run again. Nothing was scheduled.",
            )
        }
        val arguments = input.context["argumentsJson"] ?: "{}"
        val record = tools.execute(action, arguments)
        return if (record.success) {
            AgentOutput(summary = "Done: ${record.result}", details = record.result)
        } else {
            AgentOutput(summary = "Automation failed.", details = record.result)
        }
    }
}
