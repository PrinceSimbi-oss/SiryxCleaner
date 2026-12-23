package com.simbi.siryxcleaner.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Programme un rappel unique pour le prochain jour coché; Android peut le différer en mode économie. */
object ReminderScheduler {
    private const val WORK_NAME = "siryxcleaner_custom_reminder"
    private const val LEGACY_WORK_NAME = "siryxcleaner_reminder"
    private const val PREFS = "siryxcleaner"

    fun replaceSchedule(context: Context) {
        val manager = WorkManager.getInstance(context)
        manager.cancelUniqueWork(LEGACY_WORK_NAME)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("reminder", false)) {
            manager.cancelUniqueWork(WORK_NAME)
            return
        }
        enqueueNext(context, ExistingWorkPolicy.REPLACE)
    }

    /** Appelée par le worker après chaque passage pour ajouter l'occurrence suivante à la chaîne. */
    fun enqueueNext(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.APPEND_OR_REPLACE) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("reminder", false)) return
        val selectedDays = prefs.getStringSet("reminder_days", setOf("2", "5", "1"))
            .orEmpty().mapNotNull { it.toIntOrNull() }
            .filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.toSet()
            .ifEmpty { setOf(Calendar.MONDAY, Calendar.THURSDAY, Calendar.SUNDAY) }
        val hour = prefs.getInt("reminder_hour", 19).coerceIn(0, 23)
        val minute = prefs.getInt("reminder_minute", 0).coerceIn(0, 59)
        val now = Calendar.getInstance()
        var next: Calendar? = null
        for (offset in 0..7) {
            val candidate = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (candidate.get(Calendar.DAY_OF_WEEK) in selectedDays && candidate.timeInMillis > now.timeInMillis) {
                next = candidate
                break
            }
        }
        val target = next ?: return
        val delayMs = (target.timeInMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .addTag(WORK_NAME)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
    }
}
