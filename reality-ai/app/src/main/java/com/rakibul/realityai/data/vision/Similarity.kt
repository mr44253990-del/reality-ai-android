package com.rakibul.realityai.data.vision

/**
 * On-device visual similarity. This is honest label + colour-histogram
 * similarity — it is NOT a neural embedding. The UI must label it as
 * "label + colour similarity" and never as AI embedding similarity.
 *
 * Combined score = 0.6 * label Jaccard + 0.4 * colour-histogram cosine.
 * When either side has no data for a component, that component is dropped
 * and the other one carries the full weight.
 */
object VisualSimilarity {

    data class SimilarityResult(
        /** Jaccard index of the two label sets, 0..1 (null when either side has no labels). */
        val labelScore: Float?,
        /** Colour histogram cosine, 0..1 (null when either side has no histogram). */
        val colorScore: Float?,
        /** Combined 0..1 score. */
        val combined: Float,
    )

    fun labelSimilarity(a: Set<String>, b: Set<String>): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        val normA = a.map { it.trim().lowercase() }.toSet()
        val normB = b.map { it.trim().lowercase() }.toSet()
        val intersection = normA.intersect(normB).size.toFloat()
        val union = normA.union(normB).size.toFloat()
        return if (union == 0f) 0f else intersection / union
    }

    fun compare(
        labelsA: Set<String>,
        labelsB: Set<String>,
        histogramA: FloatArray?,
        histogramB: FloatArray?,
    ): SimilarityResult {
        val labelScore = if (labelsA.isNotEmpty() && labelsB.isNotEmpty()) {
            labelSimilarity(labelsA, labelsB)
        } else {
            null
        }
        val colorScore = if (histogramA != null && histogramB != null) {
            ColorAnalysis.histogramCosine(histogramA, histogramB)
        } else {
            null
        }
        val combined = when {
            labelScore != null && colorScore != null -> 0.6f * labelScore + 0.4f * colorScore
            labelScore != null -> labelScore
            colorScore != null -> colorScore
            else -> 0f
        }
        return SimilarityResult(labelScore, colorScore, combined)
    }

    /** Encode a histogram for storage on MemoryItem (comma-separated floats). */
    fun encodeHistogram(histogram: FloatArray): String =
        histogram.joinToString(",") { "%.5f".format(it) }

    /** Decode a stored histogram; returns null when the value is absent or malformed. */
    fun decodeHistogram(encoded: String?): FloatArray? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            val values = encoded.split(",").map { it.trim().toFloat() }.toFloatArray()
            if (values.size != ColorAnalysis.HISTOGRAM_SIZE) null else values
        }.getOrNull()
    }

    /** Labels that appear in both sets, only in A, and only in B — for image comparison. */
    data class LabelDiff(
        val inBoth: List<String>,
        val onlyInFirst: List<String>,
        val onlyInSecond: List<String>,
    )

    fun labelDiff(first: Set<String>, second: Set<String>): LabelDiff {
        val a = first.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val b = second.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        return LabelDiff(
            inBoth = (a intersect b).sorted(),
            onlyInFirst = (a - b).sorted(),
            onlyInSecond = (b - a).sorted(),
        )
    }
}
