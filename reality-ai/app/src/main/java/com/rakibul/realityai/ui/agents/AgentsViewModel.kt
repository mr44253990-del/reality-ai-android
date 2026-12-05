package com.rakibul.realityai.ui.agents

import com.rakibul.realityai.data.vision.ScannerContextStore
import com.rakibul.realityai.domain.agents.AgentInput
import com.rakibul.realityai.domain.agents.AgentOrchestrator
import com.rakibul.realityai.domain.agents.AgentRole
import com.rakibul.realityai.domain.agents.AgentRunResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

/** Multi-agent workspace state. */
@HiltViewModel
class AgentsViewModel @Inject constructor(
    private val orchestrator: AgentOrchestrator,
    private val scannerContext: ScannerContextStore,
) : ViewModel() {

    data class AgentsUiState(
        val task: String = "",
        val selectedRoles: Set<AgentRole> = emptySet(),
        val automationConfirmed: Boolean = false,
        val running: Boolean = false,
        val results: List<AgentRunResult> = emptyList(),
    )

    private val _state = MutableStateFlow(AgentsUiState())
    val state: StateFlow<AgentsUiState> = _state.asStateFlow()

    fun onTaskChange(value: String) {
        _state.update { it.copy(task = value) }
    }

    fun toggleRole(role: AgentRole) {
        _state.update {
            val selected = if (role in it.selectedRoles) it.selectedRoles - role else it.selectedRoles + role
            it.copy(selectedRoles = selected)
        }
    }

    fun onAutomationConfirmedChange(confirmed: Boolean) {
        _state.update { it.copy(automationConfirmed = confirmed) }
    }

    fun runTask() {
        val task = _state.value.task.trim()
        if (task.isBlank() || _state.value.running) return
        val roles = _state.value.selectedRoles.toList()
        val confirmed = _state.value.automationConfirmed
        viewModelScope.launch {
            _state.update { it.copy(running = true, results = emptyList()) }
            try {
                orchestrator.runTask(
                    task = task,
                    roles = roles,
                    input = AgentInput(
                        task = task,
                        context = mapOf("confirmed" to confirmed.toString()),
                        cameraContext = scannerContext.latest.value,
                    ),
                    onUpdate = { update ->
                        _state.update { state ->
                            val without = state.results.filterNot { it.role == update.role }
                            state.copy(results = without + update)
                        }
                    },
                )
            } finally {
                _state.update { it.copy(running = false) }
            }
        }
    }

    fun clearResults() {
        _state.update { it.copy(results = emptyList()) }
    }
}
