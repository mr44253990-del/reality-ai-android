package com.rakibul.realityai.ui.memory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakibul.realityai.data.memory.VisualMemory
import com.rakibul.realityai.data.memory.VisualMemoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Visual memory list + detail. Search is keyword/label matching — the UI
 * calls it that, never "semantic search" or "vector search".
 */
@HiltViewModel
class MemoryViewModel @Inject constructor(
    private val repository: VisualMemoryRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val memoryId: String? = savedStateHandle["memoryId"]

    val searchQuery = MutableStateFlow("")
    val labelFilter = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val memories: StateFlow<List<VisualMemory>> =
        combine(searchQuery, labelFilter) { query, label -> query to label }
            .flatMapLatest { (query, label) ->
                repository.searchWithLabel(query, label)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Every distinct label across memories, for the filter chips. */
    val allLabels: StateFlow<List<String>> = repository.observeAll()
        .map { items -> items.flatMap { it.labels }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val detailMemory: StateFlow<VisualMemory?> =
        if (memoryId != null) {
            repository.observeById(memoryId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
        } else {
            MutableStateFlow(null)
        }

    val detailId: String? = memoryId

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setLabelFilter(label: String?) {
        labelFilter.value = label
    }

    fun saveNote(id: String, note: String) {
        viewModelScope.launch { repository.updateNote(id, note) }
    }

    fun saveTitle(id: String, title: String) {
        viewModelScope.launch { repository.updateTitle(id, title) }
    }

    fun delete(memory: VisualMemory) {
        viewModelScope.launch { repository.delete(memory) }
    }
}
