package com.rakibul.realityai.ui.learning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rakibul.realityai.ui.components.EmptyState
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader

/**
 * AI Learning Mode: a learning card for a scanned object — what it is,
 * how it works, something to try. On-device cards are hand-written facts.
 * When no AI provider is configured, the screen says plainly that full
 * explanations need one (Settings → provider + API key).
 */
@Composable
fun LearningScreen(
    onOpenScanner: () -> Unit,
    onOpenMemory: (String) -> Unit,
    viewModel: LearningViewModel = hiltViewModel(),
) {
    val aiConfigured by viewModel.aiConfigured.collectAsState()
    val memory by viewModel.memory.collectAsState()
    val card = viewModel.card

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "Learning Mode",
            subtitle = "Learn about the things you scan.",
        )

        if (card == null) {
            EmptyState(
                icon = Icons.Filled.School,
                title = "Nothing to learn about yet",
                message = "Scan something with the Reality Scanner, then tap a label " +
                    "to open its learning card here.",
                actionLabel = "Open scanner",
                onAction = onOpenScanner,
            )
            return@Column
        }

        GlassCard {
            SectionHeader(title = card.title)
            if (viewModel.isGenericCard) {
                Text(
                    text = "This is a short on-device note — no detailed lesson is stored for this yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "What it is",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(text = card.whatItIs, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "How it works",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(text = card.howItWorks, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "Try this",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(text = card.tryThis, style = MaterialTheme.typography.bodyMedium)
        }

        GlassCard {
            SectionHeader(title = "Go deeper with AI")
            if (aiConfigured) {
                Text(
                    text = "An AI provider is configured. Open the AI Assistant and ask " +
                        "it anything about \"${card.title}\" for a full explanation.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(
                    text = "Connect an AI provider in Settings (provider + API key) " +
                        "for full explanations, quizzes and follow-up questions about " +
                        "what you scan. The card above is all the on-device lesson for now.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        memory?.let { item ->
            GlassButton(
                text = "View the saved memory",
                onClick = { onOpenMemory(item.id) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
