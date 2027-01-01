package com.minhtu.myfamily.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SpecialDaysTest {

    @Test
    fun detectsChristmasNewYearValentineWomensDayHalloween() {
        assertEquals(SpecialDayType.CHRISTMAS, SpecialDays.getForDate(SolarDate(25, 12, 2026), LunarDate(17, 11, 2026, false))?.type)
        assertEquals(SpecialDayType.NEW_YEAR, SpecialDays.getForDate(SolarDate(1, 1, 2027), LunarDate(24, 11, 2026, false))?.type)
        assertEquals(SpecialDayType.VALENTINE, SpecialDays.getForDate(SolarDate(14, 2, 2027), LunarDate(9, 1, 2027, false))?.type)
        assertEquals(SpecialDayType.WOMENS_DAY, SpecialDays.getForDate(SolarDate(8, 3, 2027), LunarDate(1, 2, 2027, false))?.type)
        assertEquals(SpecialDayType.HALLOWEEN, SpecialDays.getForDate(SolarDate(31, 10, 2027), LunarDate(2, 10, 2027, false))?.type)
    }

    @Test
    fun detectsLunarNewYearAllThreeDaysEveAndSkipsLeapMonth() {
        val eve = SpecialDays.getForDate(SolarDate(5, 2, 2027), LunarDate(29, 12, 2026, false))
        assertEquals(SpecialDayType.LUNAR_NEW_YEAR_EVE, eve?.type)

        assertEquals(SpecialDayType.LUNAR_NEW_YEAR_1, SpecialDays.getForDate(SolarDate(6, 2, 2027), LunarDate(1, 1, 2027, false))?.type)
        assertEquals(SpecialDayType.LUNAR_NEW_YEAR_2, SpecialDays.getForDate(SolarDate(7, 2, 2027), LunarDate(2, 1, 2027, false))?.type)
        assertEquals(SpecialDayType.LUNAR_NEW_YEAR_3, SpecialDays.getForDate(SolarDate(8, 2, 2027), LunarDate(3, 1, 2027, false))?.type)
        assertNull(SpecialDays.getForDate(SolarDate(9, 2, 2027), LunarDate(4, 1, 2027, false)))
        assertNull(SpecialDays.getForDate(SolarDate(1, 3, 2027), LunarDate(1, 1, 2027, true)))
    }

    @Test
    fun detectsAdditionalVietnameseAndFamilyHolidays() {
        assertEquals(SpecialDayType.HUNG_KINGS_DAY, SpecialDays.getForDate(SolarDate(16, 4, 2027), LunarDate(10, 3, 2027, false))?.type)
        assertEquals(SpecialDayType.REUNIFICATION_DAY, SpecialDays.getForDate(SolarDate(30, 4, 2027), LunarDate(24, 3, 2027, false))?.type)
        assertEquals(SpecialDayType.LABOR_DAY, SpecialDays.getForDate(SolarDate(1, 5, 2027), LunarDate(25, 3, 2027, false))?.type)
        assertEquals(SpecialDayType.CHILDRENS_DAY, SpecialDays.getForDate(SolarDate(1, 6, 2027), LunarDate(27, 4, 2027, false))?.type)
        assertEquals(SpecialDayType.FAMILY_DAY, SpecialDays.getForDate(SolarDate(28, 6, 2027), LunarDate(24, 5, 2027, false))?.type)
        assertEquals(SpecialDayType.VU_LAN, SpecialDays.getForDate(SolarDate(16, 8, 2027), LunarDate(15, 7, 2027, false))?.type)
        assertEquals(SpecialDayType.MID_AUTUMN, SpecialDays.getForDate(SolarDate(15, 9, 2027), LunarDate(15, 8, 2027, false))?.type)
        assertEquals(SpecialDayType.NATIONAL_DAY, SpecialDays.getForDate(SolarDate(2, 9, 2027), LunarDate(2, 8, 2027, false))?.type)
        assertEquals(SpecialDayType.VN_WOMENS_DAY, SpecialDays.getForDate(SolarDate(20, 10, 2027), LunarDate(21, 9, 2027, false))?.type)
        assertEquals(SpecialDayType.TEACHERS_DAY, SpecialDays.getForDate(SolarDate(20, 11, 2027), LunarDate(23, 10, 2027, false))?.type)
        assertEquals(SpecialDayType.KITCHEN_GODS_DAY, SpecialDays.getForDate(SolarDate(30, 1, 2027), LunarDate(23, 12, 2026, false))?.type)
    }

    @Test
    fun detectsMothersDayAndFathersDay() {
        assertEquals(10, SpecialDays.secondSundayOfMay(2026))
        assertEquals(9, SpecialDays.secondSundayOfMay(2027))
        assertEquals(14, SpecialDays.secondSundayOfMay(2028))

        assertEquals(21, SpecialDays.thirdSundayOfJune(2026))
        assertEquals(20, SpecialDays.thirdSundayOfJune(2027))
        assertEquals(18, SpecialDays.thirdSundayOfJune(2028))

        val md2027 = SpecialDays.getForDate(SolarDate(9, 5, 2027), LunarDate(4, 4, 2027, false))
        assertNotNull(md2027)
        assertEquals(SpecialDayType.MOTHERS_DAY, md2027?.type)

        val fd2027 = SpecialDays.getForDate(SolarDate(20, 6, 2027), LunarDate(16, 5, 2027, false))
        assertNotNull(fd2027)
        assertEquals(SpecialDayType.FATHERS_DAY, fd2027?.type)
    }
}
