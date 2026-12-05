package com.rakibul.realityai.ui.agents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rakibul.realityai.domain.agents.AgentRole
import com.rakibul.realityai.domain.agents.AgentRunResult
import com.rakibul.realityai.domain.agents.AgentStatus
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader

/**
 * Multi-agent workspace: the eight real agent modules, keyword routing
 * when no agents are picked, sequential runs with a step limit and a
 * per-agent timeout, and per-agent status/results. Research and
 * translation honestly report "needs provider" when none is configured;
 * automation only runs approved local actions and needs the confirmation
 * box ticked before it schedules anything.
 */
@Composable
fun AgentsScreen(viewModel: AgentsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "AI Agents",
            subtitle = "One task, eight specialist agents. Pick agents or leave all off to auto-route.",
        )
        OutlinedTextField(
            value = state.task,
            onValueChange = viewModel::onTaskChange,
            label = { Text("Task for the agents") },
            placeholder = { Text("e.g. Remember that my keys are on the shelf") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
            maxLines = 3,
        )
        Text(
            text = "Agents (none selected = auto-route by keywords):",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AgentRole.entries.chunked(4).forEach { row ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { role ->
                        FilterChip(
                            selected = role in state.selectedRoles,
                            onClick = { viewModel.toggleRole(role) },
                            label = { Text(role.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = state.automationConfirmed,
                onCheckedChange = viewModel::onAutomationConfirmedChange,
            )
            Text(
                text = "I confirm automation actions (e.g. scheduling reminders).",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton(
                text = if (state.running) "Running…" else "Run task",
                enabled = state.task.isNotBlank() && !state.running,
                onClick = viewModel::runTask,
            )
            GlassButton(text = "Clear results", onClick = viewModel::clearResults)
        }
        Text(
            text = "Limits: max ${com.rakibul.realityai.domain.agents.AgentOrchestrator.DEFAULT_MAX_STEPS} steps, " +
                "${com.rakibul.realityai.domain.agents.AgentOrchestrator.DEFAULT_TIMEOUT_MS / 1000}s per agent. " +
                "Agents run one after another.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.results, key = { it.role }) { result ->
                AgentResultCard(result = result)
            }
        }
    }
}

@Composable
private fun AgentResultCard(result: AgentRunResult) {
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = result.role.name.lowercase().replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = when (result.status) {
                    AgentStatus.PENDING -> "Pending"
                    AgentStatus.RUNNING -> "Running…"
                    AgentStatus.SUCCEEDED -> "Done (${result.durationMs} ms)"
                    AgentStatus.FAILED -> "Failed"
                    AgentStatus.SKIPPED -> "Skipped"
                    AgentStatus.TIMEOUT -> "Timed out"
                },
                style = MaterialTheme.typography.labelMedium,
                color = when (result.status) {
                    AgentStatus.SUCCEEDED -> MaterialTheme.colorScheme.primary
                    AgentStatus.FAILED, AgentStatus.TIMEOUT -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        result.output?.let { output ->
            Text(text = output.summary, style = MaterialTheme.typography.bodyMedium)
            if (output.details.isNotBlank()) {
                Text(
                    text = output.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        result.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
