package com.rakibul.realityai.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rakibul.realityai.data.memory.VisualMemory
import com.rakibul.realityai.data.memory.VisualMemoryConverters
import com.rakibul.realityai.data.memory.VisualMemoryDao
import kotlinx.coroutines.flow.Flow

/**
 * Room entities owned by the scaffold module. Feature subagents add
 * their own entities in separate files and register them here in the
 * [AppDatabase] entities list (bumping [AppDatabase] version with a
 * migration); they must not delete or rename these two entities.
 *
 * Spatial subagent addition (2026-12-05): [SpatialAnchor], [ChatMessage]
 * and [KnowledgeEdge] registered below as v3 with [MIGRATION_2_3],
 * wired into the database builder in AppModule.
 */

/** One saved visual memory: what the scanner saw, in the user's words. */
@Entity(tableName = "memory_items")
data class MemoryItem(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    /** e.g. "object", "place", "person", "text", "note". */
    val kind: String,
    /** Where it came from, e.g. "scanner", "assistant", "manual". */
    val source: String,
    /** Comma-separated tags; kept as one column to avoid a join table in v1. */
    val tags: String = "",
    /** Scanner confidence 0..1 at capture time, or -1 when not applicable. */
    val confidence: Float = -1f,
    val createdAt: Long,
    val updatedAt: Long,
)

/** One node of the knowledge graph: a thing the app has learned about. */
@Entity(tableName = "knowledge_nodes")
data class KnowledgeNode(
    @PrimaryKey val id: String,
    val label: String,
    /** e.g. "object", "place", "person", "concept". */
    val kind: String,
    val summary: String,
    /** Comma-separated ids of related [KnowledgeNode] rows. */
    val relatedIds: String = "",
    val createdAt: Long,
)

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MemoryItem>>

    @Query("SELECT * FROM memory_items WHERE id = :id")
    suspend fun getById(id: String): MemoryItem?

    @Query("SELECT * FROM memory_items WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%' ORDER BY createdAt DESC")
    fun search(query: String): Flow<List<MemoryItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: MemoryItem)

    @Update
    suspend fun update(item: MemoryItem)

    @Delete
    suspend fun delete(item: MemoryItem)

    @Query("SELECT COUNT(*) FROM memory_items")
    fun observeCount(): Flow<Int>
}

@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM knowledge_nodes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<KnowledgeNode>>

    @Query("SELECT * FROM knowledge_nodes WHERE id = :id")
    suspend fun getById(id: String): KnowledgeNode?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(node: KnowledgeNode)

    @Delete
    suspend fun delete(node: KnowledgeNode)
}

@Database(
    entities = [
        MemoryItem::class,
        KnowledgeNode::class,
        VisualMemory::class,
        SpatialAnchor::class,
        ChatMessage::class,
        KnowledgeEdge::class,
    ],
    version = 3,
    exportSchema = false,
)
@TypeConverters(VisualMemoryConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun knowledgeDao(): KnowledgeDao
    abstract fun visualMemoryDao(): VisualMemoryDao
    abstract fun spatialAnchorDao(): SpatialAnchorDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun knowledgeEdgeDao(): KnowledgeEdgeDao

    companion object {
        /**
         * v1 -> v2 (vision subagent, 2026-12-05): adds the `visual_memories`
         * table for the vision features. The scaffold's v1 tables are
         * untouched.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `visual_memories` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `imagePath` TEXT,
                        `labels` TEXT NOT NULL,
                        `ocrText` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `userNote` TEXT NOT NULL,
                        `colorHistogram` TEXT,
                        `source` TEXT NOT NULL,
                        `confidence` REAL NOT NULL,
                        PRIMARY KEY(`id`))""",
                )
            }
        }

        /**
         * v2 -> v3 (spatial subagent, 2026-12-05): adds the `spatial_anchors`,
         * `chat_messages` and `knowledge_edges` tables. No existing table
         * is touched.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `spatial_anchors` (
                        `id` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `x` REAL NOT NULL,
                        `y` REAL NOT NULL,
                        `z` REAL NOT NULL,
                        `isManualNote` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`))""",
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `chat_messages` (
                        `id` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `toolCallJson` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`))""",
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `knowledge_edges` (
                        `id` TEXT NOT NULL,
                        `fromNodeId` TEXT NOT NULL,
                        `toNodeId` TEXT NOT NULL,
                        `relation` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`))""",
                )
            }
        }
    }
}
