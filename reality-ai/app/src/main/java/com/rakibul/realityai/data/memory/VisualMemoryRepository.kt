package com.rakibul.realityai.data.memory

import android.graphics.Bitmap
import android.net.Uri
import com.rakibul.realityai.data.vision.ColorAnalysis
import com.rakibul.realityai.data.vision.VisionAnalysisResult
import com.rakibul.realityai.data.vision.VisualSimilarity
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Visual-memory repository. Owns the save path for every analysed image:
 * the image is copied into internal storage, labels/OCR are stored with
 * it, and a colour histogram is stored for on-device similarity.
 */
@Singleton
class VisualMemoryRepository @Inject constructor(
    private val dao: VisualMemoryDao,
    private val imageStore: ImageStore,
) {
    fun observeAll(): Flow<List<VisualMemory>> = dao.observeAll()

    fun observeById(id: String): Flow<VisualMemory?> = dao.observeById(id)

    suspend fun getById(id: String): VisualMemory? = dao.getById(id)

    suspend fun count(): Int = dao.count()

    /** Keyword + label search. This is keyword matching, NOT vector search. */
    fun search(query: String): Flow<List<VisualMemory>> =
        if (query.isBlank()) observeAll() else dao.search(query.trim())

    /** Exact-label filter applied in memory over the keyword results. */
    fun searchWithLabel(query: String, label: String?): Flow<List<VisualMemory>> =
        search(query).map { items ->
            if (label.isNullOrBlank()) items
            else items.filter { item -> item.labels.any { it.equals(label, ignoreCase = true) } }
        }

    /**
     * Save an analysed bitmap as a memory. The bitmap is copied to internal
     * storage first; if that fails the memory is still saved without an image.
     * Returns the new memory id.
     */
    suspend fun saveAnalysis(
        bitmap: Bitmap?,
        result: VisionAnalysisResult,
        title: String? = null,
        description: String = "",
        source: String = "scanner",
    ): String {
        val id = UUID.randomUUID().toString()
        val imagePath = bitmap?.let { imageStore.storeBitmap(it) }
        val histogram = bitmap?.let {
            VisualSimilarity.encodeHistogram(ColorAnalysis.summarize(it).histogram)
        }
        val item = VisualMemory(
            id = id,
            title = title?.takeIf { it.isNotBlank() } ?: result.bestTitle,
            description = description,
            imagePath = imagePath,
            labels = result.labels.map { it.text },
            ocrText = result.ocrText,
            timestamp = result.analyzedAtMillis,
            colorHistogram = histogram,
            source = source,
            confidence = result.labels.firstOrNull()?.confidence ?: -1f,
        )
        dao.insert(item)
        return id
    }

    /** Save an existing image (gallery Uri) plus its analysis as a memory. */
    suspend fun saveFromUri(
        uri: Uri,
        result: VisionAnalysisResult,
        bitmapForHistogram: Bitmap?,
        title: String? = null,
        source: String = "gallery",
    ): String {
        val id = UUID.randomUUID().toString()
        val imagePath = imageStore.storeFromUri(uri)
        val histogram = bitmapForHistogram?.let {
            VisualSimilarity.encodeHistogram(ColorAnalysis.summarize(it).histogram)
        }
        val item = VisualMemory(
            id = id,
            title = title?.takeIf { it.isNotBlank() } ?: result.bestTitle,
            imagePath = imagePath,
            labels = result.labels.map { it.text },
            ocrText = result.ocrText,
            timestamp = result.analyzedAtMillis,
            colorHistogram = histogram,
            source = source,
            confidence = result.labels.firstOrNull()?.confidence ?: -1f,
        )
        dao.insert(item)
        return id
    }

    /** Save a scanned document (OCR text) as a memory/note. */
    suspend fun saveDocument(
        bitmap: Bitmap?,
        ocrText: String,
        title: String? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        val imagePath = bitmap?.let { imageStore.storeBitmap(it) }
        val derivedTitle = title?.takeIf { it.isNotBlank() }
            ?: ocrText.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(60)
            ?: "Scanned document"
        val item = VisualMemory(
            id = id,
            title = derivedTitle,
            imagePath = imagePath,
            ocrText = ocrText,
            timestamp = System.currentTimeMillis(),
            source = "document",
        )
        dao.insert(item)
        return id
    }

    suspend fun updateNote(id: String, note: String) {
        val item = dao.getById(id) ?: return
        dao.update(item.copy(userNote = note))
    }

    suspend fun updateTitle(id: String, title: String) {
        val item = dao.getById(id) ?: return
        dao.update(item.copy(title = title))
    }

    suspend fun delete(item: VisualMemory) {
        dao.delete(item)
        imageStore.delete(item.imagePath)
    }

    suspend fun deleteAll() {
        dao.deleteAll()
        imageStore.deleteAll()
    }

    /** Rank saved memories by label + colour similarity to [result]. */
    suspend fun mostSimilar(
        result: VisionAnalysisResult,
        histogram: FloatArray?,
        limit: Int = 5,
    ): List<Pair<VisualMemory, VisualSimilarity.SimilarityResult>> {
        val current = dao.observeAll().first()
        return current.map { item ->
            val score = VisualSimilarity.compare(
                labelsA = result.labels.map { it.text }.toSet(),
                labelsB = item.labels.toSet(),
                histogramA = histogram,
                histogramB = VisualSimilarity.decodeHistogram(item.colorHistogram),
            )
            item to score
        }.sortedByDescending { it.second.combined }.take(limit)
    }
}
