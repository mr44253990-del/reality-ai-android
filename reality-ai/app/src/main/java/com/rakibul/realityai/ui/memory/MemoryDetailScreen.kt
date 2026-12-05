package com.rakibul.realityai.ui.memory

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.rakibul.realityai.data.memory.MemoryExport
import com.rakibul.realityai.ui.components.ConfidenceBadge
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.LoadingState
import com.rakibul.realityai.ui.components.SectionHeader
import java.io.File

/**
 * Memory detail: photo, labels, OCR text, editable note, export/share
 * and delete. The observation time is shown as "Last seen …" — the app
 * never claims the object is still there.
 */
@Composable
fun MemoryDetailScreen(
    onBack: () -> Unit,
    onLearnAbout: (String, String) -> Unit,
    viewModel: MemoryViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val memory by viewModel.detailMemory.collectAsState()
    var noteDraft by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val item = memory
    if (item == null) {
        LoadingState(message = "Loading memory…")
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = item.title,
            subtitle = lastSeenText(item.timestamp) +
                " · from ${item.source}",
        )

        if (item.imagePath != null) {
            AsyncImage(
                model = File(item.imagePath),
                contentDescription = item.title,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f),
            )
        }

        GlassCard {
            SectionHeader(title = "What was seen")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item.labels.take(8).forEach { label ->
                    AssistChip(onClick = { onLearnAbout(label, item.id) }, label = { Text(label) })
                }
            }
            if (item.confidence >= 0f) {
                ConfidenceBadge(confidence = item.confidence)
            }
            if (item.ocrText.isNotBlank()) {
                Text(
                    text = "Text found:",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(text = item.ocrText, style = MaterialTheme.typography.bodyMedium)
            }
            if (item.description.isNotBlank()) {
                Text(text = item.description, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                text = "This is where the object was last seen — not where it is now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        GlassCard {
            SectionHeader(title = "Your note")
            OutlinedTextField(
                value = noteDraft ?: item.userNote,
                onValueChange = { noteDraft = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Add a note about this memory…") },
                minLines = 2,
            )
            GlassButton(
                text = "Save note",
                onClick = {
                    viewModel.saveNote(item.id, noteDraft ?: item.userNote)
                    noteDraft = null
                },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassButton(
                text = "Share as text",
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, MemoryExport.toText(item))
                    }
                    context.startActivity(Intent.createChooser(intent, "Share memory"))
                },
                leadingIcon = Icons.Filled.Share,
            )
            GlassButton(
                text = "Share as JSON",
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, MemoryExport.toJson(item))
                    }
                    context.startActivity(Intent.createChooser(intent, "Share memory"))
                },
                leadingIcon = Icons.Filled.Share,
            )
        }

        GlassButton(
            text = "Delete this memory",
            onClick = { showDeleteConfirm = true },
            leadingIcon = Icons.Filled.Delete,
        )
        GlassButton(text = "Back", onClick = onBack)
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this memory?") },
            text = { Text("The saved photo and its labels will be removed from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.delete(item)
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}
