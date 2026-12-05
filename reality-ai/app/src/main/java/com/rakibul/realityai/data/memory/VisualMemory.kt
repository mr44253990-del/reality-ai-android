package com.rakibul.realityai.data.memory

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import org.json.JSONArray

/**
 * One saved visual memory: a camera scan, a gallery image analysis or a
 * scanned document. This is the vision feature's own table
 * ("visual_memories"); the scaffold's generic [com.rakibul.realityai.data.local.MemoryItem]
 * ("memory_items") is a separate store owned by the assistant/home features.
 *
 * HONESTY RULE: [timestamp] is when the object was *observed*. The app must
 * never present this as the object's current location — UI shows
 * "Last seen <relative time>" and nothing more. [latitude]/[longitude] are
 * the observation location (nullable; currently always null — no location
 * capture is wired yet).
 */
@Entity(tableName = "visual_memories")
data class VisualMemory(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    /** Absolute path of the image copy in app-internal storage, or null. */
    val imagePath: String?,
    /** ML Kit labels, stored as a JSON array string (see [VisualMemoryConverters]). */
    val labels: List<String> = emptyList(),
    val ocrText: String = "",
    /** Observation time, epoch millis. */
    val timestamp: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val userNote: String = "",
    /** 64-bin colour histogram, comma-separated floats (see VisualSimilarity). */
    val colorHistogram: String? = null,
    /** Where this memory came from: "scanner", "gallery", "document", "translator". */
    val source: String = "scanner",
    /** Best label confidence 0..1 at capture time, or -1 when not applicable. */
    val confidence: Float = -1f,
)

/** Room converters for [VisualMemory]. Labels are stored as a JSON array string. */
class VisualMemoryConverters {
    @TypeConverter
    fun labelsToString(labels: List<String>): String =
        JSONArray(labels).toString()

    @TypeConverter
    fun stringToLabels(value: String): List<String> {
        if (value.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(value)
            List(array.length()) { array.getString(it) }
        }.getOrDefault(emptyList())
    }
}
