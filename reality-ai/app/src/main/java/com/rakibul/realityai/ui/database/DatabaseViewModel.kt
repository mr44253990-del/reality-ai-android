package com.rakibul.realityai.ui.database

import com.rakibul.realityai.data.memory.ImageStore
import com.rakibul.realityai.data.memory.VisualMemoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

data class DatabaseUiState(
    val visualMemoryCount: Int = 0,
    val imageBytesUsed: Long = 0L,
    val isClearing: Boolean = false,
    val message: String? = null,
)

/** Local database overview: what the vision features have stored on-device. */
@HiltViewModel
class DatabaseViewModel @Inject constructor(
    private val repository: VisualMemoryRepository,
    private val imageStore: ImageStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DatabaseUiState())
    val uiState: StateFlow<DatabaseUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    visualMemoryCount = repository.count(),
                    imageBytesUsed = imageStore.totalBytesUsed(),
                )
            }
        }
    }

    /** Delete every visual memory and its stored image. There is no undo. */
    fun clearAllVisualMemories() {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearing = true) }
            repository.deleteAll()
            _uiState.update {
                it.copy(
                    isClearing = false,
                    visualMemoryCount = 0,
                    imageBytesUsed = 0L,
                    message = "All visual memories were deleted.",
                )
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
