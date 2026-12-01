package com.iryontech.agenda.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iryontech.agenda.data.repository.AppointmentRepository
import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.DashboardIndicators
import com.iryontech.agenda.domain.model.PeriodFilter
import com.iryontech.agenda.domain.util.DateTimeUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class HomeUiState(
    val selectedPeriod: PeriodFilter = PeriodFilter.TODAY,
    val customStartDate: LocalDate = LocalDate.now().minusDays(7),
    val customEndDate: LocalDate = LocalDate.now(),
    val todayAppointments: List<Appointment> = emptyList(),
    val indicators: DashboardIndicators = DashboardIndicators()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val appointmentRepository: AppointmentRepository
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(PeriodFilter.TODAY)
    private val customStart = MutableStateFlow(LocalDate.now().minusDays(7))
    private val customEnd = MutableStateFlow(LocalDate.now())

    private val todayRange = DateTimeUtils.periodRangeMillis(PeriodFilter.TODAY)

    private val todayAppointmentsFlow = appointmentRepository
        .observeInRange(todayRange.first, todayRange.second)

    private val indicatorsFlow = combine(selectedPeriod, customStart, customEnd) { period, start, end ->
        DateTimeUtils.periodRangeMillis(period, start, end)
    }.flatMapLatest { (from, to) ->
        appointmentRepository.observeIndicators(from, to)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        selectedPeriod,
        customStart,
        customEnd,
        todayAppointmentsFlow,
        indicatorsFlow
    ) { period, start, end, todayList, indicators ->
        HomeUiState(
            selectedPeriod = period,
            customStartDate = start,
            customEndDate = end,
            todayAppointments = todayList.filter { it.status.isActiveInAgenda },
            indicators = indicators
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun selectPeriod(period: PeriodFilter) {
        selectedPeriod.value = period
    }

    fun setCustomRange(start: LocalDate, end: LocalDate) {
        customStart.value = start
        customEnd.value = if (end.isBefore(start)) start else end
        selectedPeriod.value = PeriodFilter.CUSTOM
    }
}
