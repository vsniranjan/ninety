package com.niranjan.ninety.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.WorkManager
import com.niranjan.ninety.NinetyApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as NinetyApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    WorkManager.getInstance(app).cancelUniqueWork("ninety.evening_reminder")
                }
                val container = app.container
                // Arm tomorrow first so a notification failure cannot break the daily chain.
                container.reminders.reconcile()
                if (intent.action == ReminderScheduler.REMIND) {
                    ReminderNotifier.runCheck(app, container.repository, container.clock)
                }
            } catch (error: Exception) {
                Log.e("ReminderAlarmReceiver", "Could not process reminder", error)
            } finally {
                pending.finish()
            }
        }
    }
}
