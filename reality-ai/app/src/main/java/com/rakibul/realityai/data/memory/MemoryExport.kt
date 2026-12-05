package com.rakibul.realityai.data.memory

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure export helpers for [VisualMemory] (unit-testable, no Android deps
 * beyond java.text). Export is a plain JSON / text summary of what was
 * observed — shared through a normal ACTION_SEND intent.
 *
 * JSON is built by hand on purpose: org.json.JSONObject is an Android
 * framework stub on the JVM and throws "Method put in org.json.JSONObject
 * not mocked" in unit tests (CI run 47489034132). The hand-built output
 * keeps the same `"key": value` shape and 2-space indent.
 */
object MemoryExport {

    fun toJson(item: VisualMemory): String {
        val entries = mutableListOf<String>()
        entries += "\"id\": ${jsonString(item.id)}"
        entries += "\"title\": ${jsonString(item.title)}"
        entries += "\"description\": ${jsonString(item.description)}"
        val labels = item.labels.joinToString(",\n    ") { jsonString(it) }
        entries += "\"labels\": [\n    $labels\n  ]"
        entries += "\"ocrText\": ${jsonString(item.ocrText)}"
        entries += "\"observedAt\": ${jsonString(iso8601(item.timestamp))}"
        entries += "\"observedAtMillis\": ${item.timestamp}"
        if (item.latitude != null && item.longitude != null) {
            entries += "\"latitude\": ${item.latitude}"
            entries += "\"longitude\": ${item.longitude}"
        }
        entries += "\"userNote\": ${jsonString(item.userNote)}"
        entries += "\"source\": ${jsonString(item.source)}"
        return "{\n  " + entries.joinToString(",\n  ") + "\n}"
    }

    /** Minimal JSON string escaping (quotes, backslashes, control chars). */
    private fun jsonString(value: String): String {
        val sb = StringBuilder("\"")
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch < ' ') sb.append("\\u%04x".format(ch.code)) else sb.append(ch)
            }
        }
        return sb.append("\"").toString()
    }

    fun toText(item: VisualMemory): String {
        val lines = mutableListOf<String>()
        lines += "Reality AI memory — ${item.title}"
        lines += "Observed: ${iso8601(item.timestamp)} (Last seen, not current location)"
        if (item.labels.isNotEmpty()) lines += "Labels: ${item.labels.joinToString(", ")}"
        if (item.ocrText.isNotBlank()) lines += "Text seen:\n${item.ocrText}"
        if (item.description.isNotBlank()) lines += "Description: ${item.description}"
        if (item.userNote.isNotBlank()) lines += "Note: ${item.userNote}"
        return lines.joinToString("\n\n")
    }

    fun iso8601(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date(millis))
}
