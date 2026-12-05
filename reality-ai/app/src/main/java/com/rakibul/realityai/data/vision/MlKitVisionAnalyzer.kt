package com.rakibul.realityai.data.vision

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

/**
 * On-device vision analysis backed by bundled ML Kit models (no network,
 * no API key): object detection & tracking, image labeling and Latin-script
 * text recognition. One instance is shared app-wide; detectors are created
 * lazily and must be released with [close] (called from the DI container's
 * teardown — in practice the process lifetime, detectors are cheap to keep).
 *
 * Detectors run concurrently and failures are isolated: if one detector
 * throws, the other results are still returned and the error is recorded
 * in [VisionAnalysisResult.errors].
 */
@Singleton
class MlKitVisionAnalyzer @Inject constructor() {

    private val streamObjectDetector: ObjectDetector by lazy {
        ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build(),
        )
    }

    private val singleImageObjectDetector: ObjectDetector by lazy {
        ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build(),
        )
    }

    private val labeler: ImageLabeler by lazy {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.55f)
                .build(),
        )
    }

    private val textRecognizer: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /** Analyse a still bitmap (gallery pick, captured photo, document). */
    suspend fun analyzeBitmap(bitmap: Bitmap): VisionAnalysisResult {
        val image = InputImage.fromBitmap(bitmap, 0)
        return analyze(image, bitmap.width, bitmap.height, singleImageObjectDetector)
    }

    /**
     * Analyse one live camera frame. Returns null when the frame has no
     * backing [android.media.Image] (e.g. an empty proxy). The caller owns
     * closing the [ImageProxy]; this method never closes it.
     */
    suspend fun analyzeFrame(imageProxy: ImageProxy): VisionAnalysisResult? {
        val mediaImage = imageProxy.image ?: return null
        val rotation = imageProxy.imageInfo.rotationDegrees
        val image = InputImage.fromMediaImage(mediaImage, rotation)
        // ML Kit reports boxes in the upright frame; swap dimensions for 90/270 deg.
        val (width, height) = if (rotation % 180 == 0) {
            imageProxy.width to imageProxy.height
        } else {
            imageProxy.height to imageProxy.width
        }
        return analyze(image, width, height, streamObjectDetector)
    }

    private suspend fun analyze(
        image: InputImage,
        width: Int,
        height: Int,
        objectDetector: ObjectDetector,
    ): VisionAnalysisResult = coroutineScope {
        val errors = mutableListOf<String>()

        val objectsDeferred = async {
            runCatching {
                objectDetector.process(image).await().map { detected ->
                    DetectedObject(
                        trackingId = detected.trackingId,
                        label = detected.labels.firstOrNull()?.text,
                        confidence = detected.labels.firstOrNull()?.confidence ?: 0f,
                        box = detected.boundingBox.toDetectedBox(),
                    )
                }
            }.onFailure { errors += "Object detection failed: ${it.message}" }
                .getOrDefault(emptyList())
        }
        val labelsDeferred = async {
            runCatching {
                labeler.process(image).await().map { label ->
                    DetectedLabel(label.text, label.confidence, label.index)
                }
            }.onFailure { errors += "Image labeling failed: ${it.message}" }
                .getOrDefault(emptyList())
        }
        val ocrDeferred = async {
            runCatching {
                val result = textRecognizer.process(image).await()
                result.text to result.textBlocks.map { block ->
                    OcrBlock(block.text, block.boundingBox?.toDetectedBox())
                }
            }.onFailure { errors += "Text recognition failed: ${it.message}" }
                .getOrDefault("" to emptyList())
        }

        val objects = objectsDeferred.await()
        val labels = labelsDeferred.await()
        val (ocrText, ocrBlocks) = ocrDeferred.await()

        VisionAnalysisResult(
            labels = labels,
            objects = objects,
            ocrText = ocrText,
            ocrBlocks = ocrBlocks,
            imageWidth = width,
            imageHeight = height,
            errors = errors,
        )
    }

    fun close() {
        runCatching { streamObjectDetector.close() }
        runCatching { singleImageObjectDetector.close() }
        runCatching { labeler.close() }
        runCatching { textRecognizer.close() }
    }
}

private fun Rect.toDetectedBox(): DetectedBox =
    DetectedBox(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
