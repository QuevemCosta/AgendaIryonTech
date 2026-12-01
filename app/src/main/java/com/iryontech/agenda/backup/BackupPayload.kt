package com.iryontech.agenda.backup

import com.iryontech.agenda.data.local.entity.AppointmentEntity
import com.iryontech.agenda.data.local.entity.AppointmentHistoryEntity
import com.iryontech.agenda.data.local.entity.AppointmentReminderEntity
import com.iryontech.agenda.data.local.entity.ClientEntity
import com.iryontech.agenda.domain.model.ThemeMode
import kotlinx.serialization.Serializable

@Serializable
data class BackupSettingsPayload(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultReminder24h: Boolean = false,
    val defaultReminder2h: Boolean = true,
    val defaultReminder30m: Boolean = true,
    val defaultReminder10m: Boolean = true,
    val notificationSoundEnabled: Boolean = true,
    val autoBackupHour: Int = 22,
    val autoBackupMinute: Int = 0
)

@Serializable
data class BackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long,
    val settings: BackupSettingsPayload,
    val clients: List<ClientEntity>,
    val appointments: List<AppointmentEntity>,
    val reminders: List<AppointmentReminderEntity>,
    val history: List<AppointmentHistoryEntity>
)
