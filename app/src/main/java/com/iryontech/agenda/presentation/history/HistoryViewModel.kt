package com.iryontech.agenda.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iryontech.agenda.data.repository.AppointmentRepository
import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.AppointmentStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class HistoryTab(val label: String, val status: AppointmentStatus?) {
    ALL("Todos", null),
    COMPLETED("Concluídos", AppointmentStatus.COMPLETED),
    CANCELLED("Cancelados", AppointmentStatus.CANCELLED),
    NOT_DONE("Não realizados", AppointmentStatus.NOT_DONE),
    RESCHEDULED("Reagendados", AppointmentStatus.RESCHEDULED)
}

data class HistoryUiState(
    val selectedTab: HistoryTab = HistoryTab.ALL,
    val items: List<Appointment> = emptyList()
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    appointmentRepository: AppointmentRepository
) : ViewModel() {

    private val selectedTab = MutableStateFlow(HistoryTab.ALL)

    val uiState: StateFlow<HistoryUiState> = combine(
        selectedTab,
        appointmentRepository.observeAll()
    ) { tab, all ->
        val historical = all
            .filter { it.status.isHistorical }
            .filter { tab.status == null || it.status == tab.status }
            .sortedByDescending { it.startTimeMillis }
        HistoryUiState(selectedTab = tab, items = historical)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun selectTab(tab: HistoryTab) {
        selectedTab.value = tab
    }
}
