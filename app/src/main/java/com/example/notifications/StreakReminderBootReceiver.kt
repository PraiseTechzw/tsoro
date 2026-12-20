package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.progression.ProgressionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restores the daily 7 PM streak reminder alarm after device reboot or app update
 * whenever the player has reminders enabled.
 */
class StreakReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val enabled = ProgressionStore(appContext).snapshotFlow.first().reminderEnabled
                if (enabled) {
                    StreakReminderScheduler.scheduleDailyReminder(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
