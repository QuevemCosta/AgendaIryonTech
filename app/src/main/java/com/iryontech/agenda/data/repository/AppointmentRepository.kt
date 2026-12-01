package com.iryontech.agenda.data.repository

import androidx.room.withTransaction
import com.iryontech.agenda.data.local.AppDatabase
import com.iryontech.agenda.data.local.dao.AppointmentDao
import com.iryontech.agenda.data.local.dao.HistoryDao
import com.iryontech.agenda.data.local.dao.ReminderDao
import com.iryontech.agenda.data.local.entity.AppointmentEntity
import com.iryontech.agenda.data.local.entity.AppointmentHistoryEntity
import com.iryontech.agenda.data.local.entity.AppointmentReminderEntity
import com.iryontech.agenda.data.local.toDomain
import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.AppointmentCategory
import com.iryontech.agenda.domain.model.AppointmentHistoryEntry
import com.iryontech.agenda.domain.model.AppointmentStatus
import com.iryontech.agenda.domain.model.DashboardIndicators
import com.iryontech.agenda.domain.rules.BusinessRules
import com.iryontech.agenda.domain.service.ReminderSync
import com.iryontech.agenda.domain.util.DateTimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

sealed class SaveAppointmentResult {
    data class Success(val appointmentId: Long) : SaveAppointmentResult()
    data class Conflict(val message: String) : SaveAppointmentResult()
    data class ValidationError(val message: String) : SaveAppointmentResult()
}

@Singleton
class AppointmentRepository @Inject constructor(
    private val db: AppDatabase,
    private val appointmentDao: AppointmentDao,
    private val reminderDao: ReminderDao,
    private val historyDao: HistoryDao,
    private val reminderSync: ReminderSync
) {
    fun observeAll(): Flow<List<Appointment>> =
        appointmentDao.observeAllWithDetails().map { list -> list.map { it.toDomain() } }

    fun observeInRange(fromMillis: Long, toMillis: Long): Flow<List<Appointment>> =
        appointmentDao.observeInRange(fromMillis, toMillis).map { list -> list.map { it.toDomain() } }

    fun observeById(id: Long): Flow<Appointment?> =
        appointmentDao.observeById(id).map { it?.toDomain() }

    fun observeHistory(appointmentId: Long): Flow<List<AppointmentHistoryEntry>> =
        historyDao.observeByAppointmentId(appointmentId).map { list -> list.map { it.toDomain() } }

    suspend fun getById(id: Long): Appointment? =
        appointmentDao.getByIdWithDetails(id)?.toDomain()

    fun observeIndicators(fromMillis: Long, toMillis: Long): Flow<DashboardIndicators> =
        appointmentDao.observeInRange(fromMillis, toMillis).map { list ->
            BusinessRules.calculateIndicators(list.map { it.toDomain() })
        }

    suspend fun hasConflict(startMillis: Long, endMillis: Long, excludeId: Long = 0): Boolean =
        appointmentDao.countOverlapping(startMillis, endMillis, excludeId) > 0

    suspend fun saveAppointment(
        appointment: Appointment,
        enabledOffsetsMinutes: List<Int>
    ): SaveAppointmentResult {
        BusinessRules.validateAppointmentInput(
            clientId = appointment.clientId,
            title = appointment.title,
            startMillis = appointment.startTimeMillis,
            endMillis = appointment.endTimeMillis
        )?.let { msg ->
            return SaveAppointmentResult.ValidationError(msg)
        }

        val hasOverlap = hasConflict(
            startMillis = appointment.startTimeMillis,
            endMillis = appointment.endTimeMillis,
            excludeId = appointment.id
        )
        if (hasOverlap) {
            return SaveAppointmentResult.Conflict(
                "Já existe um compromisso ativo ou concluído neste intervalo de horário."
            )
        }

        val now = System.currentTimeMillis()
        val isNew = appointment.id == 0L

        val savedId = db.withTransaction {
            val entity = AppointmentEntity(
                id = appointment.id,
                clientId = appointment.clientId,
                title = appointment.title.trim(),
                details = appointment.details.trim(),
                category = appointment.category,
                startTimeMillis = appointment.startTimeMillis,
                endTimeMillis = appointment.endTimeMillis,
                finalValueCents = appointment.finalValueCents,
                addressSnapshot = appointment.addressSnapshot.trim(),
                status = appointment.status,
                originalAppointmentId = appointment.originalAppointmentId,
                completedAtMillis = appointment.completedAtMillis,
                completionNotes = appointment.completionNotes,
                cancellationReason = appointment.cancellationReason,
                createdAt = if (isNew) now else appointment.createdAt,
                updatedAt = now
            )

            val id = if (isNew) {
                appointmentDao.insert(entity)
            } else {
                appointmentDao.update(entity)
                entity.id
            }

            reminderDao.deleteByAppointmentId(id)
            val reminders = enabledOffsetsMinutes.distinct().map { offset ->
                AppointmentReminderEntity(
                    appointmentId = id,
                    offsetMinutes = offset,
                    triggerAtMillis = appointment.startTimeMillis - offset * 60_000L,
                    enabled = true,
                    fired = false
                )
            }
            if (reminders.isNotEmpty()) {
                reminderDao.insertAll(reminders)
            }

            historyDao.insert(
                AppointmentHistoryEntity(
                    appointmentId = id,
                    action = if (isNew) "CRIACAO" else "EDICAO",
                    description = if (isNew) {
                        "Compromisso criado para ${DateTimeUtils.formatDateTime(appointment.startTimeMillis)}"
                    } else {
                        "Compromisso atualizado (${DateTimeUtils.formatDateTime(appointment.startTimeMillis)})"
                    },
                    createdAt = now
                )
            )
            id
        }

        reminderSync.cancelForAppointment(savedId)
        if (appointment.status.isActiveInAgenda) {
            reminderSync.scheduleForAppointment(savedId)
        }
        return SaveAppointmentResult.Success(savedId)
    }

    suspend fun confirmAppointment(id: Long) {
        val current = appointmentDao.getById(id) ?: return
        if (current.status == AppointmentStatus.CONFIRMED) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            appointmentDao.update(current.copy(status = AppointmentStatus.CONFIRMED, updatedAt = now))
            historyDao.insert(
                AppointmentHistoryEntity(
                    appointmentId = id,
                    action = "CONFIRMACAO",
                    description = "Compromisso confirmado",
                    createdAt = now
                )
            )
        }
    }

    suspend fun completeAppointment(
        id: Long,
        finalValueCents: Long?,
        completionNotes: String?
    ) {
        val current = appointmentDao.getById(id) ?: return
        val now = System.currentTimeMillis()
        // Preserves original completedAtMillis if editing an already-completed appointment
        val effectiveCompletedAt = current.completedAtMillis ?: now
        val isEditingCompletion = current.status == AppointmentStatus.COMPLETED

        db.withTransaction {
            appointmentDao.update(
                current.copy(
                    status = AppointmentStatus.COMPLETED,
                    finalValueCents = finalValueCents,
                    completionNotes = completionNotes?.trim()?.takeIf { it.isNotEmpty() },
                    completedAtMillis = effectiveCompletedAt,
                    updatedAt = now
                )
            )
            historyDao.insert(
                AppointmentHistoryEntity(
                    appointmentId = id,
                    action = if (isEditingCompletion) "EDICAO_CONCLUSAO" else "CONCLUSAO",
                    description = if (isEditingCompletion) {
                        "Dados de conclusão atualizados"
                    } else {
                        "Atendimento concluído em ${DateTimeUtils.formatDateTime(effectiveCompletedAt)}"
                    },
                    createdAt = now
                )
            )
        }
        reminderSync.cancelForAppointment(id)
    }

    suspend fun cancelAppointment(id: Long, reason: String?) {
        val current = appointmentDao.getById(id) ?: return
        val now = System.currentTimeMillis()
        val cleanReason = reason?.trim()?.takeIf { it.isNotEmpty() }
        db.withTransaction {
            appointmentDao.update(
                current.copy(
                    status = AppointmentStatus.CANCELLED,
                    cancellationReason = cleanReason,
                    updatedAt = now
                )
            )
            historyDao.insert(
                AppointmentHistoryEntity(
                    appointmentId = id,
                    action = "CANCELAMENTO",
                    description = cleanReason?.let { "Cancelado: $it" } ?: "Compromisso cancelado",
                    createdAt = now
                )
            )
        }
        reminderSync.cancelForAppointment(id)
    }

    suspend fun markNotDone(id: Long, reason: String? = null) {
        val current = appointmentDao.getById(id) ?: return
        val now = System.currentTimeMillis()
        val cleanReason = reason?.trim()?.takeIf { it.isNotEmpty() }
        db.withTransaction {
            appointmentDao.update(
                current.copy(
                    status = AppointmentStatus.NOT_DONE,
                    cancellationReason = cleanReason ?: current.cancellationReason,
                    updatedAt = now
                )
            )
            historyDao.insert(
                AppointmentHistoryEntity(
                    appointmentId = id,
                    action = "NAO_REALIZADO",
                    description = cleanReason?.let { "Não realizado: $it" } ?: "Marcado como não realizado",
                    createdAt = now
                )
            )
        }
        reminderSync.cancelForAppointment(id)
    }

    suspend fun rescheduleAppointment(
        originalId: Long,
        newStartMillis: Long,
        newEndMillis: Long
    ): SaveAppointmentResult {
        if (newEndMillis <= newStartMillis) {
            return SaveAppointmentResult.ValidationError("O horário final deve ser posterior ao inicial.")
        }
        val original = appointmentDao.getById(originalId)
            ?: return SaveAppointmentResult.ValidationError("Compromisso original não encontrado.")

        if (hasConflict(newStartMillis, newEndMillis, excludeId = originalId)) {
            return SaveAppointmentResult.Conflict(
                "Conflito de horário: já existe compromisso nesse novo período."
            )
        }

        val now = System.currentTimeMillis()
        val oldReminders = reminderDao.getByAppointmentId(originalId)

        val newId = db.withTransaction {
            appointmentDao.update(
                original.copy(
                    status = AppointmentStatus.RESCHEDULED,
                    updatedAt = now
                )
            )
            historyDao.insert(
                AppointmentHistoryEntity(
                    appointmentId = originalId,
                    action = "REAGENDADO",
                    description = "Reagendado para ${DateTimeUtils.formatDateTime(newStartMillis)}",
                    createdAt = now
                )
            )

            val newEntity = original.copy(
                id = 0,
                startTimeMillis = newStartMillis,
                endTimeMillis = newEndMillis,
                status = AppointmentStatus.SCHEDULED,
                originalAppointmentId = original.id,
                completedAtMillis = null,
                completionNotes = null,
                cancellationReason = null,
                createdAt = now,
                updatedAt = now
            )
            val createdId = appointmentDao.insert(newEntity)

            val newReminders = oldReminders.filter { it.enabled }.map { r ->
                AppointmentReminderEntity(
                    appointmentId = createdId,
                    offsetMinutes = r.offsetMinutes,
                    triggerAtMillis = newStartMillis - r.offsetMinutes * 60_000L,
                    enabled = true,
                    fired = false
                )
            }
            if (newReminders.isNotEmpty()) {
                reminderDao.insertAll(newReminders)
            }

            historyDao.insert(
                AppointmentHistoryEntity(
                    appointmentId = createdId,
                    action = "CRIACAO_REAGENDAMENTO",
                    description = "Criado a partir do reagendamento do compromisso #${original.id}",
                    createdAt = now
                )
            )
            createdId
        }

        reminderSync.cancelForAppointment(originalId)
        reminderSync.scheduleForAppointment(newId)
        return SaveAppointmentResult.Success(newId)
    }
}
