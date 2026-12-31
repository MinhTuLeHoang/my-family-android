package com.minhtu.myfamily.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VietnameseLunarCalendarTest {

    @Test
    fun knownTetDates_convertCorrectly() {
        val tet2024 = VietnameseLunarCalendar.solarToLunar(10, 2, 2024)
        assertEquals(LunarDate(1, 1, 2024, false), tet2024)
        assertEquals("Giáp Thìn", VietnameseLunarCalendar.canChiYear(tet2024.year))

        val tet2025 = VietnameseLunarCalendar.solarToLunar(29, 1, 2025)
        assertEquals(LunarDate(1, 1, 2025, false), tet2025)
        assertEquals("Ất Tỵ", VietnameseLunarCalendar.canChiYear(tet2025.year))

        val tet2026 = VietnameseLunarCalendar.solarToLunar(17, 2, 2026)
        assertEquals(LunarDate(1, 1, 2026, false), tet2026)
        assertEquals("Bính Ngọ", VietnameseLunarCalendar.canChiYear(tet2026.year))

        val tet2027 = VietnameseLunarCalendar.solarToLunar(6, 2, 2027)
        assertEquals(LunarDate(1, 1, 2027, false), tet2027)
        assertEquals("Đinh Mùi", VietnameseLunarCalendar.canChiYear(tet2027.year))
    }

    @Test
    fun leapMonths_detectedCorrectly() {
        assertEquals(2, VietnameseLunarCalendar.getLeapMonthOfYear(2023))
        assertEquals(0, VietnameseLunarCalendar.getLeapMonthOfYear(2024))
        assertEquals(6, VietnameseLunarCalendar.getLeapMonthOfYear(2025))
    }

    @Test
    fun roundTrip_solarToLunarToSolar_isExactAcross2023To2027() {
        var current = SolarDate(1, 1, 2023)
        val end = SolarDate(31, 12, 2027)
        while (current <= end) {
            val lunar = VietnameseLunarCalendar.solarToLunar(current.day, current.month, current.year)
            val back = VietnameseLunarCalendar.lunarToSolar(
                lunar.day,
                lunar.month,
                lunar.year,
                lunar.isLeapMonth
            )
            assertEquals("Round-trip failed for $current -> $lunar", current, back)
            current = VietnameseLunarCalendar.addDays(current, 1)
        }
    }

    @Test
    fun yearlyLunarEvent_23Month4_findsNextOccurrenceAndMatchesExactDate() {
        val deathAnniversary = CalendarEvent(
            title = "Giỗ ông nội",
            calendarType = CalendarType.LUNAR,
            day = 23,
            month = 4,
            year = 2026,
            isLeapMonth = false,
            repeatType = RepeatType.YEARLY,
            reminderEnabled = true,
            reminderDaysBefore = listOf(3, 0)
        )

        val expected2026 = VietnameseLunarCalendar.lunarToSolar(23, 4, 2026, false)
        assertNotNull(expected2026)

        val nextFromStartOf2026 = VietnameseLunarCalendar.getNextOccurrence(
            deathAnniversary,
            SolarDate(1, 1, 2026)
        )
        assertEquals(expected2026, nextFromStartOf2026)
        assertTrue(VietnameseLunarCalendar.doesEventOccurOn(deathAnniversary, expected2026!!))

        // 3 ngày trước ngày giỗ
        val threeDaysBefore = VietnameseLunarCalendar.addDays(expected2026, -3)
        assertEquals(3, VietnameseLunarCalendar.daysBetween(threeDaysBefore, expected2026))
        assertFalse(VietnameseLunarCalendar.doesEventOccurOn(deathAnniversary, threeDaysBefore))

        // Sau ngày giỗ 1 ngày -> phải nhảy sang năm âm lịch 2027
        val dayAfter = VietnameseLunarCalendar.addDays(expected2026, 1)
        val expected2027 = VietnameseLunarCalendar.lunarToSolar(23, 4, 2027, false)
        assertEquals(expected2027, VietnameseLunarCalendar.getNextOccurrence(deathAnniversary, dayAfter))
    }

    @Test
    fun oneTimeEvent_returnsNullWhenPast() {
        val onceEvent = CalendarEvent(
            title = "Họp gia đình",
            calendarType = CalendarType.SOLAR,
            day = 10,
            month = 5,
            year = 2025,
            repeatType = RepeatType.NONE
        )
        assertEquals(SolarDate(10, 5, 2025), VietnameseLunarCalendar.getNextOccurrence(onceEvent, SolarDate(1, 5, 2025)))
        assertNull(VietnameseLunarCalendar.getNextOccurrence(onceEvent, SolarDate(11, 5, 2025)))
    }

    @Test
    fun weekendReminderRules_resolveToPreviousSaturdayAndSunday() {
        // 08/06/2026 là Thứ Hai
        val monday = SolarDate(8, 6, 2026)
        assertEquals(
            SolarDate(6, 6, 2026),
            CalendarEvent.resolveReminderDate(monday, CalendarEvent.REMINDER_PREVIOUS_SATURDAY)
        )
        assertEquals(
            SolarDate(7, 6, 2026),
            CalendarEvent.resolveReminderDate(monday, CalendarEvent.REMINDER_PREVIOUS_SUNDAY)
        )

        // 06/06/2026 là Thứ Bảy -> Thứ 7 trước đó phải là 30/05/2026 (7 ngày trước)
        val saturday = SolarDate(6, 6, 2026)
        assertEquals(
            SolarDate(30, 5, 2026),
            CalendarEvent.resolveReminderDate(saturday, CalendarEvent.REMINDER_PREVIOUS_SATURDAY)
        )
        assertEquals(
            SolarDate(31, 5, 2026),
            CalendarEvent.resolveReminderDate(saturday, CalendarEvent.REMINDER_PREVIOUS_SUNDAY)
        )

        // 07/06/2026 là Chủ Nhật -> Chủ nhật trước đó phải là 31/05/2026 (7 ngày trước)
        val sunday = SolarDate(7, 6, 2026)
        assertEquals(
            SolarDate(6, 6, 2026),
            CalendarEvent.resolveReminderDate(sunday, CalendarEvent.REMINDER_PREVIOUS_SATURDAY)
        )
        assertEquals(
            SolarDate(31, 5, 2026),
            CalendarEvent.resolveReminderDate(sunday, CalendarEvent.REMINDER_PREVIOUS_SUNDAY)
        )
    }
}
