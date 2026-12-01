package com.iryontech.agenda.data.local

import com.iryontech.agenda.data.local.dao.AppointmentWithClientAndReminders
import com.iryontech.agenda.data.local.entity.AppointmentEntity
import com.iryontech.agenda.data.local.entity.AppointmentHistoryEntity
import com.iryontech.agenda.data.local.entity.AppointmentReminderEntity
import com.iryontech.agenda.data.local.entity.BackupHistoryEntity
import com.iryontech.agenda.data.local.entity.ClientEntity
import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.AppointmentHistoryEntry
import com.iryontech.agenda.domain.model.AppointmentReminder
import com.iryontech.agenda.domain.model.BackupHistoryEntry
import com.iryontech.agenda.domain.model.Client

fun ClientEntity.toDomain(): Client = Client(
    id = id,
    name = name,
    phone = phone,
    email = email,
    address = address,
    notes = notes,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun Client.toEntity(): ClientEntity = ClientEntity(
    id = id,
    name = name.trim(),
    phone = phone.trim(),
    email = email.trim(),
    address = address.trim(),
    notes = notes.trim(),
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun AppointmentReminderEntity.toDomain(): AppointmentReminder = AppointmentReminder(
    id = id,
    appointmentId = appointmentId,
    offsetMinutes = offsetMinutes,
    triggerAtMillis = triggerAtMillis,
    enabled = enabled,
    fired = fired
)

fun AppointmentWithClientAndReminders.toDomain(): Appointment = Appointment(
    id = appointment.id,
    clientId = appointment.clientId,
    clientName = client.name,
    clientPhone = client.phone,
    title = appointment.title,
    details = appointment.details,
    category = appointment.category,
    startTimeMillis = appointment.startTimeMillis,
    endTimeMillis = appointment.endTimeMillis,
    finalValueCents = appointment.finalValueCents,
    addressSnapshot = appointment.addressSnapshot,
    status = appointment.status,
    originalAppointmentId = appointment.originalAppointmentId,
    completedAtMillis = appointment.completedAtMillis,
    completionNotes = appointment.completionNotes,
    cancellationReason = appointment.cancellationReason,
    createdAt = appointment.createdAt,
    updatedAt = appointment.updatedAt,
    reminders = reminders.map { it.toDomain() }
)

fun AppointmentHistoryEntity.toDomain(): AppointmentHistoryEntry = AppointmentHistoryEntry(
    id = id,
    appointmentId = appointmentId,
    action = action,
    description = description,
    createdAt = createdAt
)

fun BackupHistoryEntity.toDomain(): BackupHistoryEntry = BackupHistoryEntry(
    id = id,
    fileName = fileName,
    uriString = uriString,
    isAutomatic = isAutomatic,
    success = success,
    message = message,
    createdAt = createdAt
)
