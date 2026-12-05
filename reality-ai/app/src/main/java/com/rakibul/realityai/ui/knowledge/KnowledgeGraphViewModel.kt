package com.rakibul.realityai.ui.knowledge

import com.rakibul.realityai.data.knowledge.KnowledgeGraphRepository
import com.rakibul.realityai.data.local.KnowledgeEdge
import com.rakibul.realityai.data.local.KnowledgeNode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

/** Knowledge graph screen state. */
@HiltViewModel
class KnowledgeGraphViewModel @Inject constructor(
    private val repository: KnowledgeGraphRepository,
) : ViewModel() {

    val nodes: Flow<List<KnowledgeNode>> = repository.observeNodes()
    val edges: Flow<List<KnowledgeEdge>> = repository.observeEdges()

    private val _selectedNodeId = MutableStateFlow<String?>(null)
    val selectedNodeId: StateFlow<String?> = _selectedNodeId.asStateFlow()

    private val _edgeFromId = MutableStateFlow<String?>(null)
    val edgeFromId: StateFlow<String?> = _edgeFromId.asStateFlow()

    private val _edgeToId = MutableStateFlow<String?>(null)
    val edgeToId: StateFlow<String?> = _edgeToId.asStateFlow()

    private val _relation = MutableStateFlow("IS_A")
    val relation: StateFlow<String> = _relation.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _summary = MutableStateFlow<String?>(null)
    val summary: StateFlow<String?> = _summary.asStateFlow()

    private val _summaryLoading = MutableStateFlow(false)
    val summaryLoading: StateFlow<Boolean> = _summaryLoading.asStateFlow()

    fun selectNode(id: String?) {
        _selectedNodeId.value = id
        _summary.value = null
    }

    fun setEdgeFrom(id: String?) {
        _edgeFromId.value = id
    }

    fun setEdgeTo(id: String?) {
        _edgeToId.value = id
    }

    fun setRelation(relation: String) {
        _relation.value = relation
    }

    fun addNode(label: String, kind: String) {
        val cleanLabel = label.trim()
        if (cleanLabel.isBlank()) return
        viewModelScope.launch {
            val node = repository.addNode(cleanLabel, kind.trim().ifBlank { "concept" })
            _message.value = "Added node \"${node.label}\"."
            _selectedNodeId.value = node.id
        }
    }

    fun addEdge() {
        val from = _edgeFromId.value
        val to = _edgeToId.value
        val relation = _relation.value
        if (from == null || to == null) {
            _message.value = "Pick two nodes first (select one, then use \"Set as From\" / \"Set as To\")."
            return
        }
        if (from == to) {
            _message.value = "An edge needs two different nodes."
            return
        }
        viewModelScope.launch {
            val added = repository.addEdge(from, to, relation)
            _message.value = if (added) {
                "Edge added: $relation."
            } else {
                "Could not add the edge — check the nodes and relation."
            }
        }
    }

    fun deleteSelectedNode(node: KnowledgeNode) {
        viewModelScope.launch {
            repository.deleteNode(node)
            _selectedNodeId.value = null
            _message.value = "Deleted node \"${node.label}\" and its edges."
        }
    }

    fun deleteEdge(edge: KnowledgeEdge) {
        viewModelScope.launch {
            repository.deleteEdge(edge)
            _message.value = "Edge deleted."
        }
    }

    /** AI summary only when a provider is configured; otherwise an honest "unavailable". */
    fun generateSummary(node: KnowledgeNode) {
        viewModelScope.launch {
            _summaryLoading.value = true
            try {
                _summary.value = repository.generateSummary(node)
            } finally {
                _summaryLoading.value = false
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
