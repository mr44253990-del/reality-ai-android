package com.rakibul.realityai.ui.viewer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rakibul.realityai.ui.components.EmptyState
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.LoadingState
import com.rakibul.realityai.ui.components.SectionHeader
import io.github.sceneview.Scene
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes

/**
 * 3D Model Viewer (SceneView 2.3.0): loads a GLB/GLTF from a URL or the
 * file picker, with built-in orbit / pinch-zoom gestures and a size
 * slider. When no model is loaded it renders nothing and says so — there
 * is no fake 3D model and no 2D stand-in.
 *
 * The loaded model instance is never named by type here on purpose: the
 * instance flows out of loadModelInstanceAsync's callback with its type
 * inferred, so this file does not depend on the ModelInstance package
 * name. See the spatial log for the one API surface CI must verify.
 */
@Composable
fun ModelViewerScreen(viewModel: ModelViewerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val childNodes = rememberNodes()
    var modelNode by remember { mutableStateOf<ModelNode?>(null) }
    var previousNode by remember { mutableStateOf<ModelNode?>(null) }

    val pickFile = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri -> uri?.let { viewModel.onFilePicked(it) } }

    // Load (or reload) whenever the ViewModel requests a new source.
    LaunchedEffect(state.loadSource, state.loadNonce) {
        val source = state.loadSource ?: return@LaunchedEffect
        modelLoader.loadModelInstanceAsync(source) { instance ->
            if (instance == null) {
                viewModel.onLoadFailed("Could not load this model. Check the file is a valid .glb/.gltf and try again.")
            } else {
                // SceneView 2.3.0: scaleToUnits is a ModelNode constructor
                // parameter, not a property (verified against the 2.3.0
                // sources on Maven Central); it is applied in init via
                // scaleToUnitCube().
                modelNode = ModelNode(modelInstance = instance, scaleToUnits = state.scale)
                viewModel.onLoadSucceeded()
            }
        }
    }

    // Keep the scene graph in sync with the loaded node.
    LaunchedEffect(modelNode) {
        previousNode?.let { old ->
            childNodes.remove(old)
            old.destroy()
        }
        modelNode?.let { childNodes.add(it) }
        previousNode = modelNode
    }

    // Live size changes apply to the loaded node directly. scaleToUnitCube
    // recomputes the scale from the model's bounding box each call, so
    // slider moves do not compound.
    LaunchedEffect(state.scale) {
        modelNode?.scaleToUnitCube(state.scale)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "3D Model Viewer",
            subtitle = "Open a .glb/.gltf model — drag to orbit, pinch to zoom.",
        )

        when (state.loadState) {
            ModelLoadState.IDLE -> {
                EmptyState(
                    icon = Icons.Filled.ViewInAr,
                    title = "No model loaded",
                    message = "No model loaded — pick a .glb/.gltf file or paste a model URL below.",
                )
            }
            ModelLoadState.LOADING -> {
                LoadingState(message = "Loading model…")
            }
            ModelLoadState.FAILED -> {
                Text(
                    text = state.errorMessage ?: "Model failed to load.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            ModelLoadState.READY -> {
                Text(
                    text = "Loaded: ${state.loadedSourceLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (state.loadState == ModelLoadState.READY) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
            ) {
                Scene(
                    modifier = Modifier.fillMaxSize(),
                    engine = engine,
                    modelLoader = modelLoader,
                    childNodes = childNodes,
                )
            }
            Text(
                text = "Model size: ${"%.1f".format(state.scale)} m",
                style = MaterialTheme.typography.bodyMedium,
            )
            Slider(
                value = state.scale,
                onValueChange = viewModel::onScaleChange,
                valueRange = 0.1f..2.0f,
                modifier = Modifier.fillMaxWidth(),
            )
            GlassButton(
                text = "Close model",
                onClick = {
                    modelNode = null
                    viewModel.clearModel()
                },
            )
        }

        OutlinedTextField(
            value = state.urlInput,
            onValueChange = viewModel::onUrlInputChange,
            label = { Text("Model URL (.glb / .gltf)") },
            placeholder = { Text("https://example.com/model.glb") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        GlassButton(
            text = "Load from URL",
            enabled = state.urlInput.isNotBlank() && state.loadState != ModelLoadState.LOADING,
            onClick = viewModel::loadFromUrl,
        )
        GlassButton(
            text = "Pick a .glb/.gltf file",
            enabled = state.loadState != ModelLoadState.LOADING,
            onClick = { pickFile.launch("*/*") },
        )
        Text(
            text = "Files are copied into the app cache before loading; nothing is uploaded anywhere.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
