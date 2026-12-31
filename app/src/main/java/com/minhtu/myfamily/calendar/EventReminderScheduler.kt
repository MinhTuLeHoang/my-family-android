package com.minhtu.myfamily.calendar

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object EventReminderScheduler {

    const val CHANNEL_ID = "calendar_reminders"
    const val ACTION_SHOW_REMINDER = "com.minhtu.myfamily.action.CALENDAR_REMINDER"

    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_DAYS_BEFORE = "extra_days_before"
    const val EXTRA_OCCURRENCE_YEAR = "extra_occurrence_year"
    const val EXTRA_OCCURRENCE_MONTH = "extra_occurrence_month"
    const val EXTRA_OCCURRENCE_DAY = "extra_occurrence_day"

    private const val PREF_NAME = "calendar_reminder_state"
    private const val KEY_PREFIX_CODES = "codes_"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Nhắc nhở lịch âm dương",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Thông báo nhắc trước các ngày giỗ, sinh nhật và sự kiện gia đình."
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun scheduleForEvent(context: Context, event: CalendarEvent) {
        val appContext = context.applicationContext
        cancelForEvent(appContext, event.id)
        if (!event.reminderEnabled || event.reminderDaysBefore.isEmpty()) return

        ensureNotificationChannel(appContext)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nowMillis = System.currentTimeMillis()
        val today = todaySolarDate()
        val scheduledCodes = HashSet<String>()

        event.reminderDaysBefore.filter { CalendarEvent.isValidReminderRule(it) }.distinct().forEach { ruleCode ->
            val trigger = findNextTrigger(event, ruleCode, today, nowMillis) ?: return@forEach
            val requestCode = buildRequestCode(event.id, ruleCode)
            val intent = Intent(appContext, EventReminderReceiver::class.java).apply {
                action = ACTION_SHOW_REMINDER
                putExtra(EXTRA_EVENT_ID, event.id)
                putExtra(EXTRA_DAYS_BEFORE, trigger.actualDaysBefore)
                putExtra(EXTRA_OCCURRENCE_YEAR, trigger.occurrence.year)
                putExtra(EXTRA_OCCURRENCE_MONTH, trigger.occurrence.month)
                putExtra(EXTRA_OCCURRENCE_DAY, trigger.occurrence.day)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            trigger.triggerAtMillis,
                            pendingIntent
                        )
                    } else {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            trigger.triggerAtMillis,
                            pendingIntent
                        )
                    }
                } else {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        trigger.triggerAtMillis,
                        pendingIntent
                    )
                }
                scheduledCodes.add(requestCode.toString())
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    trigger.triggerAtMillis,
                    pendingIntent
                )
                scheduledCodes.add(requestCode.toString())
            }
        }

        if (scheduledCodes.isNotEmpty()) {
            appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_PREFIX_CODES + event.id, scheduledCodes)
                .apply()
        }
    }

    fun cancelForEvent(context: Context, eventId: String) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val savedCodes = prefs.getStringSet(KEY_PREFIX_CODES + eventId, emptySet()).orEmpty()
        savedCodes.forEach { codeStr ->
            val requestCode = codeStr.toIntOrNull() ?: return@forEach
            val intent = Intent(appContext, EventReminderReceiver::class.java).apply {
                action = ACTION_SHOW_REMINDER
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
        prefs.edit().remove(KEY_PREFIX_CODES + eventId).apply()
    }

    fun cancelAll(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        prefs.all.keys.filter { it.startsWith(KEY_PREFIX_CODES) }.forEach { key ->
            val savedCodes = prefs.getStringSet(key, emptySet()).orEmpty()
            savedCodes.forEach { codeStr ->
                val requestCode = codeStr.toIntOrNull() ?: return@forEach
                val intent = Intent(appContext, EventReminderReceiver::class.java).apply {
                    action = ACTION_SHOW_REMINDER
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    appContext,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pendingIntent != null) {
                    alarmManager.cancel(pendingIntent)
                    pendingIntent.cancel()
                }
            }
        }
        prefs.edit().clear().apply()
    }

    fun rescheduleAll(context: Context) {
        val appContext = context.applicationContext
        cancelAll(appContext)
        val events = CalendarEventDbHelper.getInstance(appContext).getAllEvents()
        events.forEach { event ->
            if (event.reminderEnabled) {
                scheduleForEvent(appContext, event)
            }
        }
    }

    fun todaySolarDate(): SolarDate {
        val cal = Calendar.getInstance()
        return SolarDate(
            day = cal.get(Calendar.DAY_OF_MONTH),
            month = cal.get(Calendar.MONTH) + 1,
            year = cal.get(Calendar.YEAR)
        )
    }

    private data class TriggerInfo(
        val occurrence: SolarDate,
        val actualDaysBefore: Int,
        val triggerAtMillis: Long
    )

    private fun findNextTrigger(
        event: CalendarEvent,
        ruleCode: Int,
        today: SolarDate,
        nowMillis: Long
    ): TriggerInfo? {
        var searchFrom = today
        repeat(3) {
            val occurrence = VietnameseLunarCalendar.getNextOccurrence(event, searchFrom) ?: return null
            val remindDate = CalendarEvent.resolveReminderDate(occurrence, ruleCode)
            val actualDaysBefore = VietnameseLunarCalendar.daysBetween(remindDate, occurrence).coerceAtLeast(0)
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, remindDate.year)
                set(Calendar.MONTH, remindDate.month - 1)
                set(Calendar.DAY_OF_MONTH, remindDate.day)
                set(Calendar.HOUR_OF_DAY, event.reminderHour)
                set(Calendar.MINUTE, event.reminderMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis > nowMillis + 5_000L) {
                return TriggerInfo(occurrence, actualDaysBefore, cal.timeInMillis)
            }
            if (event.repeatType == RepeatType.NONE) return null
            searchFrom = VietnameseLunarCalendar.addDays(occurrence, 1)
        }
        return null
    }

    private fun buildRequestCode(eventId: String, ruleCode: Int): Int {
        return ("$eventId:$ruleCode").hashCode()
    }
}
