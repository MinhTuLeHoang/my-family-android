package com.minhtu.myfamily.calendar.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle

class CalendarWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SELECT_DAY) {
            val appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
            val day = intent.getIntExtra(EXTRA_DAY, 0)
            val month = intent.getIntExtra(EXTRA_MONTH, 0)
            val year = intent.getIntExtra(EXTRA_YEAR, 0)
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
                day in 1..31 && month in 1..12 && year > 1900
            ) {
                CalendarWidgetPrefs.saveSelectedDate(
                    context,
                    appWidgetId,
                    com.minhtu.myfamily.calendar.SolarDate(day, month, year)
                )
                val manager = AppWidgetManager.getInstance(context)
                updateWidget(context, manager, appWidgetId)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { appWidgetId ->
            CalendarWidgetPrefs.deleteSettings(context, appWidgetId)
        }
    }

    companion object {
        const val ACTION_SELECT_DAY = "com.minhtu.myfamily.action.WIDGET_SELECT_DAY"
        const val EXTRA_DAY = "extra_day"
        const val EXTRA_MONTH = "extra_month"
        const val EXTRA_YEAR = "extra_year"

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            options: Bundle? = null
        ) {
            val resolvedOptions = options ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            val views = CalendarWidgetRenderer.buildRemoteViews(context, appWidgetId, resolvedOptions)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun refreshAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, CalendarWidgetProvider::class.java)
            )
            ids.forEach { id ->
                updateWidget(appContext, manager, id)
            }
            CalendarLockScreenWidgetProvider.refreshAll(appContext)
        }
    }
}
