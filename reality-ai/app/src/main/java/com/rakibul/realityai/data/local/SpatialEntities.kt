package com.rakibul.realityai.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Spatial / assistant / knowledge-graph entities.
 * Owned by the spatial subagent (2026-12-05). Registered in [AppDatabase].
 */

/**
 * One anchor placed in the real world (AR) or saved by hand (non-AR fallback).
 * Position is in ARCore world coordinates in metres, relative to the AR
 * session origin. Manual room notes have [isManualNote] = true and a
 * position of (0, 0, 0) — they carry no measured position, and the UI says so.
 */
@Entity(tableName = "spatial_anchors")
data class SpatialAnchor(
    @PrimaryKey val id: String,
    val label: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val isManualNote: Boolean = false,
    val createdAt: Long,
)

@Dao
interface SpatialAnchorDao {
    @Query("SELECT * FROM spatial_anchors ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SpatialAnchor>>

    @Query("SELECT * FROM spatial_anchors ORDER BY createdAt DESC")
    suspend fun getAll(): List<SpatialAnchor>

    @Query("SELECT COUNT(*) FROM spatial_anchors")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(anchor: SpatialAnchor)

    @Query("DELETE FROM spatial_anchors WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM spatial_anchors")
    suspend fun deleteAll()
}

/** One chat turn with the AI assistant. */
@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey val id: String,
    /** "user", "assistant", "system" or "tool". */
    val role: String,
    val content: String,
    /** JSON of the [com.rakibul.realityai.data.ai.ToolCallRecord], if this row is one. */
    val toolCallJson: String? = null,
    val createdAt: Long,
)

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<ChatMessage>>

    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC")
    suspend fun getAll(): List<ChatMessage>

    @Query("SELECT COUNT(*) FROM chat_messages")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessage)

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAll()
}

/**
 * One directed relation between two [KnowledgeNode] rows.
 * [relation] is one of "IS_A", "PART_OF" or "FOUND_WITH" (validated in
 * [com.rakibul.realityai.data.knowledge.KnowledgeGraphRepository]).
 */
@Entity(tableName = "knowledge_edges")
data class KnowledgeEdge(
    @PrimaryKey val id: String,
    val fromNodeId: String,
    val toNodeId: String,
    val relation: String,
    val createdAt: Long,
)

@Dao
interface KnowledgeEdgeDao {
    @Query("SELECT * FROM knowledge_edges ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<KnowledgeEdge>>

    @Query("SELECT * FROM knowledge_edges ORDER BY createdAt DESC")
    suspend fun getAll(): List<KnowledgeEdge>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(edge: KnowledgeEdge)

    @Delete
    suspend fun delete(edge: KnowledgeEdge)

    @Query("DELETE FROM knowledge_edges WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM knowledge_edges WHERE fromNodeId = :nodeId OR toNodeId = :nodeId")
    suspend fun deleteForNode(nodeId: String)
}
