package com.minhtu.myfamily.ui.widget

import android.content.Context
import android.content.res.Configuration
import com.minhtu.myfamily.calendar.widget.WidgetThemeMode

data class SimpleWidgetStyle(
    val themeMode: WidgetThemeMode,
    val bgOpacityPercent: Int
)

/**
 * Shared appearance preferences (theme mode + background opacity) keyed by widget namespace
 * and appWidgetId so every widget in the app gets consistent, independent settings.
 */
object SimpleWidgetStylePrefs {

    private const val PREF_NAME = "simple_widget_style_prefs"

    fun get(
        context: Context,
        namespace: String,
        appWidgetId: Int,
        defaultStyle: SimpleWidgetStyle
    ): SimpleWidgetStyle {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val themeName = prefs.getString("${namespace}_theme_$appWidgetId", null)
        val themeMode = if (themeName != null) {
            WidgetThemeMode.fromName(themeName)
        } else {
            defaultStyle.themeMode
        }
        val opacity = prefs.getInt(
            "${namespace}_opacity_$appWidgetId",
            defaultStyle.bgOpacityPercent
        ).coerceIn(0, 100)
        return SimpleWidgetStyle(themeMode = themeMode, bgOpacityPercent = opacity)
    }

    fun save(
        context: Context,
        namespace: String,
        appWidgetId: Int,
        style: SimpleWidgetStyle
    ) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("${namespace}_theme_$appWidgetId", style.themeMode.name)
            .putInt("${namespace}_opacity_$appWidgetId", style.bgOpacityPercent.coerceIn(0, 100))
            .apply()
    }

    fun delete(context: Context, namespace: String, appWidgetId: Int) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("${namespace}_theme_$appWidgetId")
            .remove("${namespace}_opacity_$appWidgetId")
            .apply()
    }

    fun resolveIsDark(context: Context, mode: WidgetThemeMode): Boolean {
        val systemNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return when (mode) {
            WidgetThemeMode.SYSTEM -> systemNight
            WidgetThemeMode.LIGHT -> false
            WidgetThemeMode.DARK -> true
        }
    }
}
