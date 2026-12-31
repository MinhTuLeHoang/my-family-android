package com.minhtu.myfamily.calendar

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

data class SolarDate(
    val day: Int,
    val month: Int,
    val year: Int
) : Comparable<SolarDate> {
    override fun compareTo(other: SolarDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun formatShort(): String = "%02d/%02d/%04d".format(day, month, year)
}

data class LunarDate(
    val day: Int,
    val month: Int,
    val year: Int,
    val isLeapMonth: Boolean = false
) {
    fun formatCellLabel(): String {
        return if (day == 1) {
            if (isLeapMonth) "1/${month}N" else "1/$month"
        } else {
            day.toString()
        }
    }

    fun formatShort(): String {
        val leapSuffix = if (isLeapMonth) " (nhuận)" else ""
        return "%02d/%02d%s".format(day, month, leapSuffix)
    }

    fun formatWithYear(): String {
        val leapSuffix = if (isLeapMonth) " nhuận" else ""
        return "$day tháng $month$leapSuffix năm ${VietnameseLunarCalendar.canChiYear(year)}"
    }
}

/**
 * Bộ chuyển đổi lịch Dương <-> lịch Âm Việt Nam (UTC+7)
 * theo thuật toán thiên văn chuẩn của Hồ Ngọc Đức.
 */
object VietnameseLunarCalendar {

    const val VIETNAM_TIMEZONE = 7.0

    private val CAN = arrayOf(
        "Giáp", "Ất", "Bính", "Đinh", "Mậu",
        "Kỷ", "Canh", "Tân", "Nhâm", "Quý"
    )

    private val CHI = arrayOf(
        "Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ",
        "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi"
    )

    private val DAY_OF_WEEK_VN = arrayOf(
        "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật"
    )

    fun jdFromDate(dd: Int, mm: Int, yy: Int): Int {
        val a = (14 - mm) / 12
        val y = yy + 4800 - a
        val m = mm + 12 * a - 3
        var jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
        if (jd < 2299161) {
            jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - 32083
        }
        return jd
    }

    fun jdToDate(jd: Int): SolarDate {
        val a: Int
        val b: Int
        val c: Int
        if (jd > 2299160) {
            a = jd + 32044
            b = (4 * a + 3) / 146097
            c = a - (b * 146097) / 4
        } else {
            b = 0
            c = jd + 32082
        }
        val d = (4 * c + 3) / 1461
        val e = c - (1461 * d) / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = b * 100 + d - 4800 + m / 10
        return SolarDate(day, month, year)
    }

    private fun newMoon(k: Int): Double {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val dr = PI / 180.0
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
        jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        var c1 = (0.1734 - 0.000393 * t) * sin(m * dr) + 0.0021 * sin(2 * dr * m)
        c1 = c1 - 0.4068 * sin(mpr * dr) + 0.0161 * sin(dr * 2 * mpr)
        c1 -= 0.0004 * sin(dr * 3 * mpr)
        c1 = c1 + 0.0104 * sin(dr * 2 * f) - 0.0051 * sin(dr * (m + mpr))
        c1 = c1 - 0.0074 * sin(dr * (m - mpr)) + 0.0004 * sin(dr * (2 * f + m))
        c1 = c1 - 0.0004 * sin(dr * (2 * f - m)) - 0.0006 * sin(dr * (2 * f + mpr))
        c1 += 0.0010 * sin(dr * (2 * f - mpr)) + 0.0005 * sin(dr * (2 * mpr + m))
        val deltat = if (t < -11) {
            0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
        } else {
            -0.000278 + 0.000265 * t + 0.000262 * t2
        }
        return jd1 + c1 - deltat
    }

    private fun getNewMoonDay(k: Int, timeZone: Double): Int {
        return floor(newMoon(k) + 0.5 + timeZone / 24.0).toInt()
    }

    private fun sunLongitude(jdn: Double): Double {
        val t = (jdn - 2451545.0) / 36525.0
        val t2 = t * t
        val dr = PI / 180.0
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m)
        dl += (0.019993 - 0.000101 * t) * sin(dr * 2 * m) + 0.000290 * sin(dr * 3 * m)
        var l = l0 + dl
        l *= dr
        l -= PI * 2 * floor(l / (PI * 2))
        return l
    }

    private fun getSunLongitude(dayNumber: Int, timeZone: Double): Int {
        return floor(sunLongitude(dayNumber - 0.5 - timeZone / 24.0) / PI * 6.0).toInt()
    }

    private fun getLunarMonth11(yy: Int, timeZone: Double): Int {
        val off = jdFromDate(31, 12, yy) - 2415021
        val k = floor(off / 29.530588853).toInt()
        var nm = getNewMoonDay(k, timeZone)
        val sunLong = getSunLongitude(nm, timeZone)
        if (sunLong >= 9) {
            nm = getNewMoonDay(k - 1, timeZone)
        }
        return nm
    }

    private fun getLeapMonthOffset(a11: Int, timeZone: Double): Int {
        val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toInt()
        var last = 0
        var i = 1
        var arc = getSunLongitude(getNewMoonDay(k + i, timeZone), timeZone)
        do {
            last = arc
            i++
            arc = getSunLongitude(getNewMoonDay(k + i, timeZone), timeZone)
        } while (arc != last && i < 14)
        return i - 1
    }

    fun solarToLunar(
        dd: Int,
        mm: Int,
        yy: Int,
        timeZone: Double = VIETNAM_TIMEZONE
    ): LunarDate {
        val dayNumber = jdFromDate(dd, mm, yy)
        val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt()
        var monthStart = getNewMoonDay(k + 1, timeZone)
        if (monthStart > dayNumber) {
            monthStart = getNewMoonDay(k, timeZone)
        }
        var a11 = getLunarMonth11(yy, timeZone)
        var b11 = a11
        var lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = yy
            a11 = getLunarMonth11(yy - 1, timeZone)
        } else {
            lunarYear = yy + 1
            b11 = getLunarMonth11(yy + 1, timeZone)
        }
        val lunarDay = dayNumber - monthStart + 1
        val diff = floor((monthStart - a11) / 29.0).toInt()
        var lunarLeap = false
        var lunarMonth = diff + 11
        if (b11 - a11 > 365) {
            val leapMonthDiff = getLeapMonthOffset(a11, timeZone)
            if (diff >= leapMonthDiff) {
                lunarMonth = diff + 10
                if (diff == leapMonthDiff) {
                    lunarLeap = true
                }
            }
        }
        if (lunarMonth > 12) {
            lunarMonth -= 12
        }
        if (lunarMonth >= 11 && diff < 4) {
            lunarYear -= 1
        }
        return LunarDate(lunarDay, lunarMonth, lunarYear, lunarLeap)
    }

    fun lunarToSolar(
        lunarDay: Int,
        lunarMonth: Int,
        lunarYear: Int,
        lunarLeap: Boolean = false,
        timeZone: Double = VIETNAM_TIMEZONE
    ): SolarDate? {
        val a11: Int
        val b11: Int
        if (lunarMonth < 11) {
            a11 = getLunarMonth11(lunarYear - 1, timeZone)
            b11 = getLunarMonth11(lunarYear, timeZone)
        } else {
            a11 = getLunarMonth11(lunarYear, timeZone)
            b11 = getLunarMonth11(lunarYear + 1, timeZone)
        }
        val k = floor(0.5 + (a11 - 2415021.076998695) / 29.530588853).toInt()
        var off = lunarMonth - 11
        if (off < 0) {
            off += 12
        }
        if (b11 - a11 > 365) {
            val leapOff = getLeapMonthOffset(a11, timeZone)
            var leapMonth = leapOff - 2
            if (leapMonth < 0) {
                leapMonth += 12
            }
            if (lunarLeap && lunarMonth != leapMonth) {
                return null
            } else if (lunarLeap || off >= leapOff) {
                off += 1
            }
        } else if (lunarLeap) {
            return null
        }
        val monthStart = getNewMoonDay(k + off, timeZone)
        return jdToDate(monthStart + lunarDay - 1)
    }

    /**
     * Trả về tháng nhuận của năm âm lịch (1..12), hoặc 0 nếu năm đó không có tháng nhuận.
     */
    fun getLeapMonthOfYear(lunarYear: Int, timeZone: Double = VIETNAM_TIMEZONE): Int {
        val a11 = getLunarMonth11(lunarYear - 1, timeZone)
        val b11 = getLunarMonth11(lunarYear, timeZone)
        if (b11 - a11 <= 365) return 0
        val leapOff = getLeapMonthOffset(a11, timeZone)
        var leapMonth = leapOff - 2
        if (leapMonth < 0) leapMonth += 12
        return if (leapMonth == 0) 12 else leapMonth
    }

    /**
     * Trả về số ngày (29 hoặc 30) của một tháng âm lịch cụ thể.
     */
    fun getLunarMonthDays(
        lunarYear: Int,
        lunarMonth: Int,
        isLeapMonth: Boolean = false,
        timeZone: Double = VIETNAM_TIMEZONE
    ): Int {
        val start = lunarToSolar(1, lunarMonth, lunarYear, isLeapMonth, timeZone) ?: return 29
        val startJd = jdFromDate(start.day, start.month, start.year)
        val day30Solar = jdToDate(startJd + 29)
        val day30Lunar = solarToLunar(day30Solar.day, day30Solar.month, day30Solar.year, timeZone)
        return if (day30Lunar.month == lunarMonth && day30Lunar.isLeapMonth == isLeapMonth && day30Lunar.day == 30) {
            30
        } else {
            29
        }
    }

    /**
     * Chuyển ngày âm lịch sang ngày dương lịch, tự động kẹp ngày 30 về 29 nếu tháng thiếu,
     * và tự động quy về tháng thường nếu năm đó không có tháng nhuận tương ứng.
     */
    fun lunarToSolarSafe(
        lunarDay: Int,
        lunarMonth: Int,
        lunarYear: Int,
        isLeapMonth: Boolean = false,
        timeZone: Double = VIETNAM_TIMEZONE
    ): SolarDate {
        val effectiveLeap = isLeapMonth && getLeapMonthOfYear(lunarYear, timeZone) == lunarMonth
        val maxDay = getLunarMonthDays(lunarYear, lunarMonth, effectiveLeap, timeZone)
        val safeDay = lunarDay.coerceIn(1, maxDay)
        return lunarToSolar(safeDay, lunarMonth, lunarYear, effectiveLeap, timeZone)
            ?: lunarToSolar(safeDay, lunarMonth, lunarYear, false, timeZone)
            ?: SolarDate(1, 1, lunarYear)
    }

    fun isLeapSolarYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    fun getSolarMonthDays(month: Int, year: Int): Int {
        return when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapSolarYear(year)) 29 else 28
            else -> 30
        }
    }

    fun solarDayOfWeekName(day: Int, month: Int, year: Int): String {
        val jd = jdFromDate(day, month, year)
        // jd % 7 == 0 là Thứ Hai
        return DAY_OF_WEEK_VN[(jd % 7 + 7) % 7]
    }

    fun canChiYear(lunarYear: Int): String {
        val canIndex = ((lunarYear + 6) % 10 + 10) % 10
        val chiIndex = ((lunarYear + 8) % 12 + 12) % 12
        return "${CAN[canIndex]} ${CHI[chiIndex]}"
    }

    fun canChiDay(day: Int, month: Int, year: Int): String {
        val jd = jdFromDate(day, month, year)
        val canIndex = ((jd + 9) % 10 + 10) % 10
        val chiIndex = ((jd + 1) % 12 + 12) % 12
        return "${CAN[canIndex]} ${CHI[chiIndex]}"
    }

    fun canChiMonth(lunarMonth: Int, lunarYear: Int): String {
        val canIndex = ((lunarYear * 12 + lunarMonth + 3) % 10 + 10) % 10
        val chiIndex = ((lunarMonth + 1) % 12 + 12) % 12
        return "${CAN[canIndex]} ${CHI[chiIndex]}"
    }

    fun daysBetween(from: SolarDate, to: SolarDate): Int {
        return jdFromDate(to.day, to.month, to.year) - jdFromDate(from.day, from.month, from.year)
    }

    fun addDays(date: SolarDate, days: Int): SolarDate {
        return jdToDate(jdFromDate(date.day, date.month, date.year) + days)
    }

    /**
     * Tính ngày dương lịch diễn ra tiếp theo của một sự kiện kể từ ngày [fromDate] (bao gồm hôm nay).
     * Trả về `null` nếu sự kiện chỉ diễn ra một lần và đã qua.
     */
    fun getNextOccurrence(event: CalendarEvent, fromDate: SolarDate): SolarDate? {
        return when (event.repeatType) {
            RepeatType.NONE -> {
                val target = if (event.calendarType == CalendarType.SOLAR) {
                    val safeDay = event.day.coerceIn(1, getSolarMonthDays(event.month, event.year))
                    SolarDate(safeDay, event.month, event.year)
                } else {
                    lunarToSolarSafe(event.day, event.month, event.year, event.isLeapMonth)
                }
                if (target >= fromDate) target else null
            }

            RepeatType.YEARLY -> {
                if (event.calendarType == CalendarType.SOLAR) {
                    for (yearOffset in 0..4) {
                        val candidateYear = fromDate.year + yearOffset
                        val safeDay = event.day.coerceIn(1, getSolarMonthDays(event.month, candidateYear))
                        val candidate = SolarDate(safeDay, event.month, candidateYear)
                        if (candidate >= fromDate) return candidate
                    }
                    null
                } else {
                    val fromLunar = solarToLunar(fromDate.day, fromDate.month, fromDate.year)
                    for (yearOffset in -1..3) {
                        val candidateLunarYear = fromLunar.year + yearOffset
                        val candidate = lunarToSolarSafe(
                            event.day,
                            event.month,
                            candidateLunarYear,
                            event.isLeapMonth
                        )
                        if (candidate >= fromDate) return candidate
                    }
                    null
                }
            }
        }
    }

    /**
     * Kiểm tra xem sự kiện có diễn ra vào đúng ngày dương lịch [date] không.
     */
    fun doesEventOccurOn(event: CalendarEvent, date: SolarDate): Boolean {
        val lunar = solarToLunar(date.day, date.month, date.year)
        return when (event.calendarType) {
            CalendarType.SOLAR -> {
                if (event.repeatType == RepeatType.NONE) {
                    date.year == event.year &&
                        date.month == event.month &&
                        date.day == event.day.coerceIn(1, getSolarMonthDays(event.month, date.year))
                } else {
                    date.month == event.month &&
                        date.day == event.day.coerceIn(1, getSolarMonthDays(event.month, date.year))
                }
            }

            CalendarType.LUNAR -> {
                val targetMonthMatches = lunar.month == event.month
                val targetLeapMatches = if (event.isLeapMonth) {
                    val leapMonth = getLeapMonthOfYear(lunar.year)
                    if (leapMonth == event.month) lunar.isLeapMonth else !lunar.isLeapMonth
                } else {
                    !lunar.isLeapMonth
                }
                val maxDay = getLunarMonthDays(lunar.year, lunar.month, lunar.isLeapMonth)
                val targetDayMatches = lunar.day == event.day.coerceIn(1, maxDay)
                if (!targetMonthMatches || !targetLeapMatches || !targetDayMatches) {
                    false
                } else if (event.repeatType == RepeatType.NONE) {
                    lunar.year == event.year
                } else {
                    true
                }
            }
        }
    }
}
