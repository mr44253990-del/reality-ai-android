package com.rakibul.realityai.ui.translator

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.camera.core.ImageAnalysis
import com.rakibul.realityai.data.vision.MlKitVisionAnalyzer
import com.rakibul.realityai.domain.translation.LanguageOption
import com.rakibul.realityai.domain.translation.ModelDownloadState
import com.rakibul.realityai.domain.translation.TranslatorService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

data class TranslatorUiState(
    val sourceText: String = "",
    val translatedText: String = "",
    val sourceLang: String = "auto",
    val targetLang: String = "bn",
    val identifiedLang: String? = null,
    val modelState: ModelDownloadState = ModelDownloadState.NotDownloaded,
    val isTranslating: Boolean = false,
    val isListening: Boolean = false,
    val ttsReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val speechAvailable: Boolean = false,
    val liveOcrEnabled: Boolean = false,
    val liveOcrText: String = "",
    val error: String? = null,
)

/**
 * Visual translator: ML Kit language identification + on-device translation
 * (models download once, then work offline), TTS readout of the
 * translation, speech-recogniser voice input, and a live camera OCR mode.
 */
@HiltViewModel
class TranslatorViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val translatorService: TranslatorService,
    private val analyzer: MlKitVisionAnalyzer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TranslatorUiState())
    val uiState: StateFlow<TranslatorUiState> = _uiState.asStateFlow()

    val supportedLanguages: List<LanguageOption> =
        listOf(LanguageOption("auto", "Detect language")) +
            translatorService.supportedLanguages()

    private var textToSpeech: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var lastOcrAt = 0L
    private val ocrInFlight = AtomicBoolean(false)

    init {
        _uiState.update {
            it.copy(speechAvailable = SpeechRecognizer.isRecognitionAvailable(context))
        }
        textToSpeech = TextToSpeech(context) { status ->
            _uiState.update { it.copy(ttsReady = status == TextToSpeech.SUCCESS) }
        }.apply {
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _uiState.update { it.copy(isSpeaking = true) }
                }

                override fun onDone(utteranceId: String?) {
                    _uiState.update { it.copy(isSpeaking = false) }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _uiState.update { it.copy(isSpeaking = false) }
                }
            })
        }
    }

    /** Analyzer for the live camera OCR mode (text recognition only). */
    val liveOcrAnalyzer = ImageAnalysis.Analyzer { imageProxy ->
        val now = SystemClock.elapsedRealtime()
        if (!_uiState.value.liveOcrEnabled ||
            now - lastOcrAt < 800L ||
            !ocrInFlight.compareAndSet(false, true)
        ) {
            imageProxy.close()
            return@Analyzer
        }
        lastOcrAt = now
        viewModelScope.launch {
            try {
                val result = analyzer.analyzeFrame(imageProxy)
                if (result != null && result.ocrText.isNotBlank()) {
                    _uiState.update { it.copy(liveOcrText = result.ocrText) }
                }
            } catch (_: Exception) {
                // Live OCR errors are non-fatal; the last good text stays.
            } finally {
                ocrInFlight.set(false)
                imageProxy.close()
            }
        }
    }

    fun setSourceText(text: String) {
        _uiState.update { it.copy(sourceText = text) }
    }

    fun setSourceLang(code: String) {
        _uiState.update { it.copy(sourceLang = code, identifiedLang = null) }
        refreshModelState()
    }

    fun setTargetLang(code: String) {
        _uiState.update { it.copy(targetLang = code) }
        refreshModelState()
    }

    fun swapLanguages() {
        val state = _uiState.value
        if (state.sourceLang == "auto") return // nothing to swap from auto-detect
        _uiState.update {
            it.copy(
                sourceLang = state.targetLang,
                targetLang = state.sourceLang,
                sourceText = state.translatedText,
                translatedText = "",
            )
        }
        refreshModelState()
    }

    fun setLiveOcrEnabled(enabled: Boolean) {
        _uiState.update { it.copy(liveOcrEnabled = enabled) }
    }

    fun useLiveOcrText() {
        _uiState.update { it.copy(sourceText = it.liveOcrText) }
    }

    /** Check whether both models for the current pair are already on-device. */
    fun refreshModelState() {
        val state = _uiState.value
        viewModelScope.launch {
            val source = resolveSourceTag(state.sourceLang, state.sourceText)
            if (source == null) {
                _uiState.update { it.copy(modelState = ModelDownloadState.NotDownloaded) }
                return@launch
            }
            val ready = translatorService.isModelDownloaded(source) &&
                translatorService.isModelDownloaded(state.targetLang)
            _uiState.update {
                it.copy(
                    modelState = if (ready) ModelDownloadState.Ready
                    else ModelDownloadState.NotDownloaded,
                )
            }
        }
    }

    fun translate() {
        val state = _uiState.value
        if (state.sourceText.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTranslating = true, error = null) }
            try {
                val source = resolveSourceTag(state.sourceLang, state.sourceText)
                if (source == null) {
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            error = "Could not detect a supported language. " +
                                "Try picking the source language manually.",
                        )
                    }
                    return@launch
                }
                if (state.identifiedLang == null && state.sourceLang == "auto") {
                    _uiState.update { it.copy(identifiedLang = source) }
                }
                _uiState.update { it.copy(modelState = ModelDownloadState.Downloading) }
                when (val download = translatorService.ensureModels(source, state.targetLang)) {
                    is ModelDownloadState.Failed -> {
                        _uiState.update {
                            it.copy(
                                isTranslating = false,
                                modelState = download,
                                error = "Model download failed: ${download.message}. " +
                                    "Translation models need internet once; afterwards they work offline.",
                            )
                        }
                        return@launch
                    }
                    else -> Unit
                }
                _uiState.update { it.copy(modelState = ModelDownloadState.Ready) }
                val result = translatorService.translate(
                    state.sourceText, source, state.targetLang,
                )
                result.onSuccess { translated ->
                    _uiState.update { it.copy(translatedText = translated, isTranslating = false) }
                }.onFailure { e ->
                    _uiState.update {
                        it.copy(isTranslating = false, error = "Translation failed: ${e.message}")
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isTranslating = false, error = "Translation failed: ${e.message}") }
            }
        }
    }

    /** Resolve the effective source tag: explicit choice, or auto-detect. */
    private suspend fun resolveSourceTag(sourceLang: String, text: String): String? {
        if (sourceLang != "auto") return translatorService.toTranslateLanguage(sourceLang)
        if (text.isBlank()) return null
        val detected = translatorService.identifyLanguage(text)
        if (detected == "und") return null
        return translatorService.toTranslateLanguage(detected)
    }

    /** Read the translation aloud with the device text-to-speech engine. */
    fun speakTranslation() {
        val state = _uiState.value
        val tts = textToSpeech ?: return
        if (!state.ttsReady || state.translatedText.isBlank()) return
        val locale = Locale.forLanguageTag(state.targetLang)
        val available = tts.setLanguage(locale)
        if (available == TextToSpeech.LANG_MISSING_DATA ||
            available == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            _uiState.update {
                it.copy(error = "No text-to-speech voice for ${state.targetLang} on this device.")
            }
            return
        }
        tts.speak(state.translatedText, TextToSpeech.QUEUE_FLUSH, null, "reality-ai-translation")
    }

    fun stopSpeaking() {
        textToSpeech?.stop()
        _uiState.update { it.copy(isSpeaking = false) }
    }

    /** Start speech recognition into the source text field. */
    fun startListening() {
        if (!_uiState.value.speechAvailable) {
            _uiState.update { it.copy(error = "Speech recognition is not available on this device.") }
            return
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
            speechRecognizer = it
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                _uiState.update { it.copy(isListening = false) }
            }

            override fun onError(error: Int) {
                _uiState.update {
                    it.copy(
                        isListening = false,
                        error = "Voice input failed (error $error). Try typing instead.",
                    )
                }
            }

            override fun onResults(results: Bundle?) {
                val heard = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (heard.isNotBlank()) {
                    _uiState.update { state ->
                        state.copy(
                            sourceText = (state.sourceText + " " + heard).trim(),
                            isListening = false,
                        )
                    }
                } else {
                    _uiState.update { it.copy(isListening = false) }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            val lang = _uiState.value.sourceLang
            if (lang != "auto") {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.forLanguageTag(lang))
            }
        }
        _uiState.update { it.copy(isListening = true, error = null) }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        _uiState.update { it.copy(isListening = false) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun languageDisplayName(code: String): String =
        if (code == "auto") "Detect language" else translatorService.displayNameFor(code)

    override fun onCleared() {
        speechRecognizer?.destroy()
        textToSpeech?.shutdown()
        super.onCleared()
    }
}
