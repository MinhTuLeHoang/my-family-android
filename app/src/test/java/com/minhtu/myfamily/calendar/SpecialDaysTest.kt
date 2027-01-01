package com.minhtu.myfamily.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SpecialDaysTest {

    @Test
    fun detectsChristmasNewYearValentineWomensDayHalloween() {
        val noel = SpecialDays.getForDate(SolarDate(25, 12, 2026), LunarDate(17, 11, 2026, false))
        assertEquals(SpecialDayType.CHRISTMAS, noel?.type)

        val newYear = SpecialDays.getForDate(SolarDate(1, 1, 2027), LunarDate(24, 11, 2026, false))
        assertEquals(SpecialDayType.NEW_YEAR, newYear?.type)

        val valentine = SpecialDays.getForDate(SolarDate(14, 2, 2027), LunarDate(9, 1, 2027, false))
        assertEquals(SpecialDayType.VALENTINE, valentine?.type)

        val womensDay = SpecialDays.getForDate(SolarDate(8, 3, 2027), LunarDate(1, 2, 2027, false))
        assertEquals(SpecialDayType.WOMENS_DAY, womensDay?.type)

        val halloween = SpecialDays.getForDate(SolarDate(31, 10, 2027), LunarDate(2, 10, 2027, false))
        assertEquals(SpecialDayType.HALLOWEEN, halloween?.type)
    }

    @Test
    fun detectsLunarNewYearAllThreeDaysAndSkipsLeapMonth() {
        val m1 = SpecialDays.getForDate(SolarDate(6, 2, 2027), LunarDate(1, 1, 2027, false))
        val m2 = SpecialDays.getForDate(SolarDate(7, 2, 2027), LunarDate(2, 1, 2027, false))
        val m3 = SpecialDays.getForDate(SolarDate(8, 2, 2027), LunarDate(3, 1, 2027, false))
        val m4 = SpecialDays.getForDate(SolarDate(9, 2, 2027), LunarDate(4, 1, 2027, false))
        val leap = SpecialDays.getForDate(SolarDate(1, 3, 2027), LunarDate(1, 1, 2027, true))

        assertEquals(SpecialDayType.LUNAR_NEW_YEAR_1, m1?.type)
        assertEquals(SpecialDayType.LUNAR_NEW_YEAR_2, m2?.type)
        assertEquals(SpecialDayType.LUNAR_NEW_YEAR_3, m3?.type)
        assertNull(m4)
        assertNull(leap)
    }

    @Test
    fun detectsMothersDaySecondSundayOfMay() {
        assertEquals(10, SpecialDays.secondSundayOfMay(2026))
        assertEquals(9, SpecialDays.secondSundayOfMay(2027))
        assertEquals(14, SpecialDays.secondSundayOfMay(2028))

        val md2027 = SpecialDays.getForDate(SolarDate(9, 5, 2027), LunarDate(4, 4, 2027, false))
        assertNotNull(md2027)
        assertEquals(SpecialDayType.MOTHERS_DAY, md2027?.type)
    }
}
