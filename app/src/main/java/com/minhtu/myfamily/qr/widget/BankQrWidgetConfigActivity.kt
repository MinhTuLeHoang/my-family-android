package com.minhtu.myfamily.qr.widget

import android.appwidget.AppWidgetManager
import android.widget.RemoteViews
import com.minhtu.myfamily.calendar.widget.WidgetThemeMode
import com.minhtu.myfamily.ui.widget.BaseSimpleWidgetConfigActivity
import com.minhtu.myfamily.ui.widget.SimpleWidgetStyle

class BankQrWidgetConfigActivity : BaseSimpleWidgetConfigActivity() {

    override val prefNamespace: String = BankQrWidgetProvider.STYLE_NAMESPACE
    override val configTitle: String = "Cài đặt tiện ích QR"
    override val defaultStyle: SimpleWidgetStyle = SimpleWidgetStyle(
        themeMode = WidgetThemeMode.LIGHT,
        bgOpacityPercent = 97
    )

    override fun buildPreviewRemoteViews(
        appWidgetId: Int,
        style: SimpleWidgetStyle
    ): RemoteViews {
        return BankQrWidgetProvider.buildRemoteViews(
            context = this,
            appWidgetId = appWidgetId,
            styleOverride = style
        )
    }

    override fun onApplyAndRefresh(appWidgetId: Int) {
        BankQrWidgetProvider.updateWidget(
            context = this,
            appWidgetManager = AppWidgetManager.getInstance(this),
            appWidgetId = appWidgetId
        )
    }
}
