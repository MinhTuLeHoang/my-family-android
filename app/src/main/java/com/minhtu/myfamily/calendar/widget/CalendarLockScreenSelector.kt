package com.minhtu.myfamily.calendar.widget

import com.minhtu.myfamily.calendar.CalendarEvent
import com.minhtu.myfamily.calendar.SolarDate
import com.minhtu.myfamily.calendar.VietnameseLunarCalendar

data class LockScreenEventItem(
    val event: CalendarEvent,
    val occurrence: SolarDate,
    val daysUntil: Int
)

data class LockScreenEventSelection(
    val visibleItems: List<LockScreenEventItem>,
    val extraCount: Int,
    val totalCount: Int,
    val usedMonthFallback: Boolean
) {
    val isEmpty: Boolean get() = totalCount == 0
}

object CalendarLockScreenSelector {

    const val MAX_VISIBLE_EVENTS = 3
    const val PRIMARY_WINDOW_DAYS = 7
    const val FALLBACK_WINDOW_DAYS = 30

    /**
     * Quy tắc lọc sự kiện cho widget màn hình khóa:
     * 1. Lấy sự kiện hôm nay (0 ngày) + sắp tới trong <= 7 ngày.
     * 2. Nếu tổng = 0, mở rộng sang lấy sự kiện sắp tới trong <= 30 ngày (1 tháng).
     * 3. Hiển thị tối đa 3 sự kiện; nếu tổng > 3 thì trả về extraCount = tổng - 3 để hiện "+n".
     */
    fun select(
        events: List<CalendarEvent>,
        today: SolarDate
    ): LockScreenEventSelection {
        val candidates = events.mapNotNull { event ->
            val next = VietnameseLunarCalendar.getNextOccurrence(event, today) ?: return@mapNotNull null
            val daysUntil = VietnameseLunarCalendar.daysBetween(today, next)
            if (daysUntil < 0) null else LockScreenEventItem(event, next, daysUntil)
        }.sortedWith(
            compareBy<LockScreenEventItem> { it.daysUntil }
                .thenBy { it.event.title.lowercase() }
        )

        val within7Days = candidates.filter { it.daysUntil <= PRIMARY_WINDOW_DAYS }
        val (selectedList, usedFallback) = if (within7Days.isNotEmpty()) {
            within7Days to false
        } else {
            candidates.filter { it.daysUntil in 1..FALLBACK_WINDOW_DAYS } to true
        }

        val total = selectedList.size
        val visible = selectedList.take(MAX_VISIBLE_EVENTS)
        val extra = (total - visible.size).coerceAtLeast(0)

        return LockScreenEventSelection(
            visibleItems = visible,
            extraCount = extra,
            totalCount = total,
            usedMonthFallback = usedFallback
        )
    }
}
