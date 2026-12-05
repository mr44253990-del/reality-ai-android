package com.rakibul.realityai.data.knowledge

import com.rakibul.realityai.data.ai.AiProviderSource
import com.rakibul.realityai.data.ai.ChatMessageData
import com.rakibul.realityai.data.ai.AiChatResult
import com.rakibul.realityai.data.local.KnowledgeDao
import com.rakibul.realityai.data.local.KnowledgeEdge
import com.rakibul.realityai.data.local.KnowledgeEdgeDao
import com.rakibul.realityai.data.local.KnowledgeNode
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Knowledge graph: scaffold [KnowledgeNode] rows plus [KnowledgeEdge]
 * relations. AI-generated summaries are only produced when a provider is
 * configured; otherwise the caller gets an explicit "unavailable" message
 * — never a fabricated summary.
 */
@Singleton
class KnowledgeGraphRepository @Inject constructor(
    private val knowledgeDao: KnowledgeDao,
    private val edgeDao: KnowledgeEdgeDao,
    private val providerSource: AiProviderSource,
) {
    companion object {
        val RELATIONS: Set<String> = setOf("IS_A", "PART_OF", "FOUND_WITH")
    }

    fun observeNodes(): Flow<List<KnowledgeNode>> = knowledgeDao.observeAll()

    fun observeEdges(): Flow<List<KnowledgeEdge>> = edgeDao.observeAll()

    suspend fun getAllNodes(): List<KnowledgeNode> = knowledgeDao.observeAll().first()

    suspend fun getAllEdges(): List<KnowledgeEdge> = edgeDao.observeAll().first()

    suspend fun addNode(label: String, kind: String, summary: String = ""): KnowledgeNode {
        val node = KnowledgeNode(
            id = UUID.randomUUID().toString(),
            label = label.trim().ifBlank { "Untitled" },
            kind = kind.trim().ifBlank { "concept" },
            summary = summary.trim(),
            createdAt = System.currentTimeMillis(),
        )
        knowledgeDao.insert(node)
        return node
    }

    /**
     * Adds a relation. Returns false (and writes nothing) when the relation
     * is not one of [RELATIONS] or either node does not exist.
     */
    suspend fun addEdge(fromNodeId: String, toNodeId: String, relation: String): Boolean {
        if (relation !in RELATIONS) return false
        if (knowledgeDao.getById(fromNodeId) == null) return false
        if (knowledgeDao.getById(toNodeId) == null) return false
        edgeDao.insert(
            KnowledgeEdge(
                id = UUID.randomUUID().toString(),
                fromNodeId = fromNodeId,
                toNodeId = toNodeId,
                relation = relation,
                createdAt = System.currentTimeMillis(),
            ),
        )
        return true
    }

    suspend fun deleteNode(node: KnowledgeNode) {
        edgeDao.deleteForNode(node.id)
        knowledgeDao.delete(node)
    }

    suspend fun deleteEdge(edge: KnowledgeEdge) = edgeDao.delete(edge)

    /** Keyword search over labels and summaries. This is keyword matching, not vector search. */
    suspend fun searchNodes(query: String): List<KnowledgeNode> {
        val needle = query.trim()
        if (needle.isBlank()) return getAllNodes()
        return getAllNodes().filter {
            it.label.contains(needle, ignoreCase = true) ||
                it.summary.contains(needle, ignoreCase = true)
        }
    }

    /** Saves a free-text note as a memory node. Returns the node id. */
    suspend fun saveMemoryNode(text: String): String {
        val node = addNode(
            label = text.trim().take(80),
            kind = "memory",
            summary = text.trim(),
        )
        return node.id
    }

    /**
     * One-paragraph AI summary of a node, or an honest "unavailable" message
     * when no provider is configured. The node summary is stored back only
     * when the AI actually produced one.
     */
    suspend fun generateSummary(node: KnowledgeNode): String {
        val provider = providerSource.currentProvider()
            ?: return "Summary unavailable — no AI provider configured. " +
                "Choose a provider in Settings to enable AI summaries."
        val result = provider.chat(
            listOf(
                ChatMessageData(
                    role = "system",
                    content = "Summarize the following item in one short paragraph. " +
                        "Only use the information given; do not invent details.",
                ),
                ChatMessageData(
                    role = "user",
                    content = "Label: ${node.label}\nKind: ${node.kind}\nNotes: ${node.summary}",
                ),
            ),
        )
        return when (result) {
            is AiChatResult.Success -> {
                val text = result.text.trim()
                if (text.isBlank()) {
                    "Summary unavailable — the provider returned an empty reply."
                } else {
                    knowledgeDao.insert(node.copy(summary = text))
                    text
                }
            }
            is AiChatResult.Failure -> "Summary failed: ${result.message}"
        }
    }
}
