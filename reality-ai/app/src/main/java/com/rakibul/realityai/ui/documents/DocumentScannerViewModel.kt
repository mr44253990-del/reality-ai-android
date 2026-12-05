package com.rakibul.realityai.ui.documents

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.rakibul.realityai.data.memory.VisualMemoryRepository
import com.rakibul.realityai.data.vision.MlKitVisionAnalyzer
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

data class DocumentScannerUiState(
    val bitmap: Bitmap? = null,
    val ocrText: String = "",
    val isScanning: Boolean = false,
    val savedMemoryId: String? = null,
    val error: String? = null,
)

/** Document scanner: camera capture or gallery photo → ML Kit OCR → editable text. */
@HiltViewModel
class DocumentScannerViewModel @Inject constructor(
    private val analyzer: MlKitVisionAnalyzer,
    private val repository: VisualMemoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DocumentScannerUiState())
    val uiState: StateFlow<DocumentScannerUiState> = _uiState.asStateFlow()

    fun scanImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, error = null) }
            try {
                val bitmap = context.decodeBitmap(uri)
                    ?: throw IllegalStateException("Could not read that image")
                scanBitmap(bitmap)
            } catch (e: Exception) {
                _uiState.update { it.copy(isScanning = false, error = "Scan failed: ${e.message}") }
            }
        }
    }

    fun scanBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, error = null, bitmap = bitmap) }
            try {
                val result = analyzer.analyzeBitmap(bitmap)
                _uiState.update {
                    it.copy(
                        ocrText = result.ocrText,
                        isScanning = false,
                        error = if (result.ocrText.isBlank()) {
                            "No text was found in this image. Try a clearer, well-lit photo."
                        } else {
                            null
                        },
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isScanning = false, error = "Scan failed: ${e.message}") }
            }
        }
    }

    fun setOcrText(text: String) {
        _uiState.update { it.copy(ocrText = text) }
    }

    fun saveAsMemory() {
        val state = _uiState.value
        if (state.ocrText.isBlank()) return
        viewModelScope.launch {
            try {
                val id = repository.saveDocument(state.bitmap, state.ocrText)
                _uiState.update { it.copy(savedMemoryId = id) }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Save failed: ${e.message}") }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /** Clear the saved id after navigation so returning here does not re-navigate. */
    fun consumeSavedId() {
        _uiState.update { it.copy(savedMemoryId = null) }
    }
}
