package com.rakibul.realityai.ui.image

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.rakibul.realityai.data.vision.VisualSimilarity
import com.rakibul.realityai.ui.common.DetectionOverlay
import com.rakibul.realityai.ui.components.ConfidenceBadge
import com.rakibul.realityai.ui.components.EmptyState
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader

/**
 * Static image analysis: pick a photo, see ML Kit labels / objects / OCR
 * text, a colour summary, and which saved memories it most resembles
 * (label + colour similarity). A second image can be compared side by side
 * with a label diff.
 */
@Composable
fun ImageIntelligenceScreen(
    onOpenMemory: (String) -> Unit,
    onLearnAbout: (String) -> Unit,
    viewModel: ImageIntelligenceViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    val pickFirst = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? -> uri?.let { viewModel.analyzeFirst(context, it) } }
    val pickSecond = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? -> uri?.let { viewModel.analyzeSecond(context, it) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "Image Intelligence",
            subtitle = "Deep on-device analysis of a photo you choose.",
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassButton(text = "Choose image", onClick = { pickFirst.launch("image/*") })
            if (uiState.firstResult != null) {
                GlassButton(text = "Compare…", onClick = { pickSecond.launch("image/*") })
            }
        }

        if (uiState.isAnalyzing) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        uiState.error?.let { error ->
            Text(text = error, color = MaterialTheme.colorScheme.error)
        }
        uiState.savedMessage?.let { message ->
            Text(text = message, color = MaterialTheme.colorScheme.primary)
        }

        val firstBitmap = uiState.firstBitmap
        val firstResult = uiState.firstResult
        if (firstBitmap == null || firstResult == null) {
            EmptyState(
                icon = Icons.Filled.Image,
                title = "No image yet",
                message = "Choose a photo from your gallery. It is analysed on your phone — labels, objects, text and colours.",
            )
            return@Column
        }

        // Photo with overlay boxes.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(firstBitmap.width.toFloat() / firstBitmap.height.toFloat()),
        ) {
            AsyncImage(
                model = uiState.firstUri,
                contentDescription = "Chosen image",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            DetectionOverlay(result = firstResult, modifier = Modifier.fillMaxSize())
        }

        GlassCard {
            SectionHeader(title = "What is in the photo")
            if (firstResult.labels.isEmpty() && firstResult.objects.isEmpty()) {
                Text(
                    text = "No objects or labels were recognised with enough confidence.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(firstResult.labels.take(10)) { label ->
                    AssistChip(
                        onClick = { onLearnAbout(label.text) },
                        label = { Text(label.text) },
                        trailingIcon = { ConfidenceBadge(confidence = label.confidence) },
                    )
                }
            }
            if (firstResult.ocrText.isNotBlank()) {
                Text(
                    text = "Text found:",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = firstResult.ocrText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            uiState.firstColors?.let { colors ->
                Text(
                    text = "Colours — mostly ${if (colors.isMostlyDark) "dark" else "bright"} " +
                        "(${(colors.brightness * 100).toInt()}% brightness)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colors.dominantColors.forEach { color ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(color.argb)),
                            )
                            Text(
                                text = color.hex,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
            GlassButton(
                text = "Save to memory",
                onClick = viewModel::saveFirstToMemory,
            )
        }

        // Similar saved memories.
        if (uiState.similarMemories.isNotEmpty()) {
            GlassCard {
                SectionHeader(
                    title = "Similar saved memories",
                    subtitle = "Label + colour similarity (not a neural embedding). " +
                        "Tap a memory to open it.",
                )
                uiState.similarMemories.forEach { (memory, score) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMemory(memory.id) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = memory.title,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${(score.combined * 100).toInt()}% similar",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Image comparison.
        val secondBitmap = uiState.secondBitmap
        val secondResult = uiState.secondResult
        if (secondBitmap != null && secondResult != null) {
            val diff = VisualSimilarity.labelDiff(
                firstResult.labels.map { it.text }.toSet(),
                secondResult.labels.map { it.text }.toSet(),
            )
            val combined = VisualSimilarity.compare(
                firstResult.labels.map { it.text }.toSet(),
                secondResult.labels.map { it.text }.toSet(),
                uiState.firstColors?.histogram,
                com.rakibul.realityai.data.vision.ColorAnalysis.summarize(secondBitmap).histogram,
            )
            GlassCard {
                SectionHeader(
                    title = "Comparison",
                    subtitle = "Overall label + colour similarity: " +
                        "${(combined.combined * 100).toInt()}%",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AsyncImage(
                        model = uiState.firstUri,
                        contentDescription = "First image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                    )
                    AsyncImage(
                        model = uiState.secondUri,
                        contentDescription = "Second image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                    )
                }
                LabelDiffSection("In both photos", diff.inBoth)
                LabelDiffSection("Only in the first photo", diff.onlyInFirst)
                LabelDiffSection("Only in the second photo", diff.onlyInSecond)
                GlassButton(text = "Clear comparison", onClick = viewModel::clearComparison)
            }
        }
    }
}

@Composable
private fun LabelDiffSection(title: String, labels: List<String>) {
    if (labels.isEmpty()) return
    Text(text = title, style = MaterialTheme.typography.titleMedium)
    Text(
        text = labels.joinToString(", "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
