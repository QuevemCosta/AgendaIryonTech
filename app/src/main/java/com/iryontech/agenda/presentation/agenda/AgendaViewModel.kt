package com.iryontech.agenda.presentation.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iryontech.agenda.data.repository.AppointmentRepository
import com.iryontech.agenda.data.repository.ClientRepository
import com.iryontech.agenda.domain.model.AgendaViewMode
import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.AppointmentCategory
import com.iryontech.agenda.domain.model.AppointmentStatus
import com.iryontech.agenda.domain.model.Client
import com.iryontech.agenda.domain.util.DateTimeUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class AgendaUiState(
    val viewMode: AgendaViewMode = AgendaViewMode.DAY,
    val selectedDate: LocalDate = LocalDate.now(),
    val quickQuery: String = "",
    val allAppointments: List<Appointment> = emptyList(),
    val visibleAppointments: List<Appointment> = emptyList(),
    val daysWithAppointmentsInMonth: Set<LocalDate> = emptySet()
)

data class AdvancedSearchFilter(
    val clientId: Long? = null,
    val titleQuery: String = "",
    val detailsQuery: String = "",
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val category: AppointmentCategory? = null,
    val status: AppointmentStatus? = null
)

@HiltViewModel
class AgendaViewModel @Inject constructor(
    appointmentRepository: AppointmentRepository,
    clientRepository: ClientRepository
) : ViewModel() {

    private val viewMode = MutableStateFlow(AgendaViewMode.DAY)
    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val quickQuery = MutableStateFlow("")
    private val advancedFilter = MutableStateFlow(AdvancedSearchFilter())

    val clients: StateFlow<List<Client>> = clientRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val uiState: StateFlow<AgendaUiState> = combine(
        viewMode,
        selectedDate,
        quickQuery,
        appointmentRepository.observeAll()
    ) { mode, date, query, all ->
        val activeOnly = all.filter { it.status.isActiveInAgenda }
        val filteredByQuery = if (query.isBlank()) {
            activeOnly
        } else {
            val q = query.trim().lowercase()
            activeOnly.filter {
                it.title.lowercase().contains(q) ||
                    it.clientName.lowercase().contains(q) ||
                    it.details.lowercase().contains(q) ||
                    it.addressSnapshot.lowercase().contains(q)
            }
        }

        val (fromMillis, toMillis) = when (mode) {
            AgendaViewMode.DAY -> DateTimeUtils.startOfDayMillis(date) to DateTimeUtils.endOfDayExclusiveMillis(date)
            AgendaViewMode.WEEK -> {
                val (ws, we) = DateTimeUtils.weekRange(date)
                DateTimeUtils.startOfDayMillis(ws) to DateTimeUtils.endOfDayExclusiveMillis(we)
            }
            AgendaViewMode.MONTH -> DateTimeUtils.startOfDayMillis(date) to DateTimeUtils.endOfDayExclusiveMillis(date)
        }

        val visible = filteredByQuery.filter {
            it.startTimeMillis in fromMillis until toMillis
        }

        val month = YearMonth.from(date)
        val monthStart = DateTimeUtils.startOfDayMillis(month.atDay(1))
        val monthEnd = DateTimeUtils.endOfDayExclusiveMillis(month.atEndOfMonth())
        val monthDays = activeOnly
            .filter { it.startTimeMillis in monthStart until monthEnd }
            .map { DateTimeUtils.toLocalDate(it.startTimeMillis) }
            .toSet()

        AgendaUiState(
            viewMode = mode,
            selectedDate = date,
            quickQuery = query,
            allAppointments = all,
            visibleAppointments = visible,
            daysWithAppointmentsInMonth = monthDays
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgendaUiState())

    val advancedResults: StateFlow<List<Appointment>> = combine(
        advancedFilter,
        appointmentRepository.observeAll()
    ) { filter, all ->
        all.filter { appt ->
            val matchClient = filter.clientId == null || appt.clientId == filter.clientId
            val matchTitle = filter.titleQuery.isBlank() ||
                appt.title.contains(filter.titleQuery.trim(), ignoreCase = true)
            val matchDetails = filter.detailsQuery.isBlank() ||
                appt.details.contains(filter.detailsQuery.trim(), ignoreCase = true)
            val matchCategory = filter.category == null || appt.category == filter.category
            val matchStatus = filter.status == null || appt.status == filter.status
            val apptDate = DateTimeUtils.toLocalDate(appt.startTimeMillis)
            val matchStart = filter.startDate == null || !apptDate.isBefore(filter.startDate)
            val matchEnd = filter.endDate == null || !apptDate.isAfter(filter.endDate)
            matchClient && matchTitle && matchDetails && matchCategory && matchStatus && matchStart && matchEnd
        }.sortedByDescending { it.startTimeMillis }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currentAdvancedFilter: StateFlow<AdvancedSearchFilter> = advancedFilter

    fun setViewMode(mode: AgendaViewMode) {
        viewMode.value = mode
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun navigatePrevious() {
        selectedDate.value = when (viewMode.value) {
            AgendaViewMode.DAY -> selectedDate.value.minusDays(1)
            AgendaViewMode.WEEK -> selectedDate.value.minusWeeks(1)
            AgendaViewMode.MONTH -> selectedDate.value.minusMonths(1)
        }
    }

    fun navigateNext() {
        selectedDate.value = when (viewMode.value) {
            AgendaViewMode.DAY -> selectedDate.value.plusDays(1)
            AgendaViewMode.WEEK -> selectedDate.value.plusWeeks(1)
            AgendaViewMode.MONTH -> selectedDate.value.plusMonths(1)
        }
    }

    fun goToToday() {
        selectedDate.value = LocalDate.now()
    }

    fun setQuickQuery(query: String) {
        quickQuery.value = query
    }

    fun updateAdvancedFilter(update: (AdvancedSearchFilter) -> AdvancedSearchFilter) {
        advancedFilter.value = update(advancedFilter.value)
    }

    fun clearAdvancedFilter() {
        advancedFilter.value = AdvancedSearchFilter()
    }
}
