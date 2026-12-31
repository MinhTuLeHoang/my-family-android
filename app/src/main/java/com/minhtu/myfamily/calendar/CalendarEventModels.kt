package com.minhtu.myfamily.calendar

import java.util.UUID

enum class CalendarType {
    SOLAR,
    LUNAR;

    fun displayName(): String = when (this) {
        SOLAR -> "Dương lịch"
        LUNAR -> "Âm lịch"
    }

    companion object {
        fun fromName(name: String?): CalendarType = when (name?.uppercase()) {
            "LUNAR" -> LUNAR
            else -> SOLAR
        }
    }
}

enum class RepeatType {
    NONE,
    YEARLY;

    fun displayName(): String = when (this) {
        NONE -> "Một lần"
        YEARLY -> "Hằng năm"
    }

    companion object {
        fun fromName(name: String?): RepeatType = when (name?.uppercase()) {
            "YEARLY" -> YEARLY
            else -> NONE
        }
    }
}

data class CalendarEvent(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val note: String = "",
    val calendarType: CalendarType = CalendarType.LUNAR,
    val day: Int,
    val month: Int,
    val year: Int,
    val isLeapMonth: Boolean = false,
    val repeatType: RepeatType = RepeatType.YEARLY,
    val reminderEnabled: Boolean = true,
    val reminderDaysBefore: List<Int> = listOf(3, 0),
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun formatDateRule(): String {
        val leapText = if (calendarType == CalendarType.LUNAR && isLeapMonth) " nhuận" else ""
        val typeText = if (calendarType == CalendarType.LUNAR) "âm lịch" else "dương lịch"
        return if (repeatType == RepeatType.YEARLY) {
            "%02d/%02d%s %s (hằng năm)".format(day, month, leapText, typeText)
        } else {
            "%02d/%02d/%04d%s %s".format(day, month, year, leapText, typeText)
        }
    }

    fun formatReminderSummary(): String {
        if (!reminderEnabled || reminderDaysBefore.isEmpty()) return "Không nhắc nhở"
        val sorted = reminderDaysBefore.distinct().sortedDescending()
        val parts = sorted.map { days ->
            if (days == 0) "đúng ngày" else "trước $days ngày"
        }
        val time = "%02d:%02d".format(reminderHour, reminderMinute)
        return "Nhắc ${parts.joinToString(", ")} lúc $time"
    }
}
