package com.rakibul.realityai.ui.history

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
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rakibul.realityai.data.memory.VisualMemory
import com.rakibul.realityai.ui.components.EmptyState
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader
import com.rakibul.realityai.ui.memory.MemoryViewModel
import com.rakibul.realityai.ui.memory.lastSeenText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * History timeline: every saved visual memory grouped by day, newest
 * first. Times are observation times ("Last seen …").
 */
@Composable
fun HistoryScreen(
    onOpenMemory: (String) -> Unit,
    viewModel: MemoryViewModel = hiltViewModel(),
) {
    val memories by viewModel.memories.collectAsState()
    val grouped = memories.groupBy { dayLabel(it.timestamp) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "History",
            subtitle = "Everything you have scanned, in order.",
        )

        if (memories.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.History,
                title = "Nothing scanned yet",
                message = "Your scans will appear here as a timeline, grouped by day.",
            )
            return@Column
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            grouped.forEach { (day, items) ->
                // Plain day header (not LazyListScope.stickyHeader: that API
                // is experimental and its import failed to resolve in CI).
                item(key = "header-$day") {
                    Text(
                        text = day,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )
                }
                items(items, key = { it.id }) { memory ->
                    HistoryRow(memory = memory, onClick = { onOpenMemory(memory.id) })
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(memory: VisualMemory, onClick: () -> Unit) {
    GlassCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = memory.title, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = timeLabel(memory.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = lastSeenText(memory.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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

private val dayFormat = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault())
private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

private fun dayLabel(millis: Long): String = dayFormat.format(Date(millis))
private fun timeLabel(millis: Long): String = timeFormat.format(Date(millis))
