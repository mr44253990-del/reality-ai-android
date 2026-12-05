package com.rakibul.realityai.data.ai

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.rakibul.realityai.data.knowledge.KnowledgeGraphRepository
import com.rakibul.realityai.data.spatial.SpatialAnchorRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONObject

/**
 * One local tool call, as shown to the user in the assistant chat.
 * Tools only do approved on-device work: saving/searching memory,
 * scheduling a reminder, exporting a report. Nothing here deletes data
 * or touches the network, and there is no destructive tool at all.
 */
data class ToolCallRecord(
    val id: String,
    val name: String,
    val argumentsJson: String,
    val result: String,
    val success: Boolean,
    val createdAt: Long,
)

/** The tools the assistant may offer to the model. Keep in sync with [LocalToolExecutor]. */
fun assistantToolDefinitions(): List<AiToolDefinition> = listOf(
    AiToolDefinition(
        name = "saveMemory",
        description = "Save a short note to the on-device knowledge graph as a memory.",
        parametersJson = """{"type":"object","properties":{"text":{"type":"string"}},"required":["text"]}""",
    ),
    AiToolDefinition(
        name = "searchMemory",
        description = "Search saved memories and knowledge-graph nodes by keyword.",
        parametersJson = """{"type":"object","properties":{"query":{"type":"string"}},"required":["query"]}""",
    ),
    AiToolDefinition(
        name = "createReminder",
        description = "Schedule an on-device reminder notification after a number of minutes.",
        parametersJson = """{"type":"object","properties":{"text":{"type":"string"},"delayMinutes":{"type":"integer"}},"required":["text"]}""",
    ),
    AiToolDefinition(
        name = "exportReport",
        description = "Write a text report of saved anchors, memories and knowledge nodes to a file on-device.",
        parametersJson = """{"type":"object","properties":{}}""",
    ),
)

@Singleton
class LocalToolExecutor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val knowledgeGraph: KnowledgeGraphRepository,
    private val anchors: SpatialAnchorRepository,
) {
    suspend fun execute(name: String, argumentsJson: String): ToolCallRecord {
        val args = try {
            JSONObject(argumentsJson)
        } catch (_: Exception) {
            JSONObject()
        }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        return try {
            val result = when (name) {
                "saveMemory" -> {
                    val text = args.optString("text", "").trim()
                    if (text.isBlank()) throw IllegalArgumentException("saveMemory needs a text.")
                    val nodeId = knowledgeGraph.saveMemoryNode(text)
                    "Saved as memory (id $nodeId)."
                }
                "searchMemory" -> {
                    val query = args.optString("query", "").trim()
                    if (query.isBlank()) throw IllegalArgumentException("searchMemory needs a query.")
                    val hits = knowledgeGraph.searchNodes(query)
                    if (hits.isEmpty()) "No saved memories match \"$query\"."
                    else hits.joinToString("\n") { "- ${it.label} (${it.kind}): ${it.summary}" }
                }
                "createReminder" -> {
                    val text = args.optString("text", "").trim()
                    val delayMinutes = args.optLong("delayMinutes", 60).coerceIn(1, 60 * 24 * 7)
                    if (text.isBlank()) throw IllegalArgumentException("createReminder needs a text.")
                    val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                        .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                        .setInputData(workDataOf(ReminderWorker.KEY_TEXT to text))
                        .build()
                    WorkManager.getInstance(context).enqueue(request)
                    "Reminder set for $delayMinutes minute(s) from now: \"$text\"."
                }
                "exportReport" -> {
                    val file = exportReportFile()
                    "Report written to ${file.absolutePath}."
                }
                else -> throw IllegalArgumentException("Unknown tool: $name")
            }
            ToolCallRecord(id, name, argumentsJson, result, true, now)
        } catch (e: Exception) {
            ToolCallRecord(
                id = id,
                name = name,
                argumentsJson = argumentsJson,
                result = "Tool failed: ${e.message ?: e.javaClass.simpleName}",
                success = false,
                createdAt = now,
            )
        }
    }

    private suspend fun exportReportFile(): File {
        val nodes = knowledgeGraph.getAllNodes()
        val edges = knowledgeGraph.getAllEdges()
        val anchorList = anchors.getAll()
        val report = buildString {
            appendLine("Reality AI report — ${java.util.Date()}")
            appendLine()
            appendLine("Knowledge nodes (${nodes.size}):")
            nodes.forEach { appendLine("- ${it.label} [${it.kind}] ${it.summary}") }
            appendLine()
            appendLine("Knowledge edges (${edges.size}):")
            edges.forEach { appendLine("- ${it.fromNodeId} --${it.relation}--> ${it.toNodeId}") }
            appendLine()
            appendLine("Spatial anchors (${anchorList.size}):")
            anchorList.forEach {
                val position = if (it.isManualNote) "manual note, no measured position"
                else "position (${it.x}, ${it.y}, ${it.z}) m"
                appendLine("- ${it.label}: $position")
            }
        }
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(dir, "reality-ai-report-${System.currentTimeMillis()}.txt")
        file.writeText(report)
        return file
    }
}

/** Posts the reminder notification. Runs even if the app is in the background. */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val text = inputData.getString(KEY_TEXT) ?: return Result.failure()
        val notificationManager =
            applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        notificationManager.createNotificationChannel(channel)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Reality AI reminder")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(text.hashCode(), notification)
        return Result.success()
    }

    companion object {
        const val KEY_TEXT = "text"
        const val CHANNEL_ID = "reality_ai_reminders"
    }
}
