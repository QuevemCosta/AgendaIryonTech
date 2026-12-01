package com.iryontech.agenda.platform.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.iryontech.agenda.data.local.dao.AppointmentDao
import com.iryontech.agenda.data.local.dao.ReminderDao
import com.iryontech.agenda.data.local.toDomain
import com.iryontech.agenda.data.repository.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_APPOINTMENT_ID = "extra_appointment_id"
    }

    @Inject lateinit var appointmentDao: AppointmentDao
    @Inject lateinit var reminderDao: ReminderDao
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var notificationHelper: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val appointmentId = intent.getLongExtra(EXTRA_APPOINTMENT_ID, -1L)
        if (appointmentId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val details = appointmentDao.getByIdWithDetails(appointmentId)?.toDomain()
                if (details != null && details.status.isActiveInAgenda) {
                    val settings = settingsRepository.getSnapshot()
                    notificationHelper.showReminderNotification(
                        appointment = details,
                        soundEnabled = settings.notificationSoundEnabled
                    )
                }
                if (reminderId > 0L) {
                    reminderDao.markFired(reminderId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
