package com.rakibul.realityai.data.memory

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure export helpers for [VisualMemory] (unit-testable, no Android deps
 * beyond java.text). Export is a plain JSON / text summary of what was
 * observed — shared through a normal ACTION_SEND intent.
 */
object MemoryExport {

    fun toJson(item: VisualMemory): String {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("title", item.title)
        obj.put("description", item.description)
        obj.put("labels", JSONArray(item.labels))
        obj.put("ocrText", item.ocrText)
        obj.put("observedAt", iso8601(item.timestamp))
        obj.put("observedAtMillis", item.timestamp)
        if (item.latitude != null && item.longitude != null) {
            obj.put("latitude", item.latitude)
            obj.put("longitude", item.longitude)
        }
        obj.put("userNote", item.userNote)
        obj.put("source", item.source)
        return obj.toString(2)
    }

    fun toText(item: VisualMemory): String {
        val lines = mutableListOf<String>()
        lines += "Reality AI memory — ${item.title}"
        lines += "Observed: ${iso8601(item.timestamp)} (last seen, not current location)"
        if (item.labels.isNotEmpty()) lines += "Labels: ${item.labels.joinToString(", ")}"
        if (item.ocrText.isNotBlank()) lines += "Text seen:\n${item.ocrText}"
        if (item.description.isNotBlank()) lines += "Description: ${item.description}"
        if (item.userNote.isNotBlank()) lines += "Note: ${item.userNote}"
        return lines.joinToString("\n\n")
    }

    fun iso8601(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date(millis))
}
