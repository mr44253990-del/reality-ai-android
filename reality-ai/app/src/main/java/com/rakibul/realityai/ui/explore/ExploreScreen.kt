package com.rakibul.realityai.ui.explore

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rakibul.realityai.navigation.Routes
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader

private data class ExploreFeature(
    val title: String,
    val description: String,
    val route: String,
    val icon: ImageVector,
    /** True when the feature is designed to work with no API key. */
    val worksOffline: Boolean,
)

/**
 * Hub listing all 20 Reality AI features. Each row navigates to its
 * route in [Routes]; rows whose module is still being built land on
 * that route's screen in the NavGraph.
 */
@Composable
fun ExploreScreen(
    onNavigate: (String) -> Unit,
) {
    val features = listOf(
        ExploreFeature("Reality Scanner", "Identify objects, text and places through the camera", Routes.SCANNER, Icons.Filled.CameraAlt, true),
        ExploreFeature("AI Assistant", "Ask questions about what the camera sees", Routes.ASSISTANT, Icons.Filled.Chat, false),
        ExploreFeature("Spatial World", "AR view of information placed in the real world", Routes.SPATIAL, Icons.Filled.ViewInAr, true),
        ExploreFeature("Memory", "Saved scans and notes, stored on-device", Routes.MEMORY, Icons.Filled.Memory, true),
        ExploreFeature("Image Intelligence", "Deep analysis of a photo you choose", Routes.IMAGE_INTELLIGENCE, Icons.Filled.Image, true),
        ExploreFeature("Translator", "Translate signs and speech in real time", Routes.TRANSLATOR, Icons.Filled.Translate, true),
        ExploreFeature("Diagnostics", "Check camera, sensors and device health", Routes.DIAGNOSTICS, Icons.Filled.Build, true),
        ExploreFeature("3D Model Viewer", "View scanned objects as 3D models", Routes.MODEL_VIEWER, Icons.Filled.ViewInAr, true),
        ExploreFeature("Document Scanner", "Scan pages and extract their text", Routes.DOCUMENT_SCANNER, Icons.Filled.Description, true),
        ExploreFeature("History", "Everything you have scanned, in order", Routes.HISTORY, Icons.Filled.History, true),
        ExploreFeature("Learning", "Learn about the things you scan", Routes.LEARNING, Icons.Filled.School, false),
        ExploreFeature("Knowledge Graph", "How the things you know connect", Routes.KNOWLEDGE_GRAPH, Icons.Filled.Hub, true),
        ExploreFeature("AI Agents", "Agents that work on tasks for you", Routes.AGENTS, Icons.Filled.SmartToy, false),
        ExploreFeature("Local Database", "Browse what is stored on this device", Routes.DATABASE, Icons.Filled.Storage, true),
        ExploreFeature("Live Stream Watch", "Understand a live video stream", Routes.ASSISTANT, Icons.Filled.LiveTv, false),
        ExploreFeature("File Understanding", "Ask questions about any file", Routes.ASSISTANT, Icons.Filled.Folder, false),
        ExploreFeature("Voice Interaction", "Talk to the assistant hands-free", Routes.ASSISTANT, Icons.Filled.Mic, false),
        ExploreFeature("Offline Mode", "On-device features with no network at all", Routes.SETTINGS, Icons.Filled.Lock, true),
        ExploreFeature("Privacy and Keys", "Your API keys, stored encrypted on-device", Routes.SETTINGS, Icons.Filled.Lock, true),
        ExploreFeature("Provider Settings", "Choose provider, model and base URL", Routes.SETTINGS, Icons.Filled.Settings, true),
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(
                modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SectionHeader(
                    title = "Explore",
                    subtitle = "All 20 Reality AI features. " +
                        "Items marked Offline work with no API key.",
                )
            }
        }
        items(features) { feature ->
            GlassCard(
                modifier = Modifier.clickable { onNavigate(feature.route) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = feature.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = feature.title,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = feature.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = if (feature.worksOffline) "Offline" else "Needs key",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (feature.worksOffline) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
        item { Column(modifier = Modifier.padding(bottom = 20.dp)) {} }
    }
}
