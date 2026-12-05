package com.rakibul.realityai.data.spatial

import com.rakibul.realityai.data.local.SpatialAnchor
import com.rakibul.realityai.data.local.SpatialAnchorDao
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Persistence for placed AR anchors and hand-written room notes. */
@Singleton
class SpatialAnchorRepository @Inject constructor(
    private val dao: SpatialAnchorDao,
) {
    fun observeAll(): Flow<List<SpatialAnchor>> = dao.observeAll()

    suspend fun getAll(): List<SpatialAnchor> = dao.getAll()

    suspend fun count(): Int = dao.count()

    /**
     * Saves an anchor and returns its id. [isManualNote] marks hand-written
     * room notes, which carry no measured position (x/y/z are 0).
     */
    suspend fun save(
        label: String,
        x: Float = 0f,
        y: Float = 0f,
        z: Float = 0f,
        isManualNote: Boolean = false,
    ): String {
        val anchor = SpatialAnchor(
            id = UUID.randomUUID().toString(),
            label = label.trim().ifBlank { "Untitled anchor" },
            x = x,
            y = y,
            z = z,
            isManualNote = isManualNote,
            createdAt = System.currentTimeMillis(),
        )
        dao.insert(anchor)
        return anchor.id
    }

    suspend fun delete(id: String) = dao.deleteById(id)

    suspend fun deleteAll() = dao.deleteAll()
}
