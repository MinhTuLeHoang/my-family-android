package com.minhtu.myfamily.calendar.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.minhtu.myfamily.R
import com.minhtu.myfamily.calendar.CalendarEventDbHelper
import com.minhtu.myfamily.calendar.CalendarEventEditorActivity
import com.minhtu.myfamily.calendar.CalendarType
import com.minhtu.myfamily.calendar.EventReminderScheduler
import com.minhtu.myfamily.theme.ThemeManager

class CalendarLockScreenWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = buildRemoteViews(context, appWidgetId)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun refreshAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, CalendarLockScreenWidgetProvider::class.java)
            )
            ids.forEach { id ->
                updateWidget(appContext, manager, id)
            }
        }

        private fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_calendar_lockscreen)
            val today = EventReminderScheduler.todaySolarDate()
            val allEvents = CalendarEventDbHelper.getInstance(context).getAllEvents()
            val selection = CalendarLockScreenSelector.select(allEvents, today)

            // Nếu tổng = 0 thì ẩn toàn bộ nội dung widget màn hình khóa
            if (selection.isEmpty) {
                views.setViewVisibility(R.id.flLockRoot, View.GONE)
                return views
            }

            views.setViewVisibility(R.id.flLockRoot, View.VISIBLE)

            val appTheme = ThemeManager.getActiveTheme(context)
            val primaryLight = ColorUtils.blendARGB(appTheme.primaryColor, Color.WHITE, 0.35f)
            val lunarAmber = Color.parseColor("#F2B84B")

            // Nền tối bán trong suốt dịu mắt cho màn hình khóa (0 bytes Bitmap IPC)
            views.setImageViewResource(R.id.ivLockBg, R.drawable.bg_widget_rounded)
            views.setInt(R.id.ivLockBg, "setColorFilter", Color.parseColor("#141318"))
            views.setInt(R.id.ivLockBg, "setImageAlpha", 160)

            views.setInt(R.id.ivLockHeaderIcon, "setColorFilter", primaryLight)
            views.setTextViewText(
                R.id.tvLockHeader,
                if (selection.usedMonthFallback) "SẮP TỚI TRONG THÁNG" else "HÔM NAY & SẮP TỚI"
            )
            views.setTextColor(R.id.tvLockHeader, Color.argb(200, 255, 255, 255))

            if (selection.extraCount > 0) {
                views.setViewVisibility(R.id.tvLockExtraBadge, View.VISIBLE)
                views.setTextViewText(R.id.tvLockExtraBadge, "+${selection.extraCount}")
                views.setTextColor(R.id.tvLockExtraBadge, primaryLight)
            } else {
                views.setViewVisibility(R.id.tvLockExtraBadge, View.GONE)
            }

            views.removeAllViews(R.id.llLockEventList)
            selection.visibleItems.forEach { item ->
                val row = RemoteViews(context.packageName, R.layout.widget_calendar_lockscreen_item)
                val isLunar = item.event.calendarType == CalendarType.LUNAR
                val dotColor = if (isLunar) lunarAmber else primaryLight

                row.setImageViewResource(R.id.ivLockDot, R.drawable.bg_widget_circle)
                row.setInt(R.id.ivLockDot, "setColorFilter", dotColor)
                row.setTextViewText(R.id.tvLockItemTitle, item.event.title)
                row.setTextColor(R.id.tvLockItemTitle, Color.WHITE)

                val countdownText = when (item.daysUntil) {
                    0 -> "Hôm nay"
                    1 -> "Ngày mai"
                    else -> "Còn ${item.daysUntil}n"
                }
                row.setTextViewText(R.id.tvLockItemCountdown, countdownText)
                row.setTextColor(
                    R.id.tvLockItemCountdown,
                    if (item.daysUntil == 0) primaryLight else Color.argb(215, 255, 255, 255)
                )

                val openIntent = Intent(context, CalendarEventEditorActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(CalendarEventEditorActivity.EXTRA_EVENT_ID, item.event.id)
                }
                val pi = PendingIntent.getActivity(
                    context,
                    ("lock_$appWidgetId:${item.event.id}").hashCode(),
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                row.setOnClickPendingIntent(R.id.llLockItemRoot, pi)
                views.addView(R.id.llLockEventList, row)
            }

            return views
        }
    }
}
