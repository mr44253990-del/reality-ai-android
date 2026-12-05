package com.rakibul.realityai.ui.memory

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.rakibul.realityai.data.memory.VisualMemory
import com.rakibul.realityai.ui.components.EmptyState
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader
import java.io.File

/**
 * Visual memory list with keyword + label search. Times are shown as
 * "Last seen …" — never as the object's current location.
 */
@Composable
fun MemoryListScreen(
    onOpenMemory: (String) -> Unit,
    onOpenHistory: () -> Unit,
    viewModel: MemoryViewModel = hiltViewModel(),
) {
    val memories by viewModel.memories.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val labelFilter by viewModel.labelFilter.collectAsState()
    val allLabels by viewModel.allLabels.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeader(
                title = "Visual Memory",
                subtitle = "What the scanner has seen, saved on-device.",
            )
            GlassButton(
                text = "History",
                onClick = onOpenHistory,
                leadingIcon = Icons.Filled.History,
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = viewModel::setSearchQuery,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search by keyword or label…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
        )

        if (allLabels.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = { viewModel.setLabelFilter(null) },
                        label = { Text("All") },
                    )
                }
                items(allLabels) { label ->
                    AssistChip(
                        onClick = {
                            viewModel.setLabelFilter(if (labelFilter == label) null else label)
                        },
                        label = { Text(label) },
                    )
                }
            }
        }

        if (memories.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Memory,
                title = "No memories yet",
                message = if (query.isBlank() && labelFilter == null) {
                    "Scan something with the Reality Scanner or analyse a photo — it will be saved here."
                } else {
                    "Nothing matches that search. Try a different keyword or clear the label filter."
                },
            )
            return@Column
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(memories, key = { it.id }) { memory ->
                MemoryRow(memory = memory, onClick = { onOpenMemory(memory.id) })
            }
        }
    }
}

@Composable
private fun MemoryRow(memory: VisualMemory, onClick: () -> Unit) {
    GlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (memory.imagePath != null) {
                AsyncImage(
                    model = File(memory.imagePath),
                    contentDescription = memory.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = memory.title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = lastSeenText(memory.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (memory.labels.isNotEmpty()) {
                    Text(
                        text = memory.labels.take(4).joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** "Last seen 5 min ago" — observation time, never a current location. */
fun lastSeenText(timestampMillis: Long): String {
    val relative = DateUtils.getRelativeTimeSpanString(
        timestampMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    )
    return "Last seen $relative"
}
