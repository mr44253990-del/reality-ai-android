package com.rakibul.realityai.data.vision

/**
 * Shared result types for every ML Kit vision detector in the app.
 * All boxes are in the *upright* image coordinate space: the analyzer swaps
 * width/height when the frame rotation is 90/270 degrees, so callers can
 * map boxes onto the preview with a plain scale + centre offset.
 */
data class DetectedBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

data class DetectedObject(
    val trackingId: Int?,
    val label: String?,
    val confidence: Float,
    val box: DetectedBox,
)

data class DetectedLabel(
    val text: String,
    val confidence: Float,
    val index: Int,
)

data class OcrBlock(
    val text: String,
    val box: DetectedBox?,
)

data class VisionAnalysisResult(
    val labels: List<DetectedLabel> = emptyList(),
    val objects: List<DetectedObject> = emptyList(),
    val ocrText: String = "",
    val ocrBlocks: List<OcrBlock> = emptyList(),
    /** Width/height of the upright image the boxes refer to. */
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val analyzedAtMillis: Long = System.currentTimeMillis(),
    /** Per-detector failures, if any. Empty means every detector ran cleanly. */
    val errors: List<String> = emptyList(),
) {
    /** Short human-readable title: best label, else first OCR line, else "Unknown object". */
    val bestTitle: String
        get() = labels.firstOrNull()?.text
            ?: ocrText.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
            ?: objects.firstOrNull()?.label
            ?: "Unknown object"
}
