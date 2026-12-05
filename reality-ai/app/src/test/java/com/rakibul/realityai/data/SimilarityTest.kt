package com.rakibul.realityai.data

import com.rakibul.realityai.data.vision.ColorAnalysis
import com.rakibul.realityai.data.vision.VisualSimilarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimilarityTest {

    @Test
    fun `label similarity is 1 for identical sets`() {
        assertEquals(
            1f,
            VisualSimilarity.labelSimilarity(setOf("chair", "table"), setOf("table", "chair")),
            0.001f,
        )
    }

    @Test
    fun `label similarity is 0 for disjoint sets`() {
        assertEquals(
            0f,
            VisualSimilarity.labelSimilarity(setOf("chair"), setOf("car")),
            0.001f,
        )
    }

    @Test
    fun `label similarity is case-insensitive jaccard`() {
        // {chair, table} vs {chair, lamp} -> 1 / 3
        assertEquals(
            1f / 3f,
            VisualSimilarity.labelSimilarity(setOf("Chair", "table"), setOf("chair", "lamp")),
            0.001f,
        )
    }

    @Test
    fun `label similarity is 0 when either side is empty`() {
        assertEquals(0f, VisualSimilarity.labelSimilarity(emptySet(), setOf("chair")), 0.001f)
    }

    @Test
    fun `histogram cosine is 1 for identical histograms`() {
        val hist = floatArrayOf(0.5f, 0.25f, 0.25f) + FloatArray(61)
        assertEquals(1f, ColorAnalysis.histogramCosine(hist, hist), 0.001f)
    }

    @Test
    fun `histogram cosine is 0 for orthogonal histograms`() {
        val a = FloatArray(64).apply { this[0] = 1f }
        val b = FloatArray(64).apply { this[1] = 1f }
        assertEquals(0f, ColorAnalysis.histogramCosine(a, b), 0.001f)
    }

    @Test
    fun `combined score favours labels over colour`() {
        val result = VisualSimilarity.compare(
            labelsA = setOf("chair"),
            labelsB = setOf("chair"),
            histogramA = FloatArray(64).apply { this[0] = 1f },
            histogramB = FloatArray(64).apply { this[1] = 1f },
        )
        assertEquals(1f, result.labelScore!!, 0.001f)
        assertEquals(0f, result.colorScore!!, 0.001f)
        assertEquals(0.6f, result.combined, 0.001f)
    }

    @Test
    fun `combined score falls back to the available component`() {
        val labelsOnly = VisualSimilarity.compare(
            labelsA = setOf("chair"),
            labelsB = setOf("chair"),
            histogramA = null,
            histogramB = null,
        )
        assertEquals(1f, labelsOnly.combined, 0.001f)
        assertNull(labelsOnly.colorScore)

        val neither = VisualSimilarity.compare(
            labelsA = emptySet(),
            labelsB = emptySet(),
            histogramA = null,
            histogramB = null,
        )
        assertEquals(0f, neither.combined, 0.001f)
    }

    @Test
    fun `histogram encode-decode round-trips`() {
        val hist = FloatArray(64) { if (it == 3) 0.5f else 0.5f / 63f }
        val decoded = VisualSimilarity.decodeHistogram(VisualSimilarity.encodeHistogram(hist))
        assertTrue(decoded != null)
        decoded!!.forEachIndexed { i, value ->
            assertEquals(hist[i], value, 0.0001f)
        }
    }

    @Test
    fun `decode returns null for malformed input`() {
        assertNull(VisualSimilarity.decodeHistogram(null))
        assertNull(VisualSimilarity.decodeHistogram(""))
        assertNull(VisualSimilarity.decodeHistogram("not,a,histogram"))
        assertNull(VisualSimilarity.decodeHistogram("0.5,0.5")) // wrong size
    }

    @Test
    fun `label diff splits shared and unique labels`() {
        val diff = VisualSimilarity.labelDiff(
            setOf("chair", "table"),
            setOf("chair", "lamp"),
        )
        assertEquals(listOf("chair"), diff.inBoth)
        assertEquals(listOf("table"), diff.onlyInFirst)
        assertEquals(listOf("lamp"), diff.onlyInSecond)
    }
}
