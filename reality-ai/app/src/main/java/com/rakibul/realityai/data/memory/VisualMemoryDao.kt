package com.rakibul.realityai.data.memory

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VisualMemoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VisualMemory)

    @Update
    suspend fun update(item: VisualMemory)

    @Delete
    suspend fun delete(item: VisualMemory)

    @Query("SELECT * FROM visual_memories ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<VisualMemory>>

    @Query("SELECT * FROM visual_memories WHERE id = :id")
    fun observeById(id: String): Flow<VisualMemory?>

    @Query("SELECT * FROM visual_memories WHERE id = :id")
    suspend fun getById(id: String): VisualMemory?

    @Query("SELECT COUNT(*) FROM visual_memories")
    suspend fun count(): Int

    /**
     * Keyword search across title, description, OCR text, user note and the
     * stored label JSON. This is keyword/label matching — it is NOT vector
     * or semantic search, and the UI must not call it that.
     */
    @Query(
        """SELECT * FROM visual_memories WHERE
           title LIKE '%' || :query || '%' OR
           description LIKE '%' || :query || '%' OR
           ocrText LIKE '%' || :query || '%' OR
           userNote LIKE '%' || :query || '%' OR
           labels LIKE '%' || :query || '%'
           ORDER BY timestamp DESC""",
    )
    fun search(query: String): Flow<List<VisualMemory>>

    @Query("DELETE FROM visual_memories")
    suspend fun deleteAll()
}
