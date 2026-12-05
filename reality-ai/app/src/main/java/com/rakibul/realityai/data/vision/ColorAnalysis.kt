package com.rakibul.realityai.data.vision

import android.graphics.Bitmap
import kotlin.math.sqrt

/**
 * Colour analysis for static images. Pure Kotlin over pixel ints (manual
 * ARGB bit math, no android.graphics dependency) so the math is
 * unit-testable on the JVM; [summarize] is the thin Bitmap adapter.
 *
 * Histogram: 4 bins per RGB channel = 64 bins, L1-normalised (sums to 1).
 * The same 64-bin encoding is stored on [com.rakibul.realityai.data.memory.VisualMemory]
 * so similarity against saved memories needs no re-read of the image file.
 */
object ColorAnalysis {

    const val BINS_PER_CHANNEL = 4
    const val HISTOGRAM_SIZE = BINS_PER_CHANNEL * BINS_PER_CHANNEL * BINS_PER_CHANNEL

    data class DominantColor(val argb: Int, val hex: String, val share: Float)

    data class ColorSummary(
        val dominantColors: List<DominantColor>,
        /** Mean relative luminance, 0 (black) .. 1 (white). */
        val brightness: Float,
        val isMostlyDark: Boolean,
        val histogram: FloatArray,
    )

    fun histogram(pixels: IntArray): FloatArray {
        val hist = FloatArray(HISTOGRAM_SIZE)
        if (pixels.isEmpty()) return hist
        for (pixel in pixels) {
            val r = red(pixel) * BINS_PER_CHANNEL / 256
            val g = green(pixel) * BINS_PER_CHANNEL / 256
            val b = blue(pixel) * BINS_PER_CHANNEL / 256
            hist[(r * BINS_PER_CHANNEL + g) * BINS_PER_CHANNEL + b] += 1f
        }
        val total = pixels.size.toFloat()
        for (i in hist.indices) hist[i] /= total
        return hist
    }

    /** Downsamples to at most [maxDimension] on the long edge, then summarises. */
    fun summarize(bitmap: Bitmap, maxDimension: Int = 96): ColorSummary {
        val scale = minOf(1f, maxDimension / maxOf(bitmap.width, bitmap.height).toFloat())
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                maxOf(1, (bitmap.width * scale).toInt()),
                maxOf(1, (bitmap.height * scale).toInt()),
                true,
            )
        } else {
            bitmap
        }
        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        if (scaled !== bitmap) scaled.recycle()
        return summarizePixels(pixels)
    }

    fun summarizePixels(pixels: IntArray): ColorSummary {
        val hist = histogram(pixels)
        var luminanceSum = 0.0
        for (pixel in pixels) {
            val r = red(pixel) / 255.0
            val g = green(pixel) / 255.0
            val b = blue(pixel) / 255.0
            luminanceSum += 0.2126 * r + 0.7152 * g + 0.0722 * b
        }
        val brightness = if (pixels.isEmpty()) 0f else (luminanceSum / pixels.size).toFloat()

        val dominant = hist.indices
            .sortedByDescending { hist[it] }
            .take(5)
            .filter { hist[it] > 0f }
            .map { bin ->
                val b = bin % BINS_PER_CHANNEL
                val g = (bin / BINS_PER_CHANNEL) % BINS_PER_CHANNEL
                val r = bin / (BINS_PER_CHANNEL * BINS_PER_CHANNEL)
                // Bin centre as a representative colour.
                val rc = (r * 256 / BINS_PER_CHANNEL) + (256 / BINS_PER_CHANNEL / 2)
                val gc = (g * 256 / BINS_PER_CHANNEL) + (256 / BINS_PER_CHANNEL / 2)
                val bc = (b * 256 / BINS_PER_CHANNEL) + (256 / BINS_PER_CHANNEL / 2)
                val argb = argb(255, rc.coerceIn(0, 255), gc.coerceIn(0, 255), bc.coerceIn(0, 255))
                DominantColor(argb, "#%06X".format(argb and 0xFFFFFF), hist[bin])
            }

        return ColorSummary(dominant, brightness, brightness < 0.35f, hist)
    }

    /** Cosine similarity between two L1-normalised histograms, 0..1. */
    fun histogramCosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom == 0.0) 0f else (dot / denom).toFloat().coerceIn(0f, 1f)
    }

    // Manual ARGB channel access — deliberately not android.graphics.Color,
    // so the pure functions run on the JVM in unit tests.
    private fun red(pixel: Int): Int = (pixel shr 16) and 0xFF
    private fun green(pixel: Int): Int = (pixel shr 8) and 0xFF
    private fun blue(pixel: Int): Int = pixel and 0xFF
    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b
}
