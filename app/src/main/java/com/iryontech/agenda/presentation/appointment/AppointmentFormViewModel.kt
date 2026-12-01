package com.iryontech.agenda.presentation.appointment

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iryontech.agenda.data.repository.AppointmentRepository
import com.iryontech.agenda.data.repository.ClientRepository
import com.iryontech.agenda.data.repository.SaveAppointmentResult
import com.iryontech.agenda.data.repository.SettingsRepository
import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.AppointmentCategory
import com.iryontech.agenda.domain.model.AppointmentStatus
import com.iryontech.agenda.domain.model.Client
import com.iryontech.agenda.domain.model.ReminderOffset
import com.iryontech.agenda.domain.util.CurrencyUtils
import com.iryontech.agenda.domain.util.DateTimeUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class AppointmentFormState(
    val appointmentId: Long = 0L,
    val selectedClientId: Long? = null,
    val title: String = "",
    val details: String = "",
    val category: AppointmentCategory = AppointmentCategory.TECHNICAL_VISIT,
    val date: LocalDate = LocalDate.now(),
    val startTime: LocalTime = LocalTime.of(9, 0),
    val endTime: LocalTime = LocalTime.of(9, 30),
    val finalValueText: String = "",
    val address: String = "",
    val status: AppointmentStatus = AppointmentStatus.SCHEDULED,
    val selectedReminders: Set<ReminderOffset> = setOf(
        ReminderOffset.H2,
        ReminderOffset.M30,
        ReminderOffset.M10
    ),
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    val originalCreatedAt: Long = System.currentTimeMillis(),
    val originalAppointmentId: Long? = null,
    val completedAtMillis: Long? = null,
    val completionNotes: String? = null,
    val cancellationReason: String? = null
)

@HiltViewModel
class AppointmentFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val appointmentRepository: AppointmentRepository,
    private val clientRepository: ClientRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val editId: Long = savedStateHandle.get<Long>("appointmentId") ?: 0L
    private val initialEpochDay: Long? = savedStateHandle.get<Long>("epochDay")?.takeIf { it > 0L }

    val activeClients: StateFlow<List<Client>> = clientRepository.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _formState = MutableStateFlow(
        AppointmentFormState(
            appointmentId = editId,
            date = initialEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
        )
    )
    val formState: StateFlow<AppointmentFormState> = _formState.asStateFlow()

    private val _duplicateClients = MutableStateFlow<List<Client>>(emptyList())
    val duplicateClients: StateFlow<List<Client>> = _duplicateClients.asStateFlow()

    init {
        viewModelScope.launch {
            if (editId > 0L) {
                val existing = appointmentRepository.getById(editId)
                if (existing != null) {
                    val activeOffsets = existing.reminders
                        .filter { it.enabled }
                        .mapNotNull { rem -> ReminderOffset.entries.firstOrNull { it.minutes == rem.offsetMinutes } }
                        .toSet()

                    _formState.value = AppointmentFormState(
                        appointmentId = existing.id,
                        selectedClientId = existing.clientId,
                        title = existing.title,
                        details = existing.details,
                        category = existing.category,
                        date = DateTimeUtils.toLocalDate(existing.startTimeMillis),
                        startTime = DateTimeUtils.toLocalTime(existing.startTimeMillis),
                        endTime = DateTimeUtils.toLocalTime(existing.endTimeMillis),
                        finalValueText = CurrencyUtils.centsToEditableString(existing.finalValueCents),
                        address = existing.addressSnapshot,
                        status = existing.status,
                        selectedReminders = activeOffsets,
                        originalCreatedAt = existing.createdAt,
                        originalAppointmentId = existing.originalAppointmentId,
                        completedAtMillis = existing.completedAtMillis,
                        completionNotes = existing.completionNotes,
                        cancellationReason = existing.cancellationReason
                    )
                }
            } else {
                val settings = settingsRepository.getSnapshot()
                val defaults = buildSet {
                    if (settings.defaultReminder24h) add(ReminderOffset.H24)
                    if (settings.defaultReminder2h) add(ReminderOffset.H2)
                    if (settings.defaultReminder30m) add(ReminderOffset.M30)
                    if (settings.defaultReminder10m) add(ReminderOffset.M10)
                }
                _formState.value = _formState.value.copy(selectedReminders = defaults)
            }
        }
    }

    fun selectClient(client: Client) {
        val current = _formState.value
        val newAddress = if (current.address.isBlank() || current.appointmentId == 0L) {
            client.address
        } else {
            current.address
        }
        _formState.value = current.copy(
            selectedClientId = client.id,
            address = newAddress,
            errorMessage = null
        )
    }

    fun updateTitle(v: String) {
        _formState.value = _formState.value.copy(title = v, errorMessage = null)
    }

    fun updateDetails(v: String) {
        _formState.value = _formState.value.copy(details = v)
    }

    fun updateCategory(v: AppointmentCategory) {
        _formState.value = _formState.value.copy(category = v)
    }

    fun updateDate(v: LocalDate) {
        _formState.value = _formState.value.copy(date = v, errorMessage = null)
    }

    fun updateStartTime(v: LocalTime) {
        val current = _formState.value
        val currentDuration = java.time.Duration.between(current.startTime, current.endTime)
            .toMinutes()
            .let { if (it > 0) it else 30L }
        _formState.value = current.copy(
            startTime = v,
            endTime = v.plusMinutes(currentDuration),
            errorMessage = null
        )
    }

    fun updateEndTime(v: LocalTime) {
        _formState.value = _formState.value.copy(endTime = v, errorMessage = null)
    }

    fun updateFinalValueText(v: String) {
        _formState.value = _formState.value.copy(finalValueText = v)
    }

    fun updateAddress(v: String) {
        _formState.value = _formState.value.copy(address = v)
    }

    fun updateStatus(v: AppointmentStatus) {
        _formState.value = _formState.value.copy(status = v)
    }

    fun toggleReminder(offset: ReminderOffset) {
        val current = _formState.value.selectedReminders
        val updated = if (offset in current) current - offset else current + offset
        _formState.value = _formState.value.copy(selectedReminders = updated)
    }

    fun checkClientDuplicates(name: String, phone: String) {
        viewModelScope.launch {
            _duplicateClients.value = if (name.isBlank() && phone.isBlank()) {
                emptyList()
            } else {
                clientRepository.findPotentialDuplicates(name, phone)
            }
        }
    }

    fun quickSaveClient(client: Client) {
        viewModelScope.launch {
            val id = clientRepository.save(client)
            val saved = client.copy(id = id)
            _duplicateClients.value = emptyList()
            selectClient(saved)
        }
    }

    fun save(onSuccess: (Long) -> Unit) {
        val s = _formState.value
        val clientId = s.selectedClientId
        if (clientId == null || clientId <= 0L) {
            _formState.value = s.copy(errorMessage = "Selecione ou cadastre um cliente.")
            return
        }

        val parsedValueCents = if (s.finalValueText.isBlank()) {
            null
        } else {
            CurrencyUtils.parseToCents(s.finalValueText) ?: run {
                _formState.value = s.copy(errorMessage = "Valor financeiro inválido.")
                return
            }
        }

        val startMillis = DateTimeUtils.toEpochMillis(s.date, s.startTime)
        var endMillis = DateTimeUtils.toEpochMillis(s.date, s.endTime)
        if (s.endTime.isBefore(s.startTime)) {
            // Allow crossing midnight if end time is earlier than start time
            endMillis = DateTimeUtils.toEpochMillis(s.date.plusDays(1), s.endTime)
        }

        _formState.value = s.copy(isSaving = true, errorMessage = null)

        viewModelScope.launch {
            val result = appointmentRepository.saveAppointment(
                appointment = Appointment(
                    id = s.appointmentId,
                    clientId = clientId,
                    title = s.title,
                    details = s.details,
                    category = s.category,
                    startTimeMillis = startMillis,
                    endTimeMillis = endMillis,
                    finalValueCents = parsedValueCents,
                    addressSnapshot = s.address,
                    status = s.status,
                    originalAppointmentId = s.originalAppointmentId,
                    completedAtMillis = s.completedAtMillis,
                    completionNotes = s.completionNotes,
                    cancellationReason = s.cancellationReason,
                    createdAt = s.originalCreatedAt
                ),
                enabledOffsetsMinutes = s.selectedReminders.map { it.minutes }
            )

            when (result) {
                is SaveAppointmentResult.Success -> {
                    _formState.value = _formState.value.copy(isSaving = false)
                    onSuccess(result.appointmentId)
                }
                is SaveAppointmentResult.Conflict -> {
                    _formState.value = _formState.value.copy(isSaving = false, errorMessage = result.message)
                }
                is SaveAppointmentResult.ValidationError -> {
                    _formState.value = _formState.value.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }
}
