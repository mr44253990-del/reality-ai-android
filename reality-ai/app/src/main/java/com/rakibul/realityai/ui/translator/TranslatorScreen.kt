package com.rakibul.realityai.ui.translator

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.rakibul.realityai.domain.translation.LanguageOption
import com.rakibul.realityai.domain.translation.ModelDownloadState
import com.rakibul.realityai.ui.common.CameraPreview
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader

/**
 * Visual Translator: type or speak text, or point the camera at a sign —
 * ML Kit identifies the language and translates on-device. Translation
 * models download once (needs internet) and then work offline.
 */
@Composable
fun TranslatorScreen(
    viewModel: TranslatorViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.refreshModelState() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) viewModel.startListening() }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) viewModel.setLiveOcrEnabled(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "Visual Translator",
            subtitle = "On-device translation — models download once, then work offline.",
        )

        // Language pickers.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanguageDropdown(
                label = "From",
                options = viewModel.supportedLanguages,
                selectedCode = uiState.sourceLang,
                onSelect = viewModel::setSourceLang,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = viewModel::swapLanguages) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap languages")
            }
            LanguageDropdown(
                label = "To",
                options = viewModel.supportedLanguages.filter { it.code != "auto" },
                selectedCode = uiState.targetLang,
                onSelect = viewModel::setTargetLang,
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = when (val state = uiState.modelState) {
                ModelDownloadState.Ready -> "Translation model ready — works offline."
                ModelDownloadState.Downloading -> "Downloading translation model… (needs internet this once)"
                ModelDownloadState.NotDownloaded ->
                    "Translation model not downloaded yet — first translation needs internet."
                is ModelDownloadState.Failed -> "Model download failed: ${state.message}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = uiState.sourceText,
            onValueChange = viewModel::setSourceText,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Text to translate") },
            minLines = 3,
            trailingIcon = {
                IconButton(onClick = {
                    if (uiState.isListening) {
                        viewModel.stopListening()
                    } else if (ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                    ) {
                        viewModel.startListening()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }) {
                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = "Voice input",
                        tint = if (uiState.isListening) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            },
        )
        if (uiState.isListening) {
            Text(
                text = "Listening… speak now.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        uiState.identifiedLang?.let { tag ->
            Text(
                text = "Detected language: ${viewModel.languageDisplayName(tag)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        GlassButton(
            text = if (uiState.isTranslating) "Translating…" else "Translate",
            onClick = viewModel::translate,
            enabled = uiState.sourceText.isNotBlank() && !uiState.isTranslating,
        )
        if (uiState.isTranslating) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        }

        if (uiState.translatedText.isNotBlank()) {
            GlassCard {
                SectionHeader(title = "Translation")
                Text(
                    text = uiState.translatedText,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton(
                        text = if (uiState.isSpeaking) "Stop" else "Listen",
                        onClick = {
                            if (uiState.isSpeaking) viewModel.stopSpeaking()
                            else viewModel.speakTranslation()
                        },
                        enabled = uiState.ttsReady,
                        leadingIcon = Icons.Filled.VolumeUp,
                    )
                }
                if (!uiState.ttsReady) {
                    Text(
                        text = "Text-to-speech is still starting…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        uiState.error?.let { error ->
            Text(text = error, color = MaterialTheme.colorScheme.error)
        }

        // Live camera OCR mode.
        GlassCard {
            SectionHeader(
                title = "Camera OCR",
                subtitle = "Point the camera at a sign — recognised text appears below, ready to translate.",
            )
            if (!uiState.liveOcrEnabled) {
                GlassButton(
                    text = "Start camera OCR",
                    onClick = {
                        if (ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            viewModel.setLiveOcrEnabled(true)
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    leadingIcon = Icons.Filled.CameraAlt,
                )
            } else {
                CameraPreview(
                    analyzer = viewModel.liveOcrAnalyzer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .padding(bottom = 8.dp),
                )
                if (uiState.liveOcrText.isNotBlank()) {
                    Text(
                        text = uiState.liveOcrText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    GlassButton(
                        text = "Use this text",
                        onClick = viewModel::useLiveOcrText,
                    )
                } else {
                    Text(
                        text = "Point the camera at printed text…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                GlassButton(
                    text = "Stop camera",
                    onClick = { viewModel.setLiveOcrEnabled(false) },
                )
            }
        }
    }
}

// Plain DropdownMenu instead of ExposedDropdownMenuBox: the
// ExposedDropdownMenu / menuAnchor symbols do not resolve against the
// Material3 version from Compose BOM 2024.09.00 in CI (run 47488566609).
// A read-only field + click catcher + DropdownMenu behaves the same.
@Composable
private fun LanguageDropdown(
    label: String,
    options: List<LanguageOption>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = options.firstOrNull { it.code == selectedCode }
        ?: options.firstOrNull()
    Box(modifier = modifier) {
        OutlinedTextField(
            value = selected?.displayName ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
        )
        // Transparent click catcher over the read-only field.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.displayName) },
                    onClick = {
                        onSelect(option.code)
                        expanded = false
                    },
                )
            }
        }
    }
}
