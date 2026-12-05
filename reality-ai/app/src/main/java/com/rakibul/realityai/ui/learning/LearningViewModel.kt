package com.rakibul.realityai.ui.learning

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.realityai.data.local.SettingsStore
import com.rakibul.realityai.data.memory.VisualMemory
import com.rakibul.realityai.data.memory.VisualMemoryRepository
import com.rakibul.realityai.domain.learning.LearningContent
import com.rakibul.realityai.domain.model.AiProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * AI Learning Mode: from a scanned object label, show a learning card —
 * what it is, how it works, something to try. Cards are hand-written
 * on-device facts; full AI explanations need a provider configured in
 * Settings, and the screen says so honestly when there is none.
 */
@HiltViewModel
class LearningViewModel @Inject constructor(
    private val repository: VisualMemoryRepository,
    settingsStore: SettingsStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val label: String = savedStateHandle["label"] ?: ""
    val memoryId: String? = (savedStateHandle.get<String>("memoryId"))
        ?.takeIf { it.isNotBlank() }

    val card: LearningContent.LearningCard? =
        if (label.isBlank()) null
        else LearningContent.cardFor(label) ?: LearningContent.genericCard(label)

    val isGenericCard: Boolean =
        label.isNotBlank() && LearningContent.cardFor(label) == null

    val memory: StateFlow<VisualMemory?> =
        if (memoryId != null) {
            repository.observeById(memoryId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
        } else {
            MutableStateFlow(null)
        }

    /** Whether an AI provider is configured for full explanations. */
    val aiConfigured: StateFlow<Boolean> = settingsStore.settings
        .map { it.provider != AiProvider.OFFLINE && it.hasApiKey }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}
