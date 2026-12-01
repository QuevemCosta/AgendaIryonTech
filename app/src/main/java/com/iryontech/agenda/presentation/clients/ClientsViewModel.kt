package com.iryontech.agenda.presentation.clients

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iryontech.agenda.data.repository.ClientRepository
import com.iryontech.agenda.domain.model.Client
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ClientsUiState(
    val query: String = "",
    val showArchived: Boolean = false,
    val clients: List<Client> = emptyList(),
    val duplicateWarning: List<Client> = emptyList()
)

@HiltViewModel
class ClientsViewModel @Inject constructor(
    private val clientRepository: ClientRepository
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val showArchived = MutableStateFlow(false)
    private val duplicateWarning = MutableStateFlow<List<Client>>(emptyList())

    val uiState: StateFlow<ClientsUiState> = combine(
        query,
        showArchived,
        clientRepository.observeAll(),
        duplicateWarning
    ) { q, archived, all, duplicates ->
        val filtered = all.filter { client ->
            val matchArchived = if (archived) true else !client.isArchived
            val matchQuery = if (q.isBlank()) true else {
                val term = q.trim().lowercase()
                client.name.lowercase().contains(term) ||
                    client.phone.lowercase().contains(term) ||
                    client.email.lowercase().contains(term)
            }
            matchArchived && matchQuery
        }
        ClientsUiState(
            query = q,
            showArchived = archived,
            clients = filtered,
            duplicateWarning = duplicates
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClientsUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun setShowArchived(show: Boolean) {
        showArchived.value = show
    }

    fun checkDuplicates(name: String, phone: String, excludeId: Long = 0) {
        viewModelScope.launch {
            if (name.isBlank() && phone.isBlank()) {
                duplicateWarning.value = emptyList()
            } else {
                duplicateWarning.value = clientRepository.findPotentialDuplicates(name, phone, excludeId)
            }
        }
    }

    fun clearDuplicates() {
        duplicateWarning.value = emptyList()
    }

    fun saveClient(client: Client, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = clientRepository.save(client)
            duplicateWarning.value = emptyList()
            onSaved(id)
        }
    }

    fun toggleArchive(client: Client) {
        viewModelScope.launch {
            clientRepository.setArchived(client.id, !client.isArchived)
        }
    }
}
