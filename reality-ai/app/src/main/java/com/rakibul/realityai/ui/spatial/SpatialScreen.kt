package com.rakibul.realityai.ui.spatial

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.ar.core.Config
import com.rakibul.realityai.domain.spatial.ArSupportStatus
import com.rakibul.realityai.domain.spatial.describeSupportStatus
import com.rakibul.realityai.domain.spatial.formatPose
import com.rakibul.realityai.ui.components.EmptyState
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader
import io.github.sceneview.ar.ARScene
import io.github.sceneview.ar.node.AnchorNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes
import kotlin.math.roundToInt

/**
 * Spatial World: ARCore capability is checked FIRST. When supported, an
 * ARScene with plane detection, tap-to-place anchors (centre crosshair),
 * label overlays and two-anchor measurement. When not supported, a graceful
 * fallback explains the situation and offers manual room notes plus the
 * saved-anchors list. Depth/LiDAR is never claimed: depth is reported
 * only after the session says whether it is supported.
 *
 * SceneView 2.3.0 API used here is the 2.x form from the official
 * migration guide (ARScene + childNodes, rememberNodes, AnchorNode).
 */
@Composable
fun SpatialScreen(viewModel: SpatialViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var labelText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> cameraGranted = granted }

    LaunchedEffect(Unit) { viewModel.checkCapability() }

    val arActive = state.capability == ArSupportStatus.SUPPORTED && cameraGranted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "Spatial World",
            subtitle = "Place labels and measure the real world — or map a room by hand when AR is unavailable.",
        )

        GlassCard {
            Text(
                text = describeSupportStatus(state.capability),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when (state.depthSupported) {
                    true -> "Depth: supported by this device (ARCore depth mode is on)."
                    false -> "Depth: not supported on this device — placement still works, without depth occlusion."
                    null -> "Depth: unknown until the AR session starts."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.cameraPose?.let { pose ->
                Text(
                    text = "Camera: ${formatPose(pose)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.capability == ArSupportStatus.SUPPORTED && !cameraGranted) {
            GlassCard {
                Text(
                    text = "Camera permission is needed to show the AR view.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                GlassButton(
                    text = "Grant camera permission",
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                )
            }
        }

        if (arActive) {
            ArView(
                viewModel = viewModel,
                labelText = labelText,
                onLabelTextChange = { labelText = it },
            )
        } else if (state.capability != ArSupportStatus.SUPPORTED &&
            state.capability != ArSupportStatus.CHECKING
        ) {
            // Non-AR fallback: manual room mapping.
            GlassCard {
                SectionHeader(title = "Room notes (no AR needed)")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Write a note about a place in this room — for example, " +
                        "\"Keys live on the shelf by the door\". Notes have no measured " +
                        "position; they are saved on-device with your anchors.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Room note") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(8.dp))
                GlassButton(
                    text = "Save room note",
                    enabled = noteText.isNotBlank(),
                    onClick = {
                        viewModel.saveManualNote(noteText)
                        noteText = ""
                    },
                )
            }
        }

        state.statusMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Labels", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = state.labelsVisible, onCheckedChange = viewModel::setLabelsVisible)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Measure", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = state.measureMode, onCheckedChange = viewModel::setMeasureMode)
            }
        }
        if (state.measureMode) {
            Text(
                text = "Measurement: tick two anchors below to measure the real distance between them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.measurement?.let { measurement ->
                Text(
                    text = measurement,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        SectionHeader(title = "Saved anchors (${state.savedAnchors.size})")
        if (state.savedAnchors.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Add,
                title = "No anchors yet",
                message = "Place an anchor in AR, or save a room note above.",
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.savedAnchors, key = { it.id }) { anchor ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = anchor.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (anchor.isManualNote) {
                                        "Manual note — no measured position"
                                    } else {
                                        "Position (%.2f, %.2f, %.2f) m".format(anchor.x, anchor.y, anchor.z)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (state.measureMode && !anchor.isManualNote) {
                                Checkbox(
                                    checked = anchor.id in state.selectedIds,
                                    onCheckedChange = { viewModel.toggleSelectForMeasure(anchor.id) },
                                )
                            }
                            GlassButton(
                                text = "Delete",
                                leadingIcon = Icons.Filled.Delete,
                                onClick = { viewModel.deleteAnchor(anchor.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArView(
    viewModel: SpatialViewModel,
    labelText: String,
    onLabelTextChange: (String) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val childNodes = rememberNodes()

    // Keep the SceneView node list in sync with placed anchors.
    LaunchedEffect(state.liveAnchors) {
        childNodes.forEach { it.destroy() }
        childNodes.clear()
        state.liveAnchors.forEach { live ->
            childNodes.add(AnchorNode(engine = engine, anchor = live.anchor))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .onSizeChanged { size -> viewModel.onViewSizeChanged(size.width, size.height) },
        ) {
            ARScene(
                modifier = Modifier.fillMaxSize(),
                engine = engine,
                modelLoader = modelLoader,
                planeRenderer = true,
                sessionConfiguration = { session, config ->
                    val depthSupported = session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
                    config.depthMode = if (depthSupported) {
                        Config.DepthMode.AUTOMATIC
                    } else {
                        Config.DepthMode.DISABLED
                    }
                    config.planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
                    config.lightEstimationMode = Config.LightEstimationMode.ENVIRONMENTAL_HDR
                    viewModel.onDepthSupport(depthSupported)
                },
                onSessionUpdated = { _, frame -> viewModel.onFrame(frame) },
                childNodes = childNodes,
            )
            // Centre crosshair for tap-to-place.
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .padding(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.onPrimary, CircleShape),
                )
            }
            // Label overlays projected from 3D anchor positions.
            if (state.labelsVisible) {
                state.projectedLabels.forEach { label ->
                    Surface(
                        modifier = Modifier.offset {
                            IntOffset(label.x.roundToInt(), label.y.roundToInt())
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    ) {
                        Text(
                            text = label.label,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
        OutlinedTextField(
            value = labelText,
            onValueChange = onLabelTextChange,
            label = { Text("Anchor label") },
            placeholder = { Text("e.g. Front door") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        GlassButton(
            text = "Place anchor at crosshair",
            leadingIcon = Icons.Filled.Add,
            onClick = { viewModel.requestPlace(labelText) },
        )
        Text(
            text = "Move the phone so the dot sits on a floor or wall, then place the anchor.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
