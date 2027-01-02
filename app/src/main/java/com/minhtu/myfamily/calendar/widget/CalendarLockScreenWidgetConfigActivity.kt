package com.minhtu.myfamily.calendar.widget

import android.appwidget.AppWidgetManager
import android.widget.RemoteViews
import com.minhtu.myfamily.ui.widget.BaseSimpleWidgetConfigActivity
import com.minhtu.myfamily.ui.widget.SimpleWidgetStyle

class CalendarLockScreenWidgetConfigActivity : BaseSimpleWidgetConfigActivity() {

    override val prefNamespace: String = CalendarLockScreenWidgetProvider.STYLE_NAMESPACE
    override val configTitle: String = "Cài đặt lịch màn hình khóa"
    override val defaultStyle: SimpleWidgetStyle = SimpleWidgetStyle(
        themeMode = WidgetThemeMode.DARK,
        bgOpacityPercent = 63
    )

    override fun buildPreviewRemoteViews(
        appWidgetId: Int,
        style: SimpleWidgetStyle
    ): RemoteViews {
        return CalendarLockScreenWidgetProvider.buildRemoteViews(
            context = this,
            appWidgetId = appWidgetId,
            styleOverride = style
        )
    }

    override fun onApplyAndRefresh(appWidgetId: Int) {
        CalendarLockScreenWidgetProvider.updateWidget(
            context = this,
            appWidgetManager = AppWidgetManager.getInstance(this),
            appWidgetId = appWidgetId
        )
    }
}
