package com.iryontech.agenda.platform.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import com.iryontech.agenda.MainActivity
import com.iryontech.agenda.R
import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.AppointmentStatus
import com.iryontech.agenda.domain.util.DateTimeUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val CHANNEL_ID_SOUND = "iryon_reminders_sound"
        const val CHANNEL_ID_SILENT = "iryon_reminders_silent"
        const val EXTRA_APPOINTMENT_ID = "extra_appointment_id"
        const val EXTRA_OPEN_ACTION = "extra_open_action"
        const val OPEN_ACTION_DETAILS = "details"
        const val OPEN_ACTION_COMPLETE = "complete"
        const val OPEN_ACTION_RESCHEDULE = "reschedule"
    }

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannel() {
        val soundChannel = NotificationChannel(
            CHANNEL_ID_SOUND,
            "Lembretes de Compromissos",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notificações de atendimentos e compromissos da IryonTech"
            enableVibration(true)
        }

        val silentChannel = NotificationChannel(
            CHANNEL_ID_SILENT,
            "Lembretes Silenciosos",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Lembretes sem som"
            setSound(null, null)
        }

        notificationManager.createNotificationChannel(soundChannel)
        notificationManager.createNotificationChannel(silentChannel)
    }

    fun showReminderNotification(appointment: Appointment, soundEnabled: Boolean) {
        ensureChannel()
        val channelId = if (soundEnabled) CHANNEL_ID_SOUND else CHANNEL_ID_SILENT
        val notifId = appointment.id.toInt()

        val timeText = "${DateTimeUtils.formatTime(appointment.startTimeMillis)} - ${DateTimeUtils.formatTime(appointment.endTimeMillis)}"
        val title = "${appointment.clientName} • ${appointment.title}"
        val addressLine = appointment.addressSnapshot.takeIf { it.isNotBlank() }?.let { "\nLocal: $it" } ?: ""
        val bigText = "${appointment.category.label}\nHorário: $timeText$addressLine"

        val detailsPending = createOpenAppPendingIntent(
            appointmentId = appointment.id,
            openAction = OPEN_ACTION_DETAILS,
            requestCode = notifId * 10 + 1
        )
        val completePending = createOpenAppPendingIntent(
            appointmentId = appointment.id,
            openAction = OPEN_ACTION_COMPLETE,
            requestCode = notifId * 10 + 2
        )
        val reschedulePending = createOpenAppPendingIntent(
            appointmentId = appointment.id,
            openAction = OPEN_ACTION_RESCHEDULE,
            requestCode = notifId * 10 + 3
        )

        val confirmIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_CONFIRM
            putExtra(EXTRA_APPOINTMENT_ID, appointment.id)
        }
        val confirmPending = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 4,
            confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DISMISS
            putExtra(EXTRA_APPOINTMENT_ID, appointment.id)
        }
        val dismissPending = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 5,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIconBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_art)
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setColor(0xFF14D2FF.toInt())
            .setLargeIcon(largeIconBitmap)
            .setContentTitle(title)
            .setContentText("${appointment.category.label} • $timeText")
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(if (soundEnabled) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(detailsPending)

        if (appointment.status == AppointmentStatus.SCHEDULED) {
            builder.addAction(0, "Confirmar", confirmPending)
            builder.addAction(0, "Concluir", completePending)
            builder.addAction(0, "Reagendar", reschedulePending)
        } else {
            builder.addAction(0, "Concluir", completePending)
            builder.addAction(0, "Reagendar", reschedulePending)
            builder.addAction(0, "Dispensar", dismissPending)
        }

        try {
            notificationManager.notify(notifId, builder.build())
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted
        }
    }

    fun cancelNotification(appointmentId: Long) {
        notificationManager.cancel(appointmentId.toInt())
    }

    private fun createOpenAppPendingIntent(
        appointmentId: Long,
        openAction: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_APPOINTMENT_ID, appointmentId)
            putExtra(EXTRA_OPEN_ACTION, openAction)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
