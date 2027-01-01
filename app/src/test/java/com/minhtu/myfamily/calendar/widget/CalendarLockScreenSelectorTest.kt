package com.minhtu.myfamily.calendar.widget

import com.minhtu.myfamily.calendar.CalendarEvent
import com.minhtu.myfamily.calendar.CalendarType
import com.minhtu.myfamily.calendar.RepeatType
import com.minhtu.myfamily.calendar.SolarDate
import com.minhtu.myfamily.calendar.VietnameseLunarCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarLockScreenSelectorTest {

    private val today = SolarDate(1, 1, 2027)

    private fun solarEvent(title: String, offsetDays: Int): CalendarEvent {
        val target = VietnameseLunarCalendar.addDays(today, offsetDays)
        return CalendarEvent(
            title = title,
            calendarType = CalendarType.SOLAR,
            day = target.day,
            month = target.month,
            year = target.year,
            repeatType = RepeatType.NONE
        )
    }

    @Test
    fun emptyWhenNoEvents() {
        val result = CalendarLockScreenSelector.select(emptyList(), today)
        assertTrue(result.isEmpty)
        assertEquals(0, result.totalCount)
        assertEquals(0, result.extraCount)
    }

    @Test
    fun uses7DayWindowAndExcludesFartherEventsWhenNonEmpty() {
        val events = listOf(
            solarEvent("Hôm nay", 0),
            solarEvent("Ngày 7", 7),
            solarEvent("Ngày 12", 12)
        )
        val result = CalendarLockScreenSelector.select(events, today)
        assertFalse(result.usedMonthFallback)
        assertEquals(2, result.totalCount)
        assertEquals(2, result.visibleItems.size)
        assertEquals(0, result.extraCount)
        assertEquals(listOf("Hôm nay", "Ngày 7"), result.visibleItems.map { it.event.title })
    }

    @Test
    fun capsAtThreeEventsAndComputesExtraCount() {
        val events = listOf(
            solarEvent("Sự kiện 0", 0),
            solarEvent("Sự kiện 1", 1),
            solarEvent("Sự kiện 2", 2),
            solarEvent("Sự kiện 3", 5),
            solarEvent("Sự kiện 4", 7)
        )
        val result = CalendarLockScreenSelector.select(events, today)
        assertFalse(result.usedMonthFallback)
        assertEquals(5, result.totalCount)
        assertEquals(3, result.visibleItems.size)
        assertEquals(2, result.extraCount)
        assertEquals(listOf("Sự kiện 0", "Sự kiện 1", "Sự kiện 2"), result.visibleItems.map { it.event.title })
    }

    @Test
    fun fallsBackTo30DaysWhenTodayAnd7DaysAreEmpty() {
        val events = listOf(
            solarEvent("Ngày 10", 10),
            solarEvent("Ngày 20", 20),
            solarEvent("Ngày 25", 25),
            solarEvent("Ngày 30", 30),
            solarEvent("Ngày 45", 45)
        )
        val result = CalendarLockScreenSelector.select(events, today)
        assertTrue(result.usedMonthFallback)
        assertEquals(4, result.totalCount)
        assertEquals(3, result.visibleItems.size)
        assertEquals(1, result.extraCount)
        assertEquals(listOf("Ngày 10", "Ngày 20", "Ngày 25"), result.visibleItems.map { it.event.title })
    }

    @Test
    fun returnsEmptyWhenAllEventsBeyond30Days() {
        val events = listOf(solarEvent("Xa lắm", 40))
        val result = CalendarLockScreenSelector.select(events, today)
        assertTrue(result.isEmpty)
        assertEquals(0, result.totalCount)
    }
}
