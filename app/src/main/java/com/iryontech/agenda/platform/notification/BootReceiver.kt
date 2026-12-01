package com.iryontech.agenda.platform.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.iryontech.agenda.domain.service.ReminderSync
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var reminderSync: ReminderSync

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    reminderSync.rescheduleAllPending()
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
