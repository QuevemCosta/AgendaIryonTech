package com.iryontech.agenda.domain.model

data class Client(
    val id: Long = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class AppointmentReminder(
    val id: Long = 0,
    val appointmentId: Long = 0,
    val offsetMinutes: Int,
    val triggerAtMillis: Long,
    val enabled: Boolean = true,
    val fired: Boolean = false
)

data class AppointmentHistoryEntry(
    val id: Long = 0,
    val appointmentId: Long,
    val action: String,
    val description: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class Appointment(
    val id: Long = 0,
    val clientId: Long,
    val clientName: String = "",
    val clientPhone: String = "",
    val title: String,
    val details: String = "",
    val category: AppointmentCategory,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val finalValueCents: Long? = null,
    val addressSnapshot: String = "",
    val status: AppointmentStatus = AppointmentStatus.SCHEDULED,
    val originalAppointmentId: Long? = null,
    val completedAtMillis: Long? = null,
    val completionNotes: String? = null,
    val cancellationReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val reminders: List<AppointmentReminder> = emptyList()
) {
    val durationMinutes: Long
        get() = ((endTimeMillis - startTimeMillis) / 60_000L).coerceAtLeast(0L)

    fun isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean =
        status.isActiveInAgenda && endTimeMillis < nowMillis
}

data class DashboardIndicators(
    val totalAppointments: Int = 0,
    val completedCount: Int = 0,
    val cancelledCount: Int = 0,
    val notDoneCount: Int = 0,
    val technicalVisitCount: Int = 0,
    val remoteSupportCount: Int = 0,
    val totalCompletedValueCents: Long = 0L
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultReminder24h: Boolean = false,
    val defaultReminder2h: Boolean = true,
    val defaultReminder30m: Boolean = true,
    val defaultReminder10m: Boolean = true,
    val notificationSoundEnabled: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val autoBackupHour: Int = 22,
    val autoBackupMinute: Int = 0,
    val autoBackupTreeUri: String? = null,
    val hasBackupPasswordConfigured: Boolean = false,
    val lastAutoBackupEpochMillis: Long? = null
)

data class BackupHistoryEntry(
    val id: Long = 0,
    val fileName: String,
    val uriString: String,
    val isAutomatic: Boolean,
    val success: Boolean,
    val message: String,
    val createdAt: Long = System.currentTimeMillis()
)
