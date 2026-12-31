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
    companion object {
        const val REMINDER_PREVIOUS_SATURDAY = -1
        const val REMINDER_PREVIOUS_SUNDAY = -2

        fun isValidReminderRule(code: Int): Boolean =
            code >= 0 || code == REMINDER_PREVIOUS_SATURDAY || code == REMINDER_PREVIOUS_SUNDAY

        fun sortReminderRules(codes: List<Int>): List<Int> {
            return codes
                .filter { isValidReminderRule(it) }
                .distinct()
                .sortedWith(
                    compareBy<Int>(
                        {
                            when (it) {
                                REMINDER_PREVIOUS_SATURDAY -> 0
                                REMINDER_PREVIOUS_SUNDAY -> 1
                                0 -> 3
                                else -> 2
                            }
                        },
                        { if (it > 0) -it else 0 }
                    )
                )
        }

        fun formatReminderRuleChipLabel(code: Int): String = when (code) {
            REMINDER_PREVIOUS_SATURDAY -> "Thứ 7 trước đó"
            REMINDER_PREVIOUS_SUNDAY -> "Chủ nhật trước đó"
            0 -> "Đúng ngày"
            else -> "Trước $code ngày"
        }

        fun formatReminderRuleSummaryLabel(code: Int): String = when (code) {
            REMINDER_PREVIOUS_SATURDAY -> "thứ 7 trước đó"
            REMINDER_PREVIOUS_SUNDAY -> "chủ nhật trước đó"
            0 -> "đúng ngày"
            else -> "trước $code ngày"
        }

        /**
         * Tính ngày dương lịch gửi nhắc nhở cho một lần diễn ra cụ thể của sự kiện.
         */
        fun resolveReminderDate(occurrence: SolarDate, ruleCode: Int): SolarDate {
            val jd = VietnameseLunarCalendar.jdFromDate(occurrence.day, occurrence.month, occurrence.year)
            // jd % 7 == 0 là Thứ Hai ... 5 là Thứ Bảy, 6 là Chủ Nhật
            val dow = ((jd % 7) + 7) % 7
            return when (ruleCode) {
                REMINDER_PREVIOUS_SATURDAY -> {
                    val back = ((dow - 5 + 7) % 7).let { if (it == 0) 7 else it }
                    VietnameseLunarCalendar.addDays(occurrence, -back)
                }

                REMINDER_PREVIOUS_SUNDAY -> {
                    val back = ((dow - 6 + 7) % 7).let { if (it == 0) 7 else it }
                    VietnameseLunarCalendar.addDays(occurrence, -back)
                }

                else -> VietnameseLunarCalendar.addDays(occurrence, -ruleCode.coerceAtLeast(0))
            }
        }
    }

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
        val sorted = sortReminderRules(reminderDaysBefore)
        if (sorted.isEmpty()) return "Không nhắc nhở"
        val parts = sorted.map { formatReminderRuleSummaryLabel(it) }
        val time = "%02d:%02d".format(reminderHour, reminderMinute)
        return "Nhắc ${parts.joinToString(", ")} lúc $time"
    }
}
