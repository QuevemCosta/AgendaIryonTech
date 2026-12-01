package com.iryontech.agenda.platform.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.iryontech.agenda.data.repository.AppointmentRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_CONFIRM = "com.iryontech.agenda.ACTION_CONFIRM"
        const val ACTION_DISMISS = "com.iryontech.agenda.ACTION_DISMISS"
    }

    @Inject lateinit var appointmentRepository: AppointmentRepository
    @Inject lateinit var notificationHelper: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val appointmentId = intent.getLongExtra(NotificationHelper.EXTRA_APPOINTMENT_ID, -1L)
        if (appointmentId <= 0L) return

        notificationHelper.cancelNotification(appointmentId)

        if (intent.action == ACTION_CONFIRM) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    appointmentRepository.confirmAppointment(appointmentId)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
