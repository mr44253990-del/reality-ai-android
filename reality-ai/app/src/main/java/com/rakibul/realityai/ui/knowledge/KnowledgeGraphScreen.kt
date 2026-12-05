package com.rakibul.realityai.ui.knowledge

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rakibul.realityai.data.knowledge.KnowledgeGraphRepository
import com.rakibul.realityai.data.local.KnowledgeNode
import com.rakibul.realityai.ui.components.EmptyState
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Knowledge graph: nodes on a circle, edges as labelled lines, tap a node
 * for details. AI summaries are generated only when a provider is
 * configured; otherwise the button reports "summary unavailable".
 */
@Composable
fun KnowledgeGraphScreen(viewModel: KnowledgeGraphViewModel = hiltViewModel()) {
    val nodes by viewModel.nodes.collectAsState(initial = emptyList())
    val edges by viewModel.edges.collectAsState(initial = emptyList())
    val selectedNodeId by viewModel.selectedNodeId.collectAsState()
    val edgeFromId by viewModel.edgeFromId.collectAsState()
    val edgeToId by viewModel.edgeToId.collectAsState()
    val relation by viewModel.relation.collectAsState()
    val message by viewModel.message.collectAsState()
    val summary by viewModel.summary.collectAsState()
    val summaryLoading by viewModel.summaryLoading.collectAsState()

    var newLabel by remember { mutableStateOf("") }
    var newKind by remember { mutableStateOf("concept") }
    var canvasWidth by remember { mutableStateOf(0) }
    var canvasHeight by remember { mutableStateOf(0) }
    val textMeasurer = rememberTextMeasurer()

    val selectedNode = nodes.find { it.id == selectedNodeId }
    val positions = nodePositions(nodes, canvasWidth, canvasHeight)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "Knowledge Graph",
            subtitle = "What the app has learned, and how things relate. Tap a node for details.",
        )

        if (nodes.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Share,
                title = "Graph is empty",
                message = "Add your first node below, or save a memory from the Assistant.",
            )
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .onSizeChanged { canvasWidth = it.width; canvasHeight = it.height }
                    .pointerInput(positions) {
                        detectTapGestures { tap ->
                            val hit = positions.entries.minByOrNull { (_, position) ->
                                (position - tap).getDistance()
                            }?.takeIf { (_, position) -> (position - tap).getDistance() < 90f }
                            viewModel.selectNode(hit?.key)
                        }
                    },
            ) {
                val nodeColor = Color(0xFF2DD4BF)
                val edgeColor = Color.Gray
                edges.forEach { edge ->
                    val from = positions[edge.fromNodeId]
                    val to = positions[edge.toNodeId]
                    if (from != null && to != null) {
                        drawLine(edgeColor, from, to, strokeWidth = 3f)
                        val mid = Offset((from.x + to.x) / 2f, (from.y + to.y) / 2f)
                        drawText(
                            textMeasurer = textMeasurer,
                            text = edge.relation,
                            topLeft = mid,
                        )
                    }
                }
                positions.forEach { (id, position) ->
                    val node = nodes.find { it.id == id } ?: return@forEach
                    drawCircle(
                        color = if (id == selectedNodeId) Color(0xFF14B8A6) else nodeColor,
                        radius = if (id == selectedNodeId) 44f else 34f,
                        center = position,
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = node.label.take(12),
                        topLeft = Offset(position.x - 30f, position.y + 48f),
                    )
                }
            }
            Text(
                text = "${nodes.size} node(s), ${edges.size} edge(s). Tap a node to select it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        selectedNode?.let { node ->
            GlassCard {
                SectionHeader(title = node.label, subtitle = "Kind: ${node.kind}")
                if (node.summary.isNotBlank()) {
                    Text(text = node.summary, style = MaterialTheme.typography.bodyMedium)
                }
                val related = edges.filter { it.fromNodeId == node.id || it.toNodeId == node.id }
                if (related.isNotEmpty()) {
                    Text(
                        text = "Relations:",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    related.forEach { edge ->
                        val otherId = if (edge.fromNodeId == node.id) edge.toNodeId else edge.fromNodeId
                        val other = nodes.find { it.id == otherId }?.label ?: "(deleted node)"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (edge.fromNodeId == node.id) {
                                    "${node.label} --${edge.relation}--> $other"
                                } else {
                                    "$other --${edge.relation}--> ${node.label}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            GlassButton(
                                text = "Delete edge",
                                leadingIcon = Icons.Filled.Delete,
                                onClick = { viewModel.deleteEdge(edge) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton(
                        text = "Set as From",
                        onClick = { viewModel.setEdgeFrom(node.id) },
                    )
                    GlassButton(
                        text = "Set as To",
                        onClick = { viewModel.setEdgeTo(node.id) },
                    )
                }
                GlassButton(
                    text = if (summaryLoading) "Summarizing…" else "Generate AI summary",
                    enabled = !summaryLoading,
                    onClick = { viewModel.generateSummary(node) },
                )
                summary?.let { summaryText ->
                    Text(text = summaryText, style = MaterialTheme.typography.bodyMedium)
                }
                GlassButton(
                    text = "Delete node",
                    leadingIcon = Icons.Filled.Delete,
                    onClick = { viewModel.deleteSelectedNode(node) },
                )
            }
        }

        message?.let { messageText ->
            Text(
                text = messageText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        GlassCard {
            SectionHeader(title = "Add a node")
            OutlinedTextField(
                value = newLabel,
                onValueChange = { newLabel = it },
                label = { Text("Label") },
                placeholder = { Text("e.g. Front door key") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = newKind,
                onValueChange = { newKind = it },
                label = { Text("Kind") },
                placeholder = { Text("object, place, person, concept…") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            GlassButton(
                text = "Add node",
                enabled = newLabel.isNotBlank(),
                onClick = {
                    viewModel.addNode(newLabel, newKind)
                    newLabel = ""
                },
            )
        }

        GlassCard {
            SectionHeader(title = "Add a relation")
            Text(
                text = "From: ${nodes.find { it.id == edgeFromId }?.label ?: "(not set)"}   " +
                    "To: ${nodes.find { it.id == edgeToId }?.label ?: "(not set)"}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KnowledgeGraphRepository.RELATIONS.forEach { candidate ->
                    FilterChip(
                        selected = relation == candidate,
                        onClick = { viewModel.setRelation(candidate) },
                        label = { Text(candidate) },
                    )
                }
            }
            GlassButton(
                text = "Add edge",
                enabled = edgeFromId != null && edgeToId != null,
                onClick = viewModel::addEdge,
            )
        }
    }
}

/** Deterministic circle layout: node i sits at angle 2*pi*i/n. */
fun nodePositions(
    nodes: List<KnowledgeNode>,
    widthPx: Int,
    heightPx: Int,
): Map<String, Offset> {
    if (nodes.isEmpty() || widthPx <= 0 || heightPx <= 0) return emptyMap()
    val centerX = widthPx / 2f
    val centerY = heightPx / 2f
    val radius = min(widthPx, heightPx) / 2f - 70f
    if (nodes.size == 1) return mapOf(nodes[0].id to Offset(centerX, centerY))
    return nodes.mapIndexed { index, node ->
        val angle = 2 * PI * index / nodes.size - PI / 2
        node.id to Offset(
            centerX + (radius * cos(angle)).toFloat(),
            centerY + (radius * sin(angle)).toFloat(),
        )
    }.toMap()
}
