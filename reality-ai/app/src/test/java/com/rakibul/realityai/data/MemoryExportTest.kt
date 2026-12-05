package com.rakibul.realityai.data

import com.rakibul.realityai.data.memory.MemoryExport
import com.rakibul.realityai.data.memory.VisualMemory
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Export is checked with plain string assertions, not org.json parsing:
 * org.json is an Android-framework stub on the JVM and throws in unit
 * tests. (On-device the export itself uses org.json and works.)
 */
class MemoryExportTest {

    private val item = VisualMemory(
        id = "mem-1",
        title = "Red chair",
        description = "Seen in the living room",
        imagePath = null,
        labels = listOf("chair", "furniture"),
        ocrText = "SALE 50%",
        timestamp = 1_767_000_000_000L,
        userNote = "Buy a matching one",
        source = "scanner",
        confidence = 0.92f,
    )

    @Test
    fun `json export contains the observed data`() {
        val json = MemoryExport.toJson(item)
        assertTrue(json.contains("\"title\": \"Red chair\""))
        assertTrue(json.contains("\"userNote\": \"Buy a matching one\""))
        assertTrue(json.contains("\"chair\""))
        assertTrue(json.contains("\"furniture\""))
        assertTrue(json.contains("1767000000000"))
        assertTrue(json.contains("\"observedAt\""))
    }

    @Test
    fun `text export says last seen, never current location`() {
        val text = MemoryExport.toText(item)
        assertTrue(text.contains("Last seen, not current location"))
        assertTrue(text.contains("Red chair"))
        assertTrue(text.contains("chair, furniture"))
        assertTrue(text.contains("SALE 50%"))
    }

    @Test
    fun `text export omits blank sections`() {
        val minimal = item.copy(labels = emptyList(), ocrText = "", userNote = "", description = "")
        val text = MemoryExport.toText(minimal)
        assertTrue(!text.contains("Labels:"))
        assertTrue(!text.contains("Text seen:"))
        assertTrue(text.contains("Red chair"))
    }
}
