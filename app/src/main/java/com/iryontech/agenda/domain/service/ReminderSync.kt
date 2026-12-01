package com.iryontech.agenda.domain.service

interface ReminderSync {
    suspend fun scheduleForAppointment(appointmentId: Long)
    suspend fun cancelForAppointment(appointmentId: Long)
    suspend fun rescheduleAllPending()
}
