package com.minhtu.myfamily.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarEnhancedReminderPrefsTest {

    @Test
    fun selectsEventOccurringTodayAndIgnoresDisabled() {
        val today = SolarDate(day = 15, month = 6, year = 2027)
        val enabledToday = CalendarEvent(
            id = "e1",
            title = "Sinh nhật mẹ",
            calendarType = CalendarType.SOLAR,
            day = 15,
            month = 6,
            year = 2027,
            repeatType = RepeatType.YEARLY,
            reminderEnabled = true,
            reminderDaysBefore = listOf(0)
        )
        val disabledToday = CalendarEvent(
            id = "e2",
            title = "Sự kiện đã tắt nhắc",
            calendarType = CalendarType.SOLAR,
            day = 15,
            month = 6,
            year = 2027,
            repeatType = RepeatType.YEARLY,
            reminderEnabled = false,
            reminderDaysBefore = listOf(0)
        )

        val selected = CalendarEnhancedReminderPrefs.selectEventsForToday(
            listOf(enabledToday, disabledToday),
            today
        )

        assertEquals(1, selected.size)
        assertEquals("e1", selected.first().event.id)
        assertEquals(0, selected.first().daysUntil)
    }

    @Test
    fun selectsUpcomingEventWhenTodayMatchesReminderRule() {
        val today = SolarDate(day = 12, month = 6, year = 2027)
        val upcomingMatch = CalendarEvent(
            id = "e3",
            title = "Ngày kỷ niệm",
            calendarType = CalendarType.SOLAR,
            day = 15,
            month = 6,
            year = 2027,
            repeatType = RepeatType.YEARLY,
            reminderEnabled = true,
            reminderDaysBefore = listOf(3, 0)
        )
        val upcomingNoMatch = CalendarEvent(
            id = "e4",
            title = "Ngày xa hơn",
            calendarType = CalendarType.SOLAR,
            day = 25,
            month = 6,
            year = 2027,
            repeatType = RepeatType.YEARLY,
            reminderEnabled = true,
            reminderDaysBefore = listOf(3, 0)
        )

        val selected = CalendarEnhancedReminderPrefs.selectEventsForToday(
            listOf(upcomingMatch, upcomingNoMatch),
            today
        )

        assertEquals(1, selected.size)
        assertEquals("e3", selected.first().event.id)
        assertEquals(3, selected.first().daysUntil)
    }

    @Test
    fun filterPendingItemsRespectsSnoozeAndAcknowledgement() {
        val today = SolarDate(day = 15, month = 6, year = 2027)
        val item1 = UnlockReminderItem(
            event = CalendarEvent(
                id = "a",
                title = "Sự kiện A",
                calendarType = CalendarType.SOLAR,
                day = 15,
                month = 6,
                year = 2027
            ),
            occurrence = today,
            daysUntil = 0
        )
        val item2 = UnlockReminderItem(
            event = CalendarEvent(
                id = "b",
                title = "Sự kiện B",
                calendarType = CalendarType.SOLAR,
                day = 15,
                month = 6,
                year = 2027
            ),
            occurrence = today,
            daysUntil = 0
        )

        val snoozed = CalendarEnhancedReminderPrefs.filterPendingItems(
            items = listOf(item1, item2),
            acknowledgedIds = emptySet(),
            nowMillis = 1_000L,
            snoozeUntilMillis = 5_000L
        )
        assertTrue(snoozed.isEmpty())

        val afterAck = CalendarEnhancedReminderPrefs.filterPendingItems(
            items = listOf(item1, item2),
            acknowledgedIds = setOf("a"),
            nowMillis = 10_000L,
            snoozeUntilMillis = 5_000L
        )
        assertEquals(1, afterAck.size)
        assertEquals("b", afterAck.first().event.id)
    }
}
