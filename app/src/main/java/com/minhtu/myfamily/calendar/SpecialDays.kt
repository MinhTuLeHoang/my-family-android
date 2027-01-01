package com.minhtu.myfamily.calendar

import android.graphics.Color
import androidx.annotation.DrawableRes
import com.minhtu.myfamily.R

enum class SpecialDayType {
    NEW_YEAR,
    LUNAR_NEW_YEAR_EVE,
    LUNAR_NEW_YEAR_1,
    LUNAR_NEW_YEAR_2,
    LUNAR_NEW_YEAR_3,
    VALENTINE,
    WOMENS_DAY,
    HUNG_KINGS_DAY,
    REUNIFICATION_DAY,
    LABOR_DAY,
    MOTHERS_DAY,
    CHILDRENS_DAY,
    FATHERS_DAY,
    FAMILY_DAY,
    VU_LAN,
    MID_AUTUMN,
    NATIONAL_DAY,
    VN_WOMENS_DAY,
    HALLOWEEN,
    TEACHERS_DAY,
    KITCHEN_GODS_DAY,
    CHRISTMAS
}

enum class FestiveParticleStyle {
    SNOW,
    FIREWORKS,
    BLOSSOM,
    HEARTS,
    LANTERN_GLOW,
    PUMPKIN,
    CONFETTI
}

data class SpecialDay(
    val type: SpecialDayType,
    val title: String,
    val greeting: String,
    @DrawableRes val iconRes: Int,
    val accentColor: Int,
    val softBgColor: Int,
    val borderColor: Int,
    val particleStyle: FestiveParticleStyle
)

object SpecialDays {

    /**
     * Returns the decorative special holiday/occasion matching [solar]/[lunar], or null.
     */
    fun getForDate(solar: SolarDate, lunar: LunarDate): SpecialDay? {
        // 1. Tết Nguyên Đán (Mùng 1, 2, 3 tháng 1 âm lịch - không tính tháng nhuận)
        if (!lunar.isLeapMonth && lunar.month == 1 && lunar.day in 1..3) {
            return when (lunar.day) {
                1 -> SpecialDay(
                    type = SpecialDayType.LUNAR_NEW_YEAR_1,
                    title = "Tết Nguyên Đán • Mùng 1",
                    greeting = "Chúc mừng năm mới! Chúc gia đình an khang, thịnh vượng và thật nhiều niềm vui!",
                    iconRes = R.drawable.ic_special_lixi,
                    accentColor = Color.parseColor("#C62828"),
                    softBgColor = Color.parseColor("#FFF8E1"),
                    borderColor = Color.parseColor("#FFCA28"),
                    particleStyle = FestiveParticleStyle.BLOSSOM
                )
                2 -> SpecialDay(
                    type = SpecialDayType.LUNAR_NEW_YEAR_2,
                    title = "Tết Nguyên Đán • Mùng 2",
                    greeting = "Mùng 2 Tết bình an — chúc cả nhà dồi dào sức khỏe, vạn sự như ý!",
                    iconRes = R.drawable.ic_special_apricot,
                    accentColor = Color.parseColor("#D84315"),
                    softBgColor = Color.parseColor("#FFF8E1"),
                    borderColor = Color.parseColor("#FFD54F"),
                    particleStyle = FestiveParticleStyle.BLOSSOM
                )
                else -> SpecialDay(
                    type = SpecialDayType.LUNAR_NEW_YEAR_3,
                    title = "Tết Nguyên Đán • Mùng 3",
                    greeting = "Mùng 3 Tết sum vầy — chúc mọi điều tốt đẹp luôn đồng hành cùng gia đình!",
                    iconRes = R.drawable.ic_special_lixi,
                    accentColor = Color.parseColor("#C62828"),
                    softBgColor = Color.parseColor("#FFF8E1"),
                    borderColor = Color.parseColor("#FFCA28"),
                    particleStyle = FestiveParticleStyle.BLOSSOM
                )
            }
        }

        // 2. Giao thừa (đêm cuối năm âm lịch: ngày mai là Mùng 1 Tết)
        val tomorrow = VietnameseLunarCalendar.addDays(solar, 1)
        val tomorrowLunar = VietnameseLunarCalendar.solarToLunar(tomorrow.day, tomorrow.month, tomorrow.year)
        if (!tomorrowLunar.isLeapMonth && tomorrowLunar.month == 1 && tomorrowLunar.day == 1) {
            return SpecialDay(
                type = SpecialDayType.LUNAR_NEW_YEAR_EVE,
                title = "Giao thừa đón Tết",
                greeting = "Chúc mừng đêm giao thừa ấm áp! Tạm biệt năm cũ, đón chào năm mới thật rực rỡ!",
                iconRes = R.drawable.ic_special_fireworks,
                accentColor = Color.parseColor("#C62828"),
                softBgColor = Color.parseColor("#FFF3E0"),
                borderColor = Color.parseColor("#FFB74D"),
                particleStyle = FestiveParticleStyle.FIREWORKS
            )
        }

        // 3. Các ngày lễ truyền thống theo âm lịch khác
        if (!lunar.isLeapMonth) {
            when {
                lunar.month == 3 && lunar.day == 10 -> return SpecialDay(
                    type = SpecialDayType.HUNG_KINGS_DAY,
                    title = "Giỗ Tổ Hùng Vương",
                    greeting = "Dù ai đi ngược về xuôi, nhớ ngày Giỗ Tổ mùng Mười tháng Ba.",
                    iconRes = R.drawable.ic_special_flag,
                    accentColor = Color.parseColor("#C62828"),
                    softBgColor = Color.parseColor("#FFEBEE"),
                    borderColor = Color.parseColor("#EF9A9A"),
                    particleStyle = FestiveParticleStyle.CONFETTI
                )

                lunar.month == 7 && lunar.day == 15 -> return SpecialDay(
                    type = SpecialDayType.VU_LAN,
                    title = "Lễ Vu Lan báo hiếu",
                    greeting = "Chúc cha mẹ luôn mạnh khỏe, bình an và mãi là điểm tựa của cả nhà.",
                    iconRes = R.drawable.ic_special_lantern,
                    accentColor = Color.parseColor("#D84315"),
                    softBgColor = Color.parseColor("#FFF3E0"),
                    borderColor = Color.parseColor("#FFCC80"),
                    particleStyle = FestiveParticleStyle.LANTERN_GLOW
                )

                lunar.month == 8 && lunar.day == 15 -> return SpecialDay(
                    type = SpecialDayType.MID_AUTUMN,
                    title = "Tết Trung Thu",
                    greeting = "Chúc gia đình đêm trăng rằm ấm áp, đoàn viên và ngập tràn tiếng cười!",
                    iconRes = R.drawable.ic_special_lantern,
                    accentColor = Color.parseColor("#E65100"),
                    softBgColor = Color.parseColor("#FFF8E1"),
                    borderColor = Color.parseColor("#FFD54F"),
                    particleStyle = FestiveParticleStyle.LANTERN_GLOW
                )

                lunar.month == 12 && lunar.day == 23 -> return SpecialDay(
                    type = SpecialDayType.KITCHEN_GODS_DAY,
                    title = "Ông Công Ông Táo",
                    greeting = "Ngày 23 tháng Chạp — tiễn Táo quân về trời, chúc bếp lửa gia đình luôn ấm êm!",
                    iconRes = R.drawable.ic_special_carp,
                    accentColor = Color.parseColor("#EF6C00"),
                    softBgColor = Color.parseColor("#FFF3E0"),
                    borderColor = Color.parseColor("#FFB74D"),
                    particleStyle = FestiveParticleStyle.BLOSSOM
                )
            }
        }

        // 4. Các ngày lễ theo dương lịch
        return when {
            solar.month == 1 && solar.day == 1 -> SpecialDay(
                type = SpecialDayType.NEW_YEAR,
                title = "Tết Dương lịch",
                greeting = "Chúc mừng năm mới ${solar.year}! Khởi đầu thật nhiều năng lượng và may mắn nhé!",
                iconRes = R.drawable.ic_special_fireworks,
                accentColor = Color.parseColor("#E65100"),
                softBgColor = Color.parseColor("#FFF3E0"),
                borderColor = Color.parseColor("#FFB74D"),
                particleStyle = FestiveParticleStyle.FIREWORKS
            )

            solar.month == 2 && solar.day == 14 -> SpecialDay(
                type = SpecialDayType.VALENTINE,
                title = "Lễ Tình Nhân (Valentine)",
                greeting = "Chúc một ngày Valentine ngọt ngào, tràn đầy yêu thương!",
                iconRes = R.drawable.ic_special_heart,
                accentColor = Color.parseColor("#D81B60"),
                softBgColor = Color.parseColor("#FCE4EC"),
                borderColor = Color.parseColor("#F48FB1"),
                particleStyle = FestiveParticleStyle.HEARTS
            )

            solar.month == 3 && solar.day == 8 -> SpecialDay(
                type = SpecialDayType.WOMENS_DAY,
                title = "Quốc tế Phụ nữ 8/3",
                greeting = "Chúc những người phụ nữ tuyệt vời của gia đình luôn xinh đẹp và hạnh phúc!",
                iconRes = R.drawable.ic_special_flower,
                accentColor = Color.parseColor("#EC407A"),
                softBgColor = Color.parseColor("#FCE4EC"),
                borderColor = Color.parseColor("#F48FB1"),
                particleStyle = FestiveParticleStyle.HEARTS
            )

            solar.month == 4 && solar.day == 30 -> SpecialDay(
                type = SpecialDayType.REUNIFICATION_DAY,
                title = "Giải phóng miền Nam 30/4",
                greeting = "Chúc cả nhà kỳ nghỉ lễ 30/4 thật vui vẻ, bình an và ý nghĩa!",
                iconRes = R.drawable.ic_special_flag,
                accentColor = Color.parseColor("#C62828"),
                softBgColor = Color.parseColor("#FFEBEE"),
                borderColor = Color.parseColor("#EF9A9A"),
                particleStyle = FestiveParticleStyle.CONFETTI
            )

            solar.month == 5 && solar.day == 1 -> SpecialDay(
                type = SpecialDayType.LABOR_DAY,
                title = "Quốc tế Lao động 1/5",
                greeting = "Chúc mọi người ngày nghỉ 1/5 thư giãn, nạp lại thật nhiều năng lượng!",
                iconRes = R.drawable.ic_special_flag,
                accentColor = Color.parseColor("#C62828"),
                softBgColor = Color.parseColor("#FFEBEE"),
                borderColor = Color.parseColor("#EF9A9A"),
                particleStyle = FestiveParticleStyle.CONFETTI
            )

            solar.month == 5 && solar.day == secondSundayOfMay(solar.year) -> SpecialDay(
                type = SpecialDayType.MOTHERS_DAY,
                title = "Ngày của Mẹ",
                greeting = "Con yêu mẹ thật nhiều! Chúc mẹ luôn khỏe mạnh, tươi vui và bình an!",
                iconRes = R.drawable.ic_special_mothers_day,
                accentColor = Color.parseColor("#AD1457"),
                softBgColor = Color.parseColor("#FCE4EC"),
                borderColor = Color.parseColor("#F48FB1"),
                particleStyle = FestiveParticleStyle.HEARTS
            )

            solar.month == 6 && solar.day == 1 -> SpecialDay(
                type = SpecialDayType.CHILDRENS_DAY,
                title = "Quốc tế Thiếu nhi 1/6",
                greeting = "Chúc các bạn nhỏ luôn chăm ngoan, vui tươi và nhận thật nhiều quà!",
                iconRes = R.drawable.ic_special_balloon,
                accentColor = Color.parseColor("#E53935"),
                softBgColor = Color.parseColor("#FFEBEE"),
                borderColor = Color.parseColor("#FFAB91"),
                particleStyle = FestiveParticleStyle.CONFETTI
            )

            solar.month == 6 && solar.day == thirdSundayOfJune(solar.year) -> SpecialDay(
                type = SpecialDayType.FATHERS_DAY,
                title = "Ngày của Cha",
                greeting = "Chúc ba luôn mạnh khỏe, vui vẻ và hạnh phúc bên gia đình!",
                iconRes = R.drawable.ic_special_family,
                accentColor = Color.parseColor("#1565C0"),
                softBgColor = Color.parseColor("#E3F2FD"),
                borderColor = Color.parseColor("#90CAF9"),
                particleStyle = FestiveParticleStyle.HEARTS
            )

            solar.month == 6 && solar.day == 28 -> SpecialDay(
                type = SpecialDayType.FAMILY_DAY,
                title = "Ngày Gia đình Việt Nam",
                greeting = "Chúc gia đình mình mãi yêu thương, gắn kết và ngập tràn tiếng cười!",
                iconRes = R.drawable.ic_special_family,
                accentColor = Color.parseColor("#C2185B"),
                softBgColor = Color.parseColor("#FCE4EC"),
                borderColor = Color.parseColor("#F48FB1"),
                particleStyle = FestiveParticleStyle.HEARTS
            )

            solar.month == 9 && solar.day == 2 -> SpecialDay(
                type = SpecialDayType.NATIONAL_DAY,
                title = "Quốc khánh 2/9",
                greeting = "Chúc mừng ngày Quốc khánh Việt Nam! Chúc cả nhà kỳ nghỉ thật vui!",
                iconRes = R.drawable.ic_special_flag,
                accentColor = Color.parseColor("#C62828"),
                softBgColor = Color.parseColor("#FFEBEE"),
                borderColor = Color.parseColor("#EF9A9A"),
                particleStyle = FestiveParticleStyle.CONFETTI
            )

            solar.month == 10 && solar.day == 20 -> SpecialDay(
                type = SpecialDayType.VN_WOMENS_DAY,
                title = "Phụ nữ Việt Nam 20/10",
                greeting = "Chúc các bà, các mẹ, các chị em ngày 20/10 thật rạng rỡ và hạnh phúc!",
                iconRes = R.drawable.ic_special_flower,
                accentColor = Color.parseColor("#EC407A"),
                softBgColor = Color.parseColor("#FCE4EC"),
                borderColor = Color.parseColor("#F48FB1"),
                particleStyle = FestiveParticleStyle.HEARTS
            )

            solar.month == 10 && solar.day == 31 -> SpecialDay(
                type = SpecialDayType.HALLOWEEN,
                title = "Halloween",
                greeting = "Chúc một đêm Halloween vui vẻ, cho kẹo hay bị ghẹo nào!",
                iconRes = R.drawable.ic_special_pumpkin,
                accentColor = Color.parseColor("#EF6C00"),
                softBgColor = Color.parseColor("#FFF3E0"),
                borderColor = Color.parseColor("#FFB74D"),
                particleStyle = FestiveParticleStyle.PUMPKIN
            )

            solar.month == 11 && solar.day == 20 -> SpecialDay(
                type = SpecialDayType.TEACHERS_DAY,
                title = "Ngày Nhà giáo Việt Nam 20/11",
                greeting = "Tri ân quý thầy cô luôn tận tâm dìu dắt bao thế hệ học trò!",
                iconRes = R.drawable.ic_special_book,
                accentColor = Color.parseColor("#1565C0"),
                softBgColor = Color.parseColor("#E3F2FD"),
                borderColor = Color.parseColor("#90CAF9"),
                particleStyle = FestiveParticleStyle.CONFETTI
            )

            solar.month == 12 && solar.day == 25 -> SpecialDay(
                type = SpecialDayType.CHRISTMAS,
                title = "Giáng sinh (Noel)",
                greeting = "Giáng sinh an lành! Chúc gia đình một mùa Noel thật ấm áp và hạnh phúc!",
                iconRes = R.drawable.ic_special_santa_hat,
                accentColor = Color.parseColor("#C62828"),
                softBgColor = Color.parseColor("#FFEBEE"),
                borderColor = Color.parseColor("#EF9A9A"),
                particleStyle = FestiveParticleStyle.SNOW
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

    /**
     * Returns the day-of-month (1..31) for the 3rd Sunday of June in [year].
     * Uses [VietnameseLunarCalendar.jdFromDate] where Monday = 0 .. Sunday = 6.
     */
    fun thirdSundayOfJune(year: Int): Int {
        val juneFirstJd = VietnameseLunarCalendar.jdFromDate(1, 6, year)
        val mondayOffset = ((juneFirstJd % 7) + 7) % 7
        val firstSunday = 1 + (6 - mondayOffset)
        return firstSunday + 14
    }
}
