package com.rakibul.realityai.ui.diagnostics

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.rakibul.realityai.domain.diagnostics.DiagnosticsEngine
import com.rakibul.realityai.ui.common.CameraPreview
import com.rakibul.realityai.ui.components.ConfidenceBadge
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader

/**
 * Diagnostic Intelligence: analyse a photo of a device or object and get
 * a structured report. CONFIRMED OBSERVATIONS are only what ML Kit
 * actually detected (with confidence). AI HYPOTHESIS appears only when an
 * AI provider is configured in Settings — otherwise the screen says so
 * plainly and gives generic troubleshooting steps only.
 */
@Composable
fun DiagnosticsScreen(
    viewModel: DiagnosticsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val aiStatus by viewModel.aiStatus.collectAsState()
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var showCamera by remember { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? -> uri?.let { viewModel.analyzeImage(context, it) } }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) showCamera = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "Diagnostic Intelligence",
            subtitle = "Point the camera at a device or choose a photo. " +
                "Observations are on-device ML Kit results — never guesses.",
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassButton(text = "Choose photo", onClick = { pickImage.launch("image/*") })
            GlassButton(
                text = if (showCamera) "Hide camera" else "Use camera",
                onClick = {
                    if (showCamera) {
                        showCamera = false
                    } else if (ContextCompat.checkSelfPermission(
                            context, Manifest.permission.CAMERA,
                        ) == PackageManager.PERMISSION_GRANTED
                    ) {
                        showCamera = true
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                leadingIcon = Icons.Filled.CameraAlt,
            )
        }

        if (showCamera) {
            CameraPreview(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                onPreviewView = { previewView = it },
            )
            GlassButton(
                text = "Capture & analyse",
                onClick = {
                    previewView?.bitmap?.let { viewModel.analyzeBitmap(it) }
                },
            )
        }

        OutlinedTextField(
            value = uiState.symptomText,
            onValueChange = viewModel::setSymptomText,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("What is wrong? (optional)") },
            placeholder = { Text("e.g. the fan makes a grinding noise") },
            minLines = 2,
        )
        if (uiState.result != null) {
            GlassButton(text = "Re-analyse with this description", onClick = viewModel::rebuildReport)
        }

        if (uiState.isAnalyzing) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        uiState.error?.let { error ->
            Text(text = error, color = MaterialTheme.colorScheme.error)
        }

        val report = uiState.report
        if (report != null) {
            // 1 — Confirmed observations.
            GlassCard {
                SectionHeader(
                    title = "Confirmed observations",
                    subtitle = "What ML Kit actually detected, with confidence.",
                )
                if (report.observations.isEmpty()) {
                    Text(
                        text = "Nothing was detected with enough confidence.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                report.observations.forEach { observation ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(text = observation.text, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            observation.confidence?.let { ConfidenceBadge(confidence = it) }
                            Text(
                                text = observation.source,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 2 — Safety warnings.
            if (report.hazards.isNotEmpty()) {
                GlassCard {
                    SectionHeader(title = "Safety warnings")
                    report.hazards.forEach { hazard ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                tint = when (hazard.level) {
                                    DiagnosticsEngine.HazardLevel.DANGER -> MaterialTheme.colorScheme.error
                                    DiagnosticsEngine.HazardLevel.WARNING -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                                    DiagnosticsEngine.HazardLevel.CAUTION -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Column {
                                Text(
                                    text = "${hazard.level}: ${hazard.category}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = hazard.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }

            // 3 — AI hypothesis (gated on a configured provider).
            GlassCard {
                SectionHeader(title = "AI hypothesis")
                when (val status = report.aiStatus) {
                    DiagnosticsEngine.AiStatus.NotConfigured -> {
                        Text(
                            text = "No AI provider is configured. Connect one in Settings " +
                                "(provider + API key) for AI hypotheses. " +
                                "The generic steps below are general safety guidance only — " +
                                "they are not a diagnosis of this specific device.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    is DiagnosticsEngine.AiStatus.Configured -> {
                        if (report.aiHypothesis != null) {
                            Text(
                                text = report.aiHypothesis,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            Text(
                                text = "AI provider configured: ${status.providerDisplayName}. " +
                                    "Open the AI Assistant and ask about this diagnosis to get " +
                                    "an AI hypothesis based on the observations above. " +
                                    "Nothing here is an AI diagnosis yet.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            // 4 — Step-by-step checklist.
            GlassCard {
                SectionHeader(
                    title = "What to do next",
                    subtitle = "Tick each step off as you complete it.",
                )
                report.genericSteps.forEach { step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = step.id in uiState.checkedSteps,
                            onCheckedChange = { viewModel.toggleStep(step.id) },
                        )
                        Text(
                            text = step.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
