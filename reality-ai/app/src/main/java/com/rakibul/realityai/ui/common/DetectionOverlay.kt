package com.rakibul.realityai.ui.common

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.rakibul.realityai.data.vision.DetectedBox
import com.rakibul.realityai.data.vision.VisionAnalysisResult

/**
 * Draws ML Kit bounding boxes over the camera preview (or a still image).
 *
 * Coordinate mapping assumes the preview fills its container with centre
 * crop ([androidx.camera.view.PreviewView.ScaleType.FILL_CENTER]): the
 * image is scaled by max(viewW/imgW, viewH/imgH) and centred, so boxes are
 * transformed with the same scale + offset. Objects are teal, OCR text
 * blocks are cyan, and each box carries its label + confidence.
 */
@Composable
fun DetectionOverlay(
    result: VisionAnalysisResult?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val analysis = result ?: return@Canvas
        if (analysis.imageWidth <= 0 || analysis.imageHeight <= 0) return@Canvas
        val scale = maxOf(
            size.width / analysis.imageWidth,
            size.height / analysis.imageHeight,
        )
        val offsetX = (size.width - analysis.imageWidth * scale) / 2f
        val offsetY = (size.height - analysis.imageHeight * scale) / 2f

        val objectPaint = Paint().apply {
            color = Color(0xFF2DD4BF).toArgb()
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        val textPaint = Paint().apply {
            color = Color(0xFF2DD4BF).toArgb()
            textSize = 42f
            style = Paint.Style.FILL
        }
        val ocrPaint = Paint().apply {
            color = Color(0xFF22D3EE).toArgb()
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val textBgPaint = Paint().apply {
            color = android.graphics.Color.argb(160, 0, 0, 0)
            style = Paint.Style.FILL
        }

        fun map(box: DetectedBox): android.graphics.RectF = android.graphics.RectF(
            offsetX + box.left * scale,
            offsetY + box.top * scale,
            offsetX + box.right * scale,
            offsetY + box.bottom * scale,
        )

        analysis.objects.forEach { obj ->
            val rect = map(obj.box)
            drawContext.canvas.nativeCanvas.drawRect(rect, objectPaint)
            val label = obj.label ?: "Object"
            val caption = if (obj.confidence > 0f) {
                "$label ${(obj.confidence * 100).toInt()}%"
            } else {
                label
            }
            val textWidth = textPaint.measureText(caption)
            drawContext.canvas.nativeCanvas.drawRect(
                rect.left,
                rect.top - 52f,
                rect.left + textWidth + 16f,
                rect.top,
                textBgPaint,
            )
            drawContext.canvas.nativeCanvas.drawText(
                caption,
                rect.left + 8f,
                rect.top - 12f,
                textPaint,
            )
        }

        analysis.ocrBlocks.forEach { block ->
            block.box?.let { box ->
                drawContext.canvas.nativeCanvas.drawRect(map(box), ocrPaint)
            }
        }
        // Labels without a box (image labeling has none) are shown by the
        // screen below the preview, not here.
    }
}
