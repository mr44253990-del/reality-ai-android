package com.rakibul.realityai.ui.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.rakibul.realityai.ui.common.CameraPreview
import com.rakibul.realityai.ui.common.DetectionOverlay
import com.rakibul.realityai.ui.components.ConfidenceBadge
import com.rakibul.realityai.ui.components.EmptyState
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader

/**
 * Live Reality Scanner: CameraX preview with ML Kit object detection,
 * image labeling and text recognition overlaid on the camera feed.
 * Tap "Capture & save" to run a full still analysis and store it in
 * visual memory.
 */
@Composable
fun ScannerScreen(
    viewModel: ScannerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var previewView by remember { mutableStateOf<PreviewView?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val activity = context as? androidx.activity.ComponentActivity
        val rationale = activity?.shouldShowRequestPermissionRationale(
            Manifest.permission.CAMERA,
        ) ?: true
        viewModel.onPermissionResult(granted, permanentlyDenied = !granted && !rationale)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onPermissionResult(true)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!uiState.cameraPermissionGranted) {
        CameraPermissionDenied(
            permanentlyDenied = uiState.permissionPermanentlyDenied,
            onRetry = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
                context.startActivity(intent)
            },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "Reality Scanner",
            subtitle = "On-device detection — nothing leaves your phone.",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            CameraPreview(
                modifier = Modifier.fillMaxSize(),
                analyzer = viewModel.frameAnalyzer,
                onPreviewView = { previewView = it },
            )
            DetectionOverlay(
                result = uiState.liveResult,
                modifier = Modifier.fillMaxSize(),
            )
            if (uiState.isCapturing) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        uiState.saveMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        uiState.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Live analysis",
                    style = MaterialTheme.typography.titleMedium,
                )
                Switch(
                    checked = uiState.liveAnalysisEnabled,
                    onCheckedChange = viewModel::setLiveAnalysisEnabled,
                )
            }

            val result = uiState.liveResult
            if (result != null && result.labels.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(result.labels.take(6)) { label ->
                        AssistChip(
                            onClick = {},
                            label = { Text(label.text) },
                            trailingIcon = {
                                ConfidenceBadge(confidence = label.confidence)
                            },
                        )
                    }
                }
            }
            if (result != null && result.ocrText.isNotBlank()) {
                Text(
                    text = "Text: ${result.ocrText.take(200)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassButton(
                    text = "Capture & save",
                    onClick = {
                        previewView?.bitmap?.let { viewModel.captureStill(it) }
                    },
                    enabled = !uiState.isCapturing,
                    leadingIcon = Icons.Filled.CameraAlt,
                )
                GlassButton(
                    text = "Save this view",
                    onClick = {
                        previewView?.bitmap?.let { viewModel.saveCurrentResult(it) }
                    },
                    enabled = result != null && !uiState.isCapturing,
                    leadingIcon = Icons.Filled.Save,
                )
            }
            Text(
                text = "Works fully offline with bundled on-device models.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CameraPermissionDenied(
    permanentlyDenied: Boolean,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyState(
            icon = Icons.Filled.CameraAlt,
            title = "Camera access needed",
            message = "The Reality Scanner needs the camera to identify objects, " +
                "read text and understand the world in front of you. " +
                "Photos are analysed on your phone and never uploaded.",
        )
        if (permanentlyDenied) {
            Text(
                text = "Camera access was denied permanently. Please allow it in the app settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            GlassButton(text = "Open app settings", onClick = onOpenSettings)
        } else {
            GlassButton(text = "Allow camera", onClick = onRetry)
        }
    }
}
