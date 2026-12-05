package com.rakibul.realityai.ui.scanner

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import com.rakibul.realityai.data.memory.VisualMemoryRepository
import com.rakibul.realityai.data.vision.MlKitVisionAnalyzer
import com.rakibul.realityai.data.vision.ScannerContextStore
import com.rakibul.realityai.data.vision.VisionAnalysisResult
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

data class ScannerUiState(
    val cameraPermissionGranted: Boolean = false,
    /** The user permanently denied the permission (show the Settings shortcut). */
    val permissionPermanentlyDenied: Boolean = false,
    val liveAnalysisEnabled: Boolean = true,
    val liveResult: VisionAnalysisResult? = null,
    val isCapturing: Boolean = false,
    val lastSavedMemoryId: String? = null,
    val saveMessage: String? = null,
    val error: String? = null,
)

/**
 * Live scanner: throttled frame analysis (at most one in-flight analysis,
 * and no new frame sooner than [FRAME_THROTTLE_MS] after the previous one
 * started) plus tap-to-capture still analysis saved to visual memory.
 */
@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val analyzer: MlKitVisionAnalyzer,
    private val repository: VisualMemoryRepository,
    private val contextStore: ScannerContextStore,
) : ViewModel() {

    companion object {
        const val FRAME_THROTTLE_MS = 300L
    }

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private var lastFrameAt = 0L
    private val analysisInFlight = AtomicBoolean(false)

    /** Analyzer handed to [com.rakibul.realityai.ui.common.CameraPreview]. */
    val frameAnalyzer = ImageAnalysis.Analyzer { imageProxy ->
        val now = SystemClock.elapsedRealtime()
        if (!_uiState.value.liveAnalysisEnabled ||
            now - lastFrameAt < FRAME_THROTTLE_MS ||
            !analysisInFlight.compareAndSet(false, true)
        ) {
            imageProxy.close()
            return@Analyzer
        }
        lastFrameAt = now
        viewModelScope.launch {
            try {
                val result = analyzer.analyzeFrame(imageProxy)
                if (result != null) {
                    contextStore.publish(result)
                    _uiState.update { it.copy(liveResult = result, error = null) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Live analysis failed: ${e.message}") }
            } finally {
                analysisInFlight.set(false)
                imageProxy.close()
            }
        }
    }

    fun onPermissionResult(granted: Boolean, permanentlyDenied: Boolean = false) {
        _uiState.update {
            it.copy(
                cameraPermissionGranted = granted,
                permissionPermanentlyDenied = !granted && permanentlyDenied,
            )
        }
    }

    fun setLiveAnalysisEnabled(enabled: Boolean) {
        _uiState.update { it.copy(liveAnalysisEnabled = enabled) }
    }

    /** Full still analysis of a captured preview bitmap, then save to memory. */
    fun captureStill(bitmap: Bitmap) {
        if (_uiState.value.isCapturing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCapturing = true, saveMessage = null) }
            try {
                val result = analyzer.analyzeBitmap(bitmap)
                contextStore.publish(result)
                val id = repository.saveAnalysis(bitmap, result, source = "scanner")
                _uiState.update {
                    it.copy(
                        isCapturing = false,
                        liveResult = result,
                        lastSavedMemoryId = id,
                        saveMessage = "Saved to memory: ${result.bestTitle}",
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isCapturing = false, error = "Capture failed: ${e.message}")
                }
            }
        }
    }

    /** Save the current live result (with the preview bitmap) without re-analysing. */
    fun saveCurrentResult(bitmap: Bitmap) {
        val result = _uiState.value.liveResult ?: return
        viewModelScope.launch {
            try {
                val id = repository.saveAnalysis(bitmap, result, source = "scanner")
                _uiState.update {
                    it.copy(
                        lastSavedMemoryId = id,
                        saveMessage = "Saved to memory: ${result.bestTitle}",
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Save failed: ${e.message}") }
            }
        }
    }

    fun consumeSaveMessage() {
        _uiState.update { it.copy(saveMessage = null, lastSavedMemoryId = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
