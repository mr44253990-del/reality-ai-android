package com.rakibul.realityai.ui.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.rakibul.realityai.data.local.ChatMessage
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader
import java.util.Locale

/**
 * AI Assistant chat: text input, voice input (SpeechRecognizer), voice
 * output (TTS), camera-context attachment, follow-up questions from
 * history, and user-visible tool-call records. With no provider/key it
 * says so and still offers on-device help — it never fakes a cloud answer.
 */
@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel = hiltViewModel(),
    onNavigateToSettings: () -> Unit = {},
    onNavigateToScanner: () -> Unit = {},
) {
    val messages by viewModel.messages.collectAsState(initial = emptyList())
    val sending by viewModel.sending.collectAsState()
    val providerStatus by viewModel.providerStatus.collectAsState()
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var attachContext by remember { mutableStateOf(false) }
    var speakReplies by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Text-to-speech for voice output. NOTE: the init callback cannot refer
    // to `tts` itself (the value is still being created), so the engine is
    // captured through a holder first.
    val ttsHolder = remember { arrayOfNulls<TextToSpeech>(1) }
    val tts = remember {
        TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                try {
                    ttsHolder[0]?.language = Locale.US
                } catch (_: Exception) {
                    // Engine keeps its default language.
                }
            }
        }.also { ttsHolder[0] = it }
    }
    DisposableEffect(Unit) {
        onDispose {
            try {
                tts.stop()
                tts.shutdown()
            } catch (_: Exception) {
            }
        }
    }
    // Speak each new assistant reply when voice output is on.
    val lastAssistant = messages.lastOrNull { it.role == "assistant" }
    LaunchedEffect(lastAssistant?.id, speakReplies) {
        if (speakReplies && lastAssistant != null) {
            try {
                @Suppress("DEPRECATION")
                tts.speak(lastAssistant.content, TextToSpeech.QUEUE_FLUSH, null, "reality-ai-reply")
            } catch (_: Exception) {
            }
        }
    }

    // Speech recognition for voice input.
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            try {
                speechRecognizer?.destroy()
            } catch (_: Exception) {
            }
        }
    }
    var audioGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> audioGranted = granted }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = "AI Assistant",
            subtitle = "Ask about what the camera sees, your memories, or anything else.",
        )
        GlassCard {
            Text(text = providerStatus, style = MaterialTheme.typography.bodyMedium)
            GlassButton(text = "Open provider settings", onClick = onNavigateToSettings)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = attachContext, onCheckedChange = { attachContext = it })
                Text("Attach camera context", style = MaterialTheme.typography.bodyMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = speakReplies, onCheckedChange = { speakReplies = it })
                Text("Speak replies", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton(text = "Open scanner", onClick = onNavigateToScanner)
            GlassButton(
                text = "Search memory",
                enabled = input.isNotBlank(),
                onClick = { viewModel.searchMemoryNow(input) },
            )
            GlassButton(text = "Clear chat", onClick = viewModel::clearHistory)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                MessageBubble(message = message, viewModel = viewModel)
            }
            if (sending) {
                item {
                    Text(
                        text = "Thinking…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Ask Reality AI…") },
                modifier = Modifier.weight(1f),
                singleLine = false,
                maxLines = 4,
            )
            IconButton(
                onClick = {
                    if (speechRecognizer == null) return@IconButton
                    if (!audioGranted) {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        return@IconButton
                    }
                    val intent = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    }
                    speechRecognizer.setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: android.os.Bundle?) {
                            listening = true
                        }

                        override fun onBeginningOfSpeech() = Unit
                        override fun onRmsChanged(rmsdB: Float) = Unit
                        override fun onBufferReceived(buffer: ByteArray?) = Unit
                        override fun onEndOfSpeech() {
                            listening = false
                        }

                        override fun onError(error: Int) {
                            listening = false
                        }

                        override fun onResults(results: android.os.Bundle?) {
                            listening = false
                            val heard = results
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                            if (!heard.isNullOrBlank()) {
                                input = if (input.isBlank()) heard else "$input $heard"
                            }
                        }

                        override fun onPartialResults(partialResults: android.os.Bundle?) = Unit
                        override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
                    })
                    try {
                        speechRecognizer.startListening(intent)
                    } catch (_: Exception) {
                        listening = false
                    }
                },
                enabled = speechRecognizer != null,
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = if (listening) "Listening…" else "Voice input",
                    tint = if (listening) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = {
                    viewModel.sendMessage(input, attachContext)
                    input = ""
                },
                enabled = input.isNotBlank() && !sending,
            ) {
                Icon(imageVector = Icons.Filled.Send, contentDescription = "Send")
            }
        }
        if (speechRecognizer == null) {
            Text(
                text = "Voice input is not available on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage, viewModel: AssistantViewModel) {
    when (message.role) {
        "user" -> {
            GlassCard {
                Text(text = message.content, style = MaterialTheme.typography.bodyMedium)
            }
        }
        "tool" -> {
            val record = viewModel.parseToolRecord(message)
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.VolumeUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Tool: ${record?.name ?: "unknown"}",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (record?.success == false) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
        else -> {
            GlassCard {
                Text(text = message.content, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
