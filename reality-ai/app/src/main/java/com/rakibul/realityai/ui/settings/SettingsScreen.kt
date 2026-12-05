package com.rakibul.realityai.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rakibul.realityai.domain.model.AiProvider
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader

/**
 * Provider / model / base-URL configuration. Keys are entered here and
 * saved encrypted on-device only — nothing is hard-coded, and the key
 * value is never displayed back in plain text.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    var providerExpanded by remember { mutableStateOf(false) }
    var modelText by remember(settings.model) { mutableStateOf(settings.model) }
    var baseUrlText by remember(settings.baseUrl) { mutableStateOf(settings.baseUrl) }
    var apiKeyText by remember { mutableStateOf("") }
    var apiKeyVisible by remember { mutableStateOf(false) }
    var keySavedMessage by remember { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionHeader(
            title = "Settings",
            subtitle = "Choose how Reality AI connects. Everything on this " +
                "screen is stored only on this device.",
        )

        GlassCard {
            SectionHeader(title = "AI provider")
            // Plain DropdownMenu instead of ExposedDropdownMenuBox: the
            // ExposedDropdownMenu / menuAnchor symbols do not resolve
            // against the Material3 version from Compose BOM 2024.09.00
            // in CI (run 47488566609). Same behaviour, stable APIs.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                OutlinedTextField(
                    value = AiProvider.displayName(settings.provider),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Provider") },
                    trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { providerExpanded = true },
                )
                DropdownMenu(
                    expanded = providerExpanded,
                    onDismissRequest = { providerExpanded = false },
                ) {
                    AiProvider.all.forEach { provider ->
                        DropdownMenuItem(
                            text = { Text(AiProvider.displayName(provider)) },
                            onClick = {
                                viewModel.updateProvider(provider)
                                providerExpanded = false
                            },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = modelText,
                onValueChange = { modelText = it },
                label = { Text("Model (optional)") },
                placeholder = { Text("e.g. gemini-2.0-flash") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
            OutlinedTextField(
                value = baseUrlText,
                onValueChange = { baseUrlText = it },
                label = { Text("Base URL (OpenAI-compatible / Ollama)") },
                placeholder = { Text("https://api.example.com/v1") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
            GlassButton(
                text = "Save provider settings",
                onClick = {
                    viewModel.updateModel(modelText)
                    viewModel.updateBaseUrl(baseUrlText)
                    keySavedMessage = "Provider settings saved on this device."
                },
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        GlassCard {
            SectionHeader(
                title = "API key",
                subtitle = "Saved encrypted with the Android KeyStore. " +
                    "It is never shown again and never leaves this device except " +
                    "in requests to the provider you chose.",
            )
            OutlinedTextField(
                value = apiKeyText,
                onValueChange = { apiKeyText = it },
                label = { Text("API key") },
                placeholder = {
                    Text(if (settings.hasApiKey) "A key is saved — enter a new one to replace it" else "Paste your key here")
                },
                singleLine = true,
                visualTransformation = if (apiKeyVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                        Icon(
                            imageVector = if (apiKeyVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (apiKeyVisible) "Hide API key" else "Show API key",
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassButton(
                    text = "Save key",
                    onClick = {
                        if (apiKeyText.isNotBlank()) {
                            viewModel.saveApiKey(apiKeyText)
                            apiKeyText = ""
                            keySavedMessage = "API key saved encrypted on this device."
                        }
                    },
                    enabled = apiKeyText.isNotBlank(),
                )
                GlassButton(
                    text = "Remove key",
                    onClick = {
                        viewModel.clearApiKey()
                        apiKeyText = ""
                        keySavedMessage = "API key removed."
                    },
                    enabled = settings.hasApiKey,
                )
            }
            if (keySavedMessage != null) {
                Text(
                    text = keySavedMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Text(
                text = "Key saved: ${if (settings.hasApiKey) "yes" else "no"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        GlassCard {
            SectionHeader(title = "What works offline, what needs a key")
            Text(
                text = "Works offline (no key): Reality Scanner on-device detection, " +
                    "Memory, Local Database, Knowledge Graph, Document Scanner, Diagnostics.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text = "Needs an API key: cloud AI Assistant answers, cloud translation, " +
                    "cloud learning and agents. Choose a provider above and save its key.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "Offline only", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = settings.offlineOnly,
                    onCheckedChange = { viewModel.updateOfflineOnly(it) },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "On-device models", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = settings.onDeviceModelsEnabled,
                    onCheckedChange = { viewModel.updateOnDeviceModelsEnabled(it) },
                )
            }
        }

        GlassCard {
            SectionHeader(title = "About")
            Text(
                text = "Reality AI 1.0.0 — physical-world intelligence. " +
                    "Your scans, memories and keys stay on this device unless you choose a cloud provider.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
