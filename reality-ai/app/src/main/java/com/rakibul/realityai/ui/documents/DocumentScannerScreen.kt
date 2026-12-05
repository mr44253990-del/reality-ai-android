package com.rakibul.realityai.ui.documents

import android.Manifest
import android.content.Intent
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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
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
import com.rakibul.realityai.ui.common.CameraPreview
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.SectionHeader

/**
 * Document Scanner: capture a page with the camera (or pick a photo),
 * extract the text with on-device ML Kit OCR, edit it, then save it as a
 * memory/note or share the text.
 */
@Composable
fun DocumentScannerScreen(
    onSaved: (String) -> Unit,
    viewModel: DocumentScannerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var showCamera by remember { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? -> uri?.let { viewModel.scanImage(context, it) } }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) showCamera = true }

    val savedMemoryId = uiState.savedMemoryId
    androidx.compose.runtime.LaunchedEffect(savedMemoryId) {
        if (savedMemoryId != null) {
            viewModel.consumeSavedId()
            onSaved(savedMemoryId)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "Document Scanner",
            subtitle = "Scan a page and get editable text. OCR runs on-device.",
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
                    .height(280.dp),
                onPreviewView = { previewView = it },
            )
            GlassButton(
                text = "Capture page",
                onClick = { previewView?.bitmap?.let { viewModel.scanBitmap(it) } },
            )
        }

        if (uiState.isScanning) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        uiState.error?.let { error ->
            Text(text = error, color = MaterialTheme.colorScheme.error)
        }

        if (uiState.ocrText.isNotBlank() || uiState.bitmap != null) {
            OutlinedTextField(
                value = uiState.ocrText,
                onValueChange = viewModel::setOcrText,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Extracted text (editable)") },
                minLines = 8,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassButton(
                    text = "Save as memory",
                    onClick = viewModel::saveAsMemory,
                    enabled = uiState.ocrText.isNotBlank(),
                )
                GlassButton(
                    text = "Share text",
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, uiState.ocrText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share scanned text"))
                    },
                    enabled = uiState.ocrText.isNotBlank(),
                    leadingIcon = Icons.Filled.Share,
                )
            }
        }
    }
}
