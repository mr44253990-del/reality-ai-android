package com.rakibul.realityai.ui.viewer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ModelLoadState {
    IDLE,
    LOADING,
    READY,
    FAILED,
}

/**
 * 3D model viewer state. The SceneView ModelNode itself lives in the
 * screen (it is tied to the remembered Filament engine); this ViewModel
 * only owns the UI state and the load request.
 */
@HiltViewModel
class ModelViewerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
) : ViewModel() {

    data class ViewerUiState(
        val urlInput: String = "",
        val loadState: ModelLoadState = ModelLoadState.IDLE,
        val errorMessage: String? = null,
        /** Model size in metres (ModelNode scaleToUnits). */
        val scale: Float = 1f,
        /** Source to load: a "file://…" path or an https://… URL. Null = none. */
        val loadSource: String? = null,
        /** Bumps on every load request so the same source can reload. */
        val loadNonce: Int = 0,
        val loadedSourceLabel: String = "",
    )

    private val _state = MutableStateFlow(ViewerUiState())
    val state: StateFlow<ViewerUiState> = _state.asStateFlow()

    fun onUrlInputChange(value: String) {
        _state.update { it.copy(urlInput = value) }
    }

    fun onScaleChange(value: Float) {
        _state.update { it.copy(scale = value) }
    }

    /** Loads a model from a URL. Only .glb/.gltf are accepted. */
    fun loadFromUrl() {
        val url = _state.value.urlInput.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            _state.update { it.copy(loadState = ModelLoadState.FAILED, errorMessage = "Enter a full http(s) URL to a .glb/.gltf file.") }
            return
        }
        if (!isSupportedModelLocation(url)) {
            _state.update { it.copy(loadState = ModelLoadState.FAILED, errorMessage = "Only .glb/.gltf models are supported.") }
            return
        }
        _state.update {
            it.copy(
                loadState = ModelLoadState.LOADING,
                errorMessage = null,
                loadSource = url,
                loadNonce = it.loadNonce + 1,
                loadedSourceLabel = url,
            )
        }
    }

    /** Copies a picked file into the app cache and loads it. */
    fun onFilePicked(uri: Uri) {
        val name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "model-${System.currentTimeMillis()}.glb"
        if (!isSupportedModelLocation(name)) {
            _state.update { it.copy(loadState = ModelLoadState.FAILED, errorMessage = "Only .glb/.gltf files are supported.") }
            return
        }
        try {
            val dir = File(context.cacheDir, "models").apply { mkdirs() }
            val outFile = File(dir, name)
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            } ?: run {
                _state.update { it.copy(loadState = ModelLoadState.FAILED, errorMessage = "Could not read the picked file.") }
                return
            }
            _state.update {
                it.copy(
                    loadState = ModelLoadState.LOADING,
                    errorMessage = null,
                    loadSource = "file://${outFile.absolutePath}",
                    loadNonce = it.loadNonce + 1,
                    loadedSourceLabel = name,
                )
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(loadState = ModelLoadState.FAILED, errorMessage = "Could not copy the file: ${e.message}")
            }
        }
    }

    fun onLoadSucceeded() {
        _state.update { it.copy(loadState = ModelLoadState.READY, errorMessage = null) }
    }

    fun onLoadFailed(message: String) {
        _state.update { it.copy(loadState = ModelLoadState.FAILED, errorMessage = message) }
    }

    fun clearModel() {
        _state.update {
            it.copy(
                loadState = ModelLoadState.IDLE,
                errorMessage = null,
                loadSource = null,
                loadedSourceLabel = "",
            )
        }
    }

    companion object {
        fun isSupportedModelLocation(location: String): Boolean {
            val lower = location.lowercase().substringBefore('?')
            return lower.endsWith(".glb") || lower.endsWith(".gltf")
        }
    }
}
