package com.iryontech.agenda.domain.rules

import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.AppointmentCategory
import com.iryontech.agenda.domain.model.AppointmentStatus
import com.iryontech.agenda.domain.model.DashboardIndicators

object BusinessRules {

    fun validateAppointmentInput(
        clientId: Long,
        title: String,
        startMillis: Long,
        endMillis: Long
    ): String? {
        if (title.isBlank()) return "O título do compromisso é obrigatório."
        if (clientId <= 0L) return "Selecione um cliente."
        if (endMillis <= startMillis) return "O horário final deve ser posterior ao horário inicial."
        return null
    }

    fun hasTimeOverlap(
        startA: Long,
        endA: Long,
        startB: Long,
        endB: Long
    ): Boolean = startA < endB && endA > startB

    fun hasScheduleConflict(
        existing: List<Appointment>,
        startMillis: Long,
        endMillis: Long,
        excludeId: Long = 0L
    ): Boolean = existing.any { item ->
        item.id != excludeId &&
            item.status.blocksTimeSlot &&
            hasTimeOverlap(item.startTimeMillis, item.endTimeMillis, startMillis, endMillis)
    }

    fun calculateIndicators(appointments: List<Appointment>): DashboardIndicators {
        return DashboardIndicators(
            totalAppointments = appointments.size,
            completedCount = appointments.count { it.status == AppointmentStatus.COMPLETED },
            cancelledCount = appointments.count { it.status == AppointmentStatus.CANCELLED },
            notDoneCount = appointments.count { it.status == AppointmentStatus.NOT_DONE },
            technicalVisitCount = appointments.count { it.category == AppointmentCategory.TECHNICAL_VISIT },
            remoteSupportCount = appointments.count { it.category == AppointmentCategory.REMOTE_SUPPORT },
            totalCompletedValueCents = appointments
                .filter { it.status == AppointmentStatus.COMPLETED }
                .mapNotNull { it.finalValueCents }
                .sum()
        )
    }
}
