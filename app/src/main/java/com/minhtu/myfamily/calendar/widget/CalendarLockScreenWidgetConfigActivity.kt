package com.minhtu.myfamily.calendar.widget

import android.appwidget.AppWidgetManager
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.minhtu.myfamily.R
import com.minhtu.myfamily.calendar.CalendarEventDbHelper
import com.minhtu.myfamily.calendar.CalendarType
import com.minhtu.myfamily.calendar.EventReminderScheduler
import com.minhtu.myfamily.ui.widget.BaseSimpleWidgetConfigActivity
import com.minhtu.myfamily.ui.widget.SimpleWidgetStyle
import com.minhtu.myfamily.ui.widget.SimpleWidgetStylePrefs

class CalendarLockScreenWidgetConfigActivity : BaseSimpleWidgetConfigActivity() {

    override val prefNamespace: String = CalendarLockScreenWidgetProvider.STYLE_NAMESPACE
    override val configTitle: String = "Cài đặt lịch màn hình khóa"
    override val previewHeightDp: Int = 112
    override val defaultStyle: SimpleWidgetStyle = SimpleWidgetStyle(
        themeMode = WidgetThemeMode.DARK,
        bgOpacityPercent = 63
    )

    override fun inflatePreviewView(
        parent: ViewGroup,
        appWidgetId: Int,
        style: SimpleWidgetStyle
    ): View {
        val ctx = this
        val view = layoutInflater.inflate(R.layout.widget_calendar_lockscreen, parent, false)
        val today = EventReminderScheduler.todaySolarDate()
        val allEvents = CalendarEventDbHelper.getInstance(ctx).getAllEvents()
        val selection = CalendarLockScreenSelector.select(allEvents, today)

        val isDark = SimpleWidgetStylePrefs.resolveIsDark(ctx, style.themeMode)
        val bgAlpha = ((style.bgOpacityPercent.coerceIn(0, 100) / 100f) * 255f).toInt()
        val bgColor = if (isDark) Color.parseColor("#141318") else Color.WHITE
        val primaryAccent = if (isDark) ColorUtils.blendARGB(activeTheme.primaryColor, Color.WHITE, 0.35f) else activeTheme.primaryColor
        val lunarAmber = if (isDark) Color.parseColor("#F2B84B") else Color.parseColor("#B7801E")
        val headerColor = if (isDark) Color.argb(200, 255, 255, 255) else Color.parseColor("#6D5D67")
        val titleColor = if (isDark) Color.WHITE else Color.parseColor("#241921")
        val countdownColor = if (isDark) Color.argb(215, 255, 255, 255) else Color.parseColor("#6D5D67")

        view.findViewById<View>(R.id.flLockRoot).visibility = View.VISIBLE
        view.findViewById<ImageView>(R.id.ivLockBg).apply {
            setImageResource(R.drawable.bg_widget_rounded)
            setColorFilter(bgColor)
            imageAlpha = bgAlpha
        }
        view.findViewById<ImageView>(R.id.ivLockHeaderIcon).setColorFilter(primaryAccent)
        view.findViewById<TextView>(R.id.tvLockHeader).apply {
            text = if (selection.usedMonthFallback) "SẮP TỚI TRONG THÁNG" else "HÔM NAY & SẮP TỚI"
            setTextColor(headerColor)
        }
        val extraBadge = view.findViewById<TextView>(R.id.tvLockExtraBadge)
        if (selection.extraCount > 0) {
            extraBadge.visibility = View.VISIBLE
            extraBadge.text = "+${selection.extraCount}"
            extraBadge.setTextColor(primaryAccent)
        } else {
            extraBadge.visibility = View.GONE
        }

        val listHost = view.findViewById<LinearLayout>(R.id.llLockEventList)
        listHost.removeAllViews()

        if (selection.isEmpty) {
            val row = layoutInflater.inflate(R.layout.widget_calendar_lockscreen_item, listHost, false)
            row.findViewById<ImageView>(R.id.ivLockDot).apply {
                setImageResource(R.drawable.bg_widget_circle)
                setColorFilter(primaryAccent)
            }
            row.findViewById<TextView>(R.id.tvLockItemTitle).apply {
                text = "Chưa có sự kiện sắp tới"
                setTextColor(titleColor)
            }
            row.findViewById<TextView>(R.id.tvLockItemCountdown).apply {
                text = "30 ngày"
                setTextColor(countdownColor)
            }
            listHost.addView(row)
            return view
        }

        selection.visibleItems.forEach { item ->
            val row = layoutInflater.inflate(R.layout.widget_calendar_lockscreen_item, listHost, false)
            val isLunar = item.event.calendarType == CalendarType.LUNAR
            row.findViewById<ImageView>(R.id.ivLockDot).apply {
                setImageResource(R.drawable.bg_widget_circle)
                setColorFilter(if (isLunar) lunarAmber else primaryAccent)
            }
            row.findViewById<TextView>(R.id.tvLockItemTitle).apply {
                text = item.event.title
                setTextColor(titleColor)
            }
            val countdownText = when (item.daysUntil) {
                0 -> "Hôm nay"
                1 -> "Ngày mai"
                else -> "${item.daysUntil} ngày"
            }
            row.findViewById<TextView>(R.id.tvLockItemCountdown).apply {
                text = countdownText
                setTextColor(if (item.daysUntil == 0) primaryAccent else countdownColor)
            }
            listHost.addView(row)
        }

        return view
    }

    override fun onApplyAndRefresh(appWidgetId: Int) {
        CalendarLockScreenWidgetProvider.updateWidget(
            context = this,
            appWidgetManager = AppWidgetManager.getInstance(this),
            appWidgetId = appWidgetId
        )
    }
}
