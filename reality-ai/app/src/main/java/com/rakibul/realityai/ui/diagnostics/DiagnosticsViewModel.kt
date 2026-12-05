package com.rakibul.realityai.ui.diagnostics

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.rakibul.realityai.data.local.SettingsStore
import com.rakibul.realityai.data.vision.MlKitVisionAnalyzer
import com.rakibul.realityai.data.vision.VisionAnalysisResult
import com.rakibul.realityai.domain.diagnostics.DiagnosticsEngine
import com.rakibul.realityai.domain.model.AiProvider
import com.rakibul.realityai.ui.common.decodeBitmap
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

data class DiagnosticsUiState(
    val bitmap: Bitmap? = null,
    val result: VisionAnalysisResult? = null,
    val report: DiagnosticsEngine.DiagnosticReport? = null,
    val symptomText: String = "",
    val checkedSteps: Set<String> = emptySet(),
    val isAnalyzing: Boolean = false,
    val error: String? = null,
)

/**
 * Diagnostic Intelligence. The report is built by [DiagnosticsEngine] and
 * strictly separates CONFIRMED OBSERVATIONS (ML Kit detections with
 * confidence) from AI HYPOTHESIS (only when a provider is configured in
 * Settings — otherwise the report says so and gives generic steps only).
 */
@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val analyzer: MlKitVisionAnalyzer,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiagnosticsUiState())
    val uiState: StateFlow<DiagnosticsUiState> = _uiState.asStateFlow()

    /** AI availability, read live from the scaffold's SettingsStore. */
    val aiStatus: StateFlow<DiagnosticsEngine.AiStatus> = settingsStore.settings
        .map { settings ->
            if (settings.provider != AiProvider.OFFLINE && settings.hasApiKey) {
                DiagnosticsEngine.AiStatus.Configured(AiProvider.displayName(settings.provider))
            } else {
                DiagnosticsEngine.AiStatus.NotConfigured
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            DiagnosticsEngine.AiStatus.NotConfigured,
        )

    fun setSymptomText(text: String) {
        _uiState.update { it.copy(symptomText = text) }
    }

    fun analyzeImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, error = null) }
            try {
                val bitmap = context.decodeBitmap(uri)
                    ?: throw IllegalStateException("Could not read that image")
                analyzeBitmap(bitmap)
            } catch (e: Exception) {
                _uiState.update { it.copy(isAnalyzing = false, error = "Analysis failed: ${e.message}") }
            }
        }
    }

    fun analyzeBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, error = null, bitmap = bitmap) }
            try {
                val result = analyzer.analyzeBitmap(bitmap)
                val report = DiagnosticsEngine.analyze(
                    result = result,
                    symptomText = _uiState.value.symptomText,
                    aiStatus = aiStatus.value,
                    aiHypothesis = null,
                )
                _uiState.update {
                    it.copy(result = result, report = report, isAnalyzing = false)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isAnalyzing = false, error = "Analysis failed: ${e.message}") }
            }
        }
    }

    /** Rebuild the report after the symptom text changed. */
    fun rebuildReport() {
        val result = _uiState.value.result ?: return
        val report = DiagnosticsEngine.analyze(
            result = result,
            symptomText = _uiState.value.symptomText,
            aiStatus = aiStatus.value,
            aiHypothesis = null,
        )
        _uiState.update { it.copy(report = report) }
    }

    fun toggleStep(stepId: String) {
        _uiState.update { state ->
            val checked = state.checkedSteps.toMutableSet()
            if (!checked.add(stepId)) checked.remove(stepId)
            state.copy(checkedSteps = checked)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
