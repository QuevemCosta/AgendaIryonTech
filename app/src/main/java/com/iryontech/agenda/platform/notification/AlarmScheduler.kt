package com.iryontech.agenda.platform.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.iryontech.agenda.data.local.dao.ReminderDao
import com.iryontech.agenda.domain.service.ReminderSync
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reminderDao: ReminderDao
) : ReminderSync {

    private val alarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    override suspend fun scheduleForAppointment(appointmentId: Long) {
        val now = System.currentTimeMillis()
        val reminders = reminderDao.getByAppointmentId(appointmentId)
        reminders.filter { it.enabled && !it.fired && it.triggerAtMillis > now }.forEach { reminder ->
            scheduleAlarm(reminder.id, appointmentId, reminder.triggerAtMillis)
        }
    }

    override suspend fun cancelForAppointment(appointmentId: Long) {
        val reminders = reminderDao.getByAppointmentId(appointmentId)
        reminders.forEach { reminder ->
            val pending = buildPendingIntent(reminder.id, appointmentId)
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    override suspend fun rescheduleAllPending() {
        val now = System.currentTimeMillis()
        val pending = reminderDao.getPendingFutureReminders(now)
        pending.forEach { reminder ->
            scheduleAlarm(reminder.id, reminder.appointmentId, reminder.triggerAtMillis)
        }
    }

    private fun scheduleAlarm(reminderId: Long, appointmentId: Long, triggerAtMillis: Long) {
        val pending = buildPendingIntent(reminderId, appointmentId)
        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pending
            )
        }
    }

    private fun buildPendingIntent(reminderId: Long, appointmentId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(ReminderReceiver.EXTRA_APPOINTMENT_ID, appointmentId)
        }
        return PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
