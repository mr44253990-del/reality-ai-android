package com.rakibul.realityai.ui.spatial

import android.content.Context
import android.os.SystemClock
import com.google.ar.core.Anchor
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.rakibul.realityai.data.local.SpatialAnchor
import com.rakibul.realityai.data.spatial.SpatialAnchorRepository
import com.rakibul.realityai.domain.spatial.ArSupportStatus
import com.rakibul.realityai.domain.spatial.PoseData
import com.rakibul.realityai.domain.spatial.Vec3
import com.rakibul.realityai.domain.spatial.classifyAvailabilityName
import com.rakibul.realityai.domain.spatial.distanceBetween
import com.rakibul.realityai.domain.spatial.formatDistance
import com.rakibul.realityai.domain.spatial.projectToScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

/**
 * Spatial world state. ARCore availability is checked FIRST (before any
 * AR view is composed); depth support is only reported once a Session
 * exists. All geometry uses the pure functions in ArCapability.
 */
@HiltViewModel
class SpatialViewModel @Inject constructor(
    private val anchors: SpatialAnchorRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    /** A placed AR anchor: the live ARCore anchor plus its persisted position. */
    data class LiveAnchor(val id: String, val label: String, val anchor: Anchor, val position: Vec3)

    /** An anchor label projected onto the screen (pixels). */
    data class ProjectedLabel(val id: String, val label: String, val x: Float, val y: Float)

    data class ArUiState(
        val capability: ArSupportStatus = ArSupportStatus.CHECKING,
        val depthSupported: Boolean? = null,
        val cameraPose: PoseData? = null,
        val savedAnchors: List<SpatialAnchor> = emptyList(),
        val liveAnchors: List<LiveAnchor> = emptyList(),
        val projectedLabels: List<ProjectedLabel> = emptyList(),
        val selectedIds: Set<String> = emptySet(),
        val measurement: String? = null,
        val statusMessage: String? = null,
        val labelsVisible: Boolean = true,
        val measureMode: Boolean = false,
        val viewWidthPx: Int = 0,
        val viewHeightPx: Int = 0,
    )

    private val _state = MutableStateFlow(ArUiState())
    val state: StateFlow<ArUiState> = _state.asStateFlow()

    private var pendingLabel: String? = null
    private var lastUiUpdateMs: Long = 0L

    init {
        viewModelScope.launch {
            anchors.observeAll().collect { list ->
                _state.update { it.copy(savedAnchors = list) }
            }
        }
    }

    /** ARCore availability check. Must run before any AR session is created. */
    fun checkCapability() {
        _state.update { it.copy(capability = ArSupportStatus.CHECKING) }
        try {
            ArCoreApk.getInstance().checkAvailabilityAsync(context) { availability ->
                _state.update { it.copy(capability = classifyAvailabilityName(availability.name)) }
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    capability = ArSupportStatus.UNKNOWN,
                    statusMessage = "AR check failed: ${e.message ?: e.javaClass.simpleName}",
                )
            }
        }
    }

    fun onDepthSupport(supported: Boolean) {
        _state.update { it.copy(depthSupported = supported) }
    }

    fun onViewSizeChanged(widthPx: Int, heightPx: Int) {
        _state.update { it.copy(viewWidthPx = widthPx, viewHeightPx = heightPx) }
    }

    fun setLabelsVisible(visible: Boolean) {
        _state.update { it.copy(labelsVisible = visible) }
    }

    fun setMeasureMode(enabled: Boolean) {
        _state.update { it.copy(measureMode = enabled, selectedIds = emptySet(), measurement = null) }
    }

    /** Queues a placement: the next frame hit-tests the screen centre. */
    fun requestPlace(label: String) {
        val clean = label.trim().ifBlank { "Anchor ${_state.value.liveAnchors.size + 1}" }
        pendingLabel = clean
        _state.update {
            it.copy(statusMessage = "Point the centre crosshair at a floor or wall — placing \"$clean\"…")
        }
    }

    /**
     * Called from ARScene's onSessionUpdated with the live frame. Does the
     * centre hit-test synchronously (frames must not be kept) and throttles
     * the pose/label UI updates to ~4 Hz.
     */
    fun onFrame(frame: Frame) {
        pendingLabel?.let { label ->
            pendingLabel = null
            tryPlace(frame, label)
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastUiUpdateMs < 250) return
        lastUiUpdateMs = now
        val pose = frame.camera.pose
        val poseData = PoseData(pose.tx(), pose.ty(), pose.tz(), pose.qx(), pose.qy(), pose.qz(), pose.qw())
        val viewMatrix = FloatArray(16).also { frame.camera.getViewMatrix(it, 0) }
        val projectionMatrix = FloatArray(16).also { frame.camera.getProjectionMatrix(it, 0, 0.1f, 100f) }
        val state = _state.value
        val projected = state.liveAnchors.mapNotNull { live ->
            projectToScreen(live.position, viewMatrix, projectionMatrix, state.viewWidthPx, state.viewHeightPx)
                ?.let { (x, y) -> ProjectedLabel(live.id, live.label, x, y) }
        }
        _state.update { it.copy(cameraPose = poseData, projectedLabels = projected) }
    }

    private fun tryPlace(frame: Frame, label: String) {
        val state = _state.value
        val centerX = (state.viewWidthPx / 2).toFloat()
        val centerY = (state.viewHeightPx / 2).toFloat()
        if (centerX <= 0f || centerY <= 0f) {
            _state.update { it.copy(statusMessage = "AR view is not ready yet — try again in a moment.") }
            return
        }
        val hit = frame.hitTest(centerX, centerY).firstOrNull { it.trackable is Plane }
        if (hit == null) {
            _state.update {
                it.copy(statusMessage = "No surface found at the centre crosshair. Point at a floor or wall and try again.")
            }
            return
        }
        val anchor = hit.createAnchor()
        val pose = anchor.pose
        val position = Vec3(pose.tx(), pose.ty(), pose.tz())
        viewModelScope.launch {
            val id = anchors.save(label = label, x = position.x, y = position.y, z = position.z)
            _state.update {
                it.copy(
                    liveAnchors = it.liveAnchors + LiveAnchor(id, label, anchor, position),
                    statusMessage = "Anchor \"$label\" placed.",
                )
            }
        }
    }

    fun deleteAnchor(id: String) {
        viewModelScope.launch {
            _state.value.liveAnchors.find { it.id == id }?.anchor?.detach()
            anchors.delete(id)
            _state.update {
                it.copy(
                    liveAnchors = it.liveAnchors.filterNot { live -> live.id == id },
                    selectedIds = it.selectedIds - id,
                    measurement = null,
                )
            }
        }
    }

    /** Toggles an anchor for measurement; with two selected, shows the real distance. */
    fun toggleSelectForMeasure(id: String) {
        _state.update { state ->
            val selected = if (id in state.selectedIds) state.selectedIds - id else state.selectedIds + id
            val trimmed = if (selected.size > 2) selected.drop(1).toSet() else selected
            val measurement = if (trimmed.size == 2) {
                val pair = trimmed.mapNotNull { selectedId ->
                    state.savedAnchors.find { it.id == selectedId }
                }
                if (pair.size == 2) {
                    val a = pair[0]
                    val b = pair[1]
                    val distance = distanceBetween(Vec3(a.x, a.y, a.z), Vec3(b.x, b.y, b.z))
                    "Distance between \"${a.label}\" and \"${b.label}\": ${formatDistance(distance)}"
                } else {
                    null
                }
            } else {
                null
            }
            state.copy(selectedIds = trimmed, measurement = measurement)
        }
    }

    /** Hand-written room note for devices without ARCore (no measured position). */
    fun saveManualNote(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            anchors.save(label = clean, isManualNote = true)
            _state.update { it.copy(statusMessage = "Room note saved.") }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(statusMessage = null) }
    }
}
