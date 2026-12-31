package com.minhtu.myfamily.calendar.widget

import android.content.Context

enum class WidgetThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromName(name: String?): WidgetThemeMode = when (name?.uppercase()) {
            "LIGHT" -> LIGHT
            "DARK" -> DARK
            else -> SYSTEM
        }
    }
}

enum class WidgetMarkerStyle {
    DOT,
    UNDERLINE;

    companion object {
        fun fromName(name: String?): WidgetMarkerStyle = when (name?.uppercase()) {
            "UNDERLINE" -> UNDERLINE
            else -> DOT
        }
    }
}

data class CalendarWidgetSettings(
    val themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    val bgOpacityPercent: Int = 92,
    val markerStyle: WidgetMarkerStyle = WidgetMarkerStyle.DOT
)

object CalendarWidgetPrefs {

    private const val PREF_NAME = "calendar_widget_prefs"
    private const val KEY_THEME_PREFIX = "theme_mode_"
    private const val KEY_OPACITY_PREFIX = "bg_opacity_"
    private const val KEY_MARKER_PREFIX = "marker_style_"
    private const val KEY_SEL_DAY_PREFIX = "sel_day_"
    private const val KEY_SEL_MONTH_PREFIX = "sel_month_"
    private const val KEY_SEL_YEAR_PREFIX = "sel_year_"

    fun getSettings(context: Context, appWidgetId: Int): CalendarWidgetSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val theme = WidgetThemeMode.fromName(prefs.getString(KEY_THEME_PREFIX + appWidgetId, null))
        val opacity = prefs.getInt(KEY_OPACITY_PREFIX + appWidgetId, 92).coerceIn(0, 100)
        val marker = WidgetMarkerStyle.fromName(prefs.getString(KEY_MARKER_PREFIX + appWidgetId, null))
        return CalendarWidgetSettings(
            themeMode = theme,
            bgOpacityPercent = opacity,
            markerStyle = marker
        )
    }

    fun saveSettings(context: Context, appWidgetId: Int, settings: CalendarWidgetSettings) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_PREFIX + appWidgetId, settings.themeMode.name)
            .putInt(KEY_OPACITY_PREFIX + appWidgetId, settings.bgOpacityPercent.coerceIn(0, 100))
            .putString(KEY_MARKER_PREFIX + appWidgetId, settings.markerStyle.name)
            .apply()
    }

    fun getSelectedDate(
        context: Context,
        appWidgetId: Int,
        fallback: com.minhtu.myfamily.calendar.SolarDate
    ): com.minhtu.myfamily.calendar.SolarDate {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val day = prefs.getInt(KEY_SEL_DAY_PREFIX + appWidgetId, 0)
        val month = prefs.getInt(KEY_SEL_MONTH_PREFIX + appWidgetId, 0)
        val year = prefs.getInt(KEY_SEL_YEAR_PREFIX + appWidgetId, 0)
        return if (day in 1..31 && month in 1..12 && year > 1900) {
            com.minhtu.myfamily.calendar.SolarDate(day, month, year)
        } else {
            fallback
        }
    }

    fun saveSelectedDate(
        context: Context,
        appWidgetId: Int,
        date: com.minhtu.myfamily.calendar.SolarDate
    ) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SEL_DAY_PREFIX + appWidgetId, date.day)
            .putInt(KEY_SEL_MONTH_PREFIX + appWidgetId, date.month)
            .putInt(KEY_SEL_YEAR_PREFIX + appWidgetId, date.year)
            .apply()
    }

    fun deleteSettings(context: Context, appWidgetId: Int) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_THEME_PREFIX + appWidgetId)
            .remove(KEY_OPACITY_PREFIX + appWidgetId)
            .remove(KEY_MARKER_PREFIX + appWidgetId)
            .remove(KEY_SEL_DAY_PREFIX + appWidgetId)
            .remove(KEY_SEL_MONTH_PREFIX + appWidgetId)
            .remove(KEY_SEL_YEAR_PREFIX + appWidgetId)
            .apply()
    }
}
