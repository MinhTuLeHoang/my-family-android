package com.minhtu.myfamily.calendar

import android.graphics.Color
import androidx.annotation.DrawableRes
import com.minhtu.myfamily.R

enum class SpecialDayType {
    NEW_YEAR,
    LUNAR_NEW_YEAR_1,
    LUNAR_NEW_YEAR_2,
    LUNAR_NEW_YEAR_3,
    VALENTINE,
    WOMENS_DAY,
    MOTHERS_DAY,
    HALLOWEEN,
    CHRISTMAS
}

data class SpecialDay(
    val type: SpecialDayType,
    val title: String,
    @DrawableRes val iconRes: Int,
    val accentColor: Int,
    val softBgColor: Int,
    val borderColor: Int
)

object SpecialDays {

    /**
     * Returns the decorative special holiday/occasion matching [solar]/[lunar], or null.
     */
    fun getForDate(solar: SolarDate, lunar: LunarDate): SpecialDay? {
        // Tết Nguyên Đán (Mùng 1, 2, 3 tháng 1 âm lịch - không tính tháng nhuận)
        if (!lunar.isLeapMonth && lunar.month == 1 && lunar.day in 1..3) {
            return when (lunar.day) {
                1 -> SpecialDay(
                    type = SpecialDayType.LUNAR_NEW_YEAR_1,
                    title = "Tết Nguyên Đán • Mùng 1",
                    iconRes = R.drawable.ic_special_lixi,
                    accentColor = Color.parseColor("#C62828"),
                    softBgColor = Color.parseColor("#FFF8E1"),
                    borderColor = Color.parseColor("#FFCA28")
                )
                2 -> SpecialDay(
                    type = SpecialDayType.LUNAR_NEW_YEAR_2,
                    title = "Tết Nguyên Đán • Mùng 2",
                    iconRes = R.drawable.ic_special_apricot,
                    accentColor = Color.parseColor("#D84315"),
                    softBgColor = Color.parseColor("#FFF8E1"),
                    borderColor = Color.parseColor("#FFD54F")
                )
                else -> SpecialDay(
                    type = SpecialDayType.LUNAR_NEW_YEAR_3,
                    title = "Tết Nguyên Đán • Mùng 3",
                    iconRes = R.drawable.ic_special_lixi,
                    accentColor = Color.parseColor("#C62828"),
                    softBgColor = Color.parseColor("#FFF8E1"),
                    borderColor = Color.parseColor("#FFCA28")
                )
            }
        }

        // Các ngày lễ theo dương lịch
        return when {
            solar.month == 1 && solar.day == 1 -> SpecialDay(
                type = SpecialDayType.NEW_YEAR,
                title = "Tết Dương lịch",
                iconRes = R.drawable.ic_special_fireworks,
                accentColor = Color.parseColor("#E65100"),
                softBgColor = Color.parseColor("#FFF3E0"),
                borderColor = Color.parseColor("#FFB74D")
            )

            solar.month == 2 && solar.day == 14 -> SpecialDay(
                type = SpecialDayType.VALENTINE,
                title = "Lễ Tình Nhân (Valentine)",
                iconRes = R.drawable.ic_special_heart,
                accentColor = Color.parseColor("#D81B60"),
                softBgColor = Color.parseColor("#FCE4EC"),
                borderColor = Color.parseColor("#F48FB1")
            )

            solar.month == 3 && solar.day == 8 -> SpecialDay(
                type = SpecialDayType.WOMENS_DAY,
                title = "Quốc tế Phụ nữ 8/3",
                iconRes = R.drawable.ic_special_flower,
                accentColor = Color.parseColor("#EC407A"),
                softBgColor = Color.parseColor("#FCE4EC"),
                borderColor = Color.parseColor("#F48FB1")
            )

            solar.month == 5 && solar.day == secondSundayOfMay(solar.year) -> SpecialDay(
                type = SpecialDayType.MOTHERS_DAY,
                title = "Ngày của Mẹ",
                iconRes = R.drawable.ic_special_mothers_day,
                accentColor = Color.parseColor("#AD1457"),
                softBgColor = Color.parseColor("#FCE4EC"),
                borderColor = Color.parseColor("#F48FB1")
            )

            solar.month == 10 && solar.day == 31 -> SpecialDay(
                type = SpecialDayType.HALLOWEEN,
                title = "Halloween",
                iconRes = R.drawable.ic_special_pumpkin,
                accentColor = Color.parseColor("#EF6C00"),
                softBgColor = Color.parseColor("#FFF3E0"),
                borderColor = Color.parseColor("#FFB74D")
            )

            solar.month == 12 && solar.day == 25 -> SpecialDay(
                type = SpecialDayType.CHRISTMAS,
                title = "Giáng sinh (Noel)",
                iconRes = R.drawable.ic_special_santa_hat,
                accentColor = Color.parseColor("#C62828"),
                softBgColor = Color.parseColor("#FFEBEE"),
                borderColor = Color.parseColor("#EF9A9A")
            )

            else -> null
        }
    }

    /**
     * Returns the day-of-month (1..31) for the 2nd Sunday of May in [year].
     * Uses [VietnameseLunarCalendar.jdFromDate] where Monday = 0 .. Sunday = 6.
     */
    fun secondSundayOfMay(year: Int): Int {
        val mayFirstJd = VietnameseLunarCalendar.jdFromDate(1, 5, year)
        val mondayOffset = ((mayFirstJd % 7) + 7) % 7
        val firstSunday = 1 + (6 - mondayOffset)
        return firstSunday + 7
    }
}
