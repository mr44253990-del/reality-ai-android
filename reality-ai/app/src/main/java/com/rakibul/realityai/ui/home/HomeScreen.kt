package com.rakibul.realityai.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.text.format.DateFormat
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rakibul.realityai.navigation.Routes
import com.rakibul.realityai.ui.components.ConfidenceBadge
import com.rakibul.realityai.ui.components.EmptyState
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader
import java.util.Date

@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val memoryCount by viewModel.memoryCount.collectAsState()
    val recentMemories by viewModel.recentMemories.collectAsState()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Reality AI",
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Understand the physical world around you.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Hero: the Reality Scanner is the app's primary action.
        GlassCard {
            SectionHeader(
                title = "Reality Scanner",
                subtitle = "Point the camera at the physical world to identify, " +
                    "measure and understand what is in front of you.",
            )
            GlassButton(
                text = "Start scanning",
                onClick = { onNavigate(Routes.SCANNER) },
                leadingIcon = Icons.Filled.CameraAlt,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                text = "On-device scanning works offline. Cloud features need an API key in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        // Quick actions.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickActionCard(
                title = "Assistant",
                subtitle = "Ask about what you see",
                onClick = { onNavigate(Routes.ASSISTANT) },
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Chat,
            )
            QuickActionCard(
                title = "Spatial",
                subtitle = "AR world around you",
                onClick = { onNavigate(Routes.SPATIAL) },
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.ViewInAr,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickActionCard(
                title = "Memory",
                subtitle = "$memoryCount saved",
                onClick = { onNavigate(Routes.MEMORY) },
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Memory,
            )
            QuickActionCard(
                title = "Explore",
                subtitle = "All 20 features",
                onClick = { onNavigate(Routes.EXPLORE) },
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Explore,
            )
        }

        // Recent memories, read from the real on-device Room database.
        SectionHeader(
            title = "Recent memories",
            subtitle = if (memoryCount == 0) {
                "Nothing saved yet — scans you save will appear here."
            } else {
                "$memoryCount saved on this device"
            },
        )
        if (recentMemories.isEmpty()) {
            GlassCard {
                EmptyState(
                    icon = Icons.Filled.Memory,
                    title = "No memories yet",
                    message = "Save something from the scanner and it will show up here, stored only on this device.",
                )
            }
        } else {
            recentMemories.forEach { item ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = DateFormat.format("dd MMM yyyy", Date(item.createdAt)).toString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ConfidenceBadge(confidence = item.confidence)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    GlassCard(
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
