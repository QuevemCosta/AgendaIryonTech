package com.iryontech.agenda.presentation.appointment

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iryontech.agenda.data.repository.AppointmentRepository
import com.iryontech.agenda.data.repository.SaveAppointmentResult
import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.AppointmentHistoryEntry
import com.iryontech.agenda.domain.util.CurrencyUtils
import com.iryontech.agenda.domain.util.DateTimeUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class AppointmentDetailUiState(
    val appointment: Appointment? = null,
    val history: List<AppointmentHistoryEntry> = emptyList(),
    val actionError: String? = null
)

@HiltViewModel
class AppointmentDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val appointmentRepository: AppointmentRepository
) : ViewModel() {

    private val appointmentId: Long = savedStateHandle.get<Long>("appointmentId") ?: 0L
    private val actionError = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AppointmentDetailUiState> = combine(
        appointmentRepository.observeById(appointmentId),
        appointmentRepository.observeHistory(appointmentId),
        actionError
    ) { appt, hist, err ->
        AppointmentDetailUiState(
            appointment = appt,
            history = hist,
            actionError = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppointmentDetailUiState())

    fun clearError() {
        actionError.value = null
    }

    fun confirm() {
        viewModelScope.launch {
            appointmentRepository.confirmAppointment(appointmentId)
        }
    }

    fun complete(valueText: String, notes: String, onDone: () -> Unit) {
        val parsedCents = if (valueText.isBlank()) {
            null
        } else {
            CurrencyUtils.parseToCents(valueText) ?: run {
                actionError.value = "Valor financeiro inválido."
                return
            }
        }
        viewModelScope.launch {
            appointmentRepository.completeAppointment(appointmentId, parsedCents, notes)
            actionError.value = null
            onDone()
        }
    }

    fun cancel(reason: String, onDone: () -> Unit) {
        viewModelScope.launch {
            appointmentRepository.cancelAppointment(appointmentId, reason)
            onDone()
        }
    }

    fun markNotDone(reason: String = "", onDone: () -> Unit) {
        viewModelScope.launch {
            appointmentRepository.markNotDone(appointmentId, reason)
            onDone()
        }
    }

    fun reschedule(
        newDate: LocalDate,
        newStart: LocalTime,
        newEnd: LocalTime,
        onRescheduled: (Long) -> Unit
    ) {
        val startMillis = DateTimeUtils.toEpochMillis(newDate, newStart)
        val endMillis = if (newEnd.isBefore(newStart)) {
            DateTimeUtils.toEpochMillis(newDate.plusDays(1), newEnd)
        } else {
            DateTimeUtils.toEpochMillis(newDate, newEnd)
        }

        viewModelScope.launch {
            when (val res = appointmentRepository.rescheduleAppointment(appointmentId, startMillis, endMillis)) {
                is SaveAppointmentResult.Success -> {
                    actionError.value = null
                    onRescheduled(res.appointmentId)
                }
                is SaveAppointmentResult.Conflict -> actionError.value = res.message
                is SaveAppointmentResult.ValidationError -> actionError.value = res.message
            }
        }
    }
}
