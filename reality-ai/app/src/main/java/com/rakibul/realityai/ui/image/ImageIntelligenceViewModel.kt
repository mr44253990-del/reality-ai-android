package com.rakibul.realityai.ui.image

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.rakibul.realityai.data.memory.VisualMemory
import com.rakibul.realityai.data.memory.VisualMemoryRepository
import com.rakibul.realityai.data.vision.ColorAnalysis
import com.rakibul.realityai.data.vision.MlKitVisionAnalyzer
import com.rakibul.realityai.data.vision.VisionAnalysisResult
import com.rakibul.realityai.data.vision.VisualSimilarity
import com.rakibul.realityai.ui.common.decodeBitmap
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

data class ImageIntelligenceUiState(
    val firstUri: Uri? = null,
    val firstBitmap: Bitmap? = null,
    val firstResult: VisionAnalysisResult? = null,
    val firstColors: ColorAnalysis.ColorSummary? = null,
    val secondUri: Uri? = null,
    val secondBitmap: Bitmap? = null,
    val secondResult: VisionAnalysisResult? = null,
    val similarMemories: List<Pair<VisualMemory, VisualSimilarity.SimilarityResult>> = emptyList(),
    val isAnalyzing: Boolean = false,
    val error: String? = null,
    val savedMessage: String? = null,
)

/**
 * Static image analysis: the same ML Kit detectors as the live scanner,
 * plus a colour summary and on-device similarity against saved memories
 * (label-set Jaccard + colour-histogram cosine — honestly labelled, NOT a
 * neural embedding).
 */
@HiltViewModel
class ImageIntelligenceViewModel @Inject constructor(
    private val analyzer: MlKitVisionAnalyzer,
    private val repository: VisualMemoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImageIntelligenceUiState())
    val uiState: StateFlow<ImageIntelligenceUiState> = _uiState.asStateFlow()

    fun analyzeFirst(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, error = null) }
            try {
                val bitmap = context.decodeBitmap(uri)
                    ?: throw IllegalStateException("Could not read that image")
                val result = analyzer.analyzeBitmap(bitmap)
                val colors = ColorAnalysis.summarize(bitmap)
                val similar = repository.mostSimilar(result, colors.histogram)
                _uiState.update {
                    it.copy(
                        firstUri = uri,
                        firstBitmap = bitmap,
                        firstResult = result,
                        firstColors = colors,
                        similarMemories = similar,
                        isAnalyzing = false,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isAnalyzing = false, error = "Analysis failed: ${e.message}") }
            }
        }
    }

    fun analyzeSecond(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, error = null) }
            try {
                val bitmap = context.decodeBitmap(uri)
                    ?: throw IllegalStateException("Could not read that image")
                val result = analyzer.analyzeBitmap(bitmap)
                _uiState.update {
                    it.copy(
                        secondUri = uri,
                        secondBitmap = bitmap,
                        secondResult = result,
                        isAnalyzing = false,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isAnalyzing = false, error = "Analysis failed: ${e.message}") }
            }
        }
    }

    fun clearComparison() {
        _uiState.update {
            it.copy(secondUri = null, secondBitmap = null, secondResult = null)
        }
    }

    fun saveFirstToMemory() {
        val state = _uiState.value
        val bitmap = state.firstBitmap ?: return
        val result = state.firstResult ?: return
        viewModelScope.launch {
            try {
                repository.saveFromUri(
                    uri = state.firstUri ?: return@launch,
                    result = result,
                    bitmapForHistogram = bitmap,
                    source = "gallery",
                )
                _uiState.update { it.copy(savedMessage = "Saved to memory: ${result.bestTitle}") }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Save failed: ${e.message}") }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
