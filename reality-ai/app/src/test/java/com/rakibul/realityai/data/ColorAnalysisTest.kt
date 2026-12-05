package com.rakibul.realityai.data

import com.rakibul.realityai.data.vision.ColorAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-pixel tests: [ColorAnalysis] works on IntArrays so the math is
 * verifiable on the JVM without Android Bitmaps. Pixels are built with
 * manual ARGB bit math (android.graphics.Color is a stub on the JVM).
 */
class ColorAnalysisTest {

    private fun argb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `histogram is normalised to sum 1`() {
        val pixels = IntArray(100) { argb(200, 30, 30) }
        val hist = ColorAnalysis.histogram(pixels)
        assertEquals(ColorAnalysis.HISTOGRAM_SIZE, hist.size)
        assertEquals(1f, hist.sum(), 0.001f)
    }

    @Test
    fun `solid red pixels land in the red bin`() {
        val pixels = IntArray(64) { argb(255, 0, 0) }
        val summary = ColorAnalysis.summarizePixels(pixels)
        assertEquals(1, summary.dominantColors.size)
        val dominant = summary.dominantColors.first()
        assertEquals(1f, dominant.share, 0.001f)
        // Bin centre for pure red is (224, 32, 32) -> hex E02020.
        assertEquals("#E02020", dominant.hex)
    }

    @Test
    fun `brightness tracks luminance`() {
        val white = ColorAnalysis.summarizePixels(IntArray(16) { argb(255, 255, 255) })
        val black = ColorAnalysis.summarizePixels(IntArray(16) { argb(0, 0, 0) })
        assertEquals(1f, white.brightness, 0.01f)
        assertEquals(0f, black.brightness, 0.01f)
        assertTrue(white.isMostlyDark.not())
        assertTrue(black.isMostlyDark)
    }

    @Test
    fun `empty pixels give an empty summary`() {
        val summary = ColorAnalysis.summarizePixels(IntArray(0))
        assertEquals(0f, summary.brightness, 0.001f)
        assertTrue(summary.dominantColors.isEmpty())
        assertEquals(0f, summary.histogram.sum(), 0.001f)
    }

    @Test
    fun `mixed pixels produce proportional shares`() {
        val pixels = IntArray(100) { i ->
            if (i < 75) argb(255, 0, 0) else argb(0, 0, 255)
        }
        val summary = ColorAnalysis.summarizePixels(pixels)
        val shares = summary.dominantColors.associateBy { it.hex }
        assertEquals(0.75f, shares["#E02020"]?.share ?: -1f, 0.01f)
        assertEquals(0.25f, shares["#2020E0"]?.share ?: -1f, 0.01f)
    }
}
