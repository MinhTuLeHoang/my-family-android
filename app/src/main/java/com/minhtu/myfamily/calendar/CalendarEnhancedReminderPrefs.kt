package com.minhtu.myfamily.calendar

import android.content.Context

data class UnlockReminderItem(
    val event: CalendarEvent,
    val occurrence: SolarDate,
    val daysUntil: Int
)

object CalendarEnhancedReminderPrefs {

    private const val PREF_NAME = "calendar_enhanced_reminder_prefs"
    private const val KEY_ENABLED = "enhanced_enabled"
    private const val KEY_ACK_DATE = "ack_date"
    private const val KEY_ACK_EVENT_IDS = "ack_event_ids"
    private const val KEY_SNOOZE_UNTIL_MILLIS = "snooze_until_millis"

    const val SNOOZE_DURATION_MILLIS = 60L * 60L * 1000L // 1 giờ

    fun isEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun getAcknowledgedIdsForDate(context: Context, date: SolarDate): Set<String> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val savedDate = prefs.getString(KEY_ACK_DATE, null)
        if (savedDate != dateKey(date)) return emptySet()
        return prefs.getStringSet(KEY_ACK_EVENT_IDS, emptySet()).orEmpty().toSet()
    }

    fun acknowledgeEventsForDate(context: Context, date: SolarDate, eventIds: Collection<String>) {
        if (eventIds.isEmpty()) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val key = dateKey(date)
        val existing = if (prefs.getString(KEY_ACK_DATE, null) == key) {
            prefs.getStringSet(KEY_ACK_EVENT_IDS, emptySet()).orEmpty().toMutableSet()
        } else {
            mutableSetOf()
        }
        existing.addAll(eventIds)
        prefs.edit()
            .putString(KEY_ACK_DATE, key)
            .putStringSet(KEY_ACK_EVENT_IDS, existing)
            .putLong(KEY_SNOOZE_UNTIL_MILLIS, 0L)
            .apply()
    }

    fun getSnoozeUntilMillis(context: Context): Long {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_SNOOZE_UNTIL_MILLIS, 0L)
    }

    fun snooze(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SNOOZE_UNTIL_MILLIS, nowMillis + SNOOZE_DURATION_MILLIS)
            .apply()
    }

    fun clearSnooze(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SNOOZE_UNTIL_MILLIS, 0L)
            .apply()
    }

    fun dateKey(date: SolarDate): String {
        return "%04d-%02d-%02d".format(date.year, date.month, date.day)
    }

    /**
     * Chọn các sự kiện cần hiện cửa sổ nhắc nổi vào ngày [today]:
     * - Sự kiện đang bật nhắc nhở (`reminderEnabled == true`).
     * - Diễn ra ngay hôm nay (`daysUntil == 0`), HOẶC hôm nay trùng với 1 mốc nhắc trước của lần diễn ra kế tiếp.
     */
    fun selectEventsForToday(
        events: List<CalendarEvent>,
        today: SolarDate
    ): List<UnlockReminderItem> {
        val result = ArrayList<UnlockReminderItem>()
        for (event in events) {
            if (!event.reminderEnabled) continue

            if (VietnameseLunarCalendar.doesEventOccurOn(event, today)) {
                result.add(UnlockReminderItem(event = event, occurrence = today, daysUntil = 0))
                continue
            }

            val next = VietnameseLunarCalendar.getNextOccurrence(event, today) ?: continue
            val matchesRuleToday = event.reminderDaysBefore
                .filter { CalendarEvent.isValidReminderRule(it) }
                .any { ruleCode -> CalendarEvent.resolveReminderDate(next, ruleCode) == today }

            if (matchesRuleToday) {
                val daysUntil = VietnameseLunarCalendar.daysBetween(today, next).coerceAtLeast(0)
                result.add(UnlockReminderItem(event = event, occurrence = next, daysUntil = daysUntil))
            }
        }

        return result.sortedWith(
            compareBy<UnlockReminderItem> { it.daysUntil }
                .thenBy { it.event.title.lowercase() }
        )
    }

    /**
     * Lọc bỏ những sự kiện đã được người dùng bấm "Đã nhớ hôm nay" hoặc đang trong thời gian hoãn nhắc.
     */
    fun filterPendingItems(
        items: List<UnlockReminderItem>,
        acknowledgedIds: Set<String>,
        nowMillis: Long,
        snoozeUntilMillis: Long
    ): List<UnlockReminderItem> {
        if (nowMillis < snoozeUntilMillis) return emptyList()
        return items.filter { it.event.id !in acknowledgedIds }
    }
}
