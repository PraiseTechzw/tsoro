package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * Schedules/cancels a battery-friendly inexact daily evening reminder (around 7:00 PM local time).
 * Uses AlarmManager.setInexactRepeating so no SCHEDULE_EXACT_ALARM permission is needed.
 */
object StreakReminderScheduler {

    private const val REQUEST_CODE = 7042
    private const val PREFS_NAME = "tsoro_ui_prefs"
    private const val KEY_REMINDER_HOUR = "reminder_hour_of_day"
    const val DEFAULT_REMINDER_HOUR = 19

    fun getSavedReminderHour(context: Context): Int {
        return runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_REMINDER_HOUR, DEFAULT_REMINDER_HOUR)
                .coerceIn(6, 22)
        }.getOrDefault(DEFAULT_REMINDER_HOUR)
    }

    fun setSavedReminderHour(context: Context, hourOfDay: Int) {
        val clamped = hourOfDay.coerceIn(6, 22)
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_REMINDER_HOUR, clamped)
                .apply()
        }
    }

    fun formatHourLabel(hourOfDay: Int): String {
        val h = hourOfDay.coerceIn(0, 23)
        return when {
            h == 0 -> "12:00 AM"
            h < 12 -> "$h:00 AM"
            h == 12 -> "12:00 PM"
            else -> "${h - 12}:00 PM"
        }
    }

    fun scheduleDailyReminder(context: Context, hourOfDay: Int = getSavedReminderHour(context)) {
        val clampedHour = hourOfDay.coerceIn(6, 22)
        setSavedReminderHour(context, clampedHour)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        StreakReminderReceiver.ensureChannel(context)

        val intent = Intent(context, StreakReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, clampedHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        runCatching {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        }
    }

    fun cancelDailyReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, StreakReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.cancel(pendingIntent)
        }
    }
}
