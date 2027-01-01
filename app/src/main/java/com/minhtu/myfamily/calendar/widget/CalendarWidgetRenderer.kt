package com.minhtu.myfamily.calendar.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.minhtu.myfamily.R
import com.minhtu.myfamily.calendar.CalendarActivity
import com.minhtu.myfamily.calendar.CalendarEvent
import com.minhtu.myfamily.calendar.CalendarEventDbHelper
import com.minhtu.myfamily.calendar.CalendarEventEditorActivity
import com.minhtu.myfamily.calendar.CalendarType
import com.minhtu.myfamily.calendar.EventReminderScheduler
import com.minhtu.myfamily.calendar.SolarDate
import com.minhtu.myfamily.calendar.VietnameseLunarCalendar
import com.minhtu.myfamily.theme.ThemeManager

data class WidgetPalette(
    val isDark: Boolean,
    val bgBaseColor: Int,
    val panelBgColor: Int,
    val itemBgColor: Int,
    val borderColor: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textMuted: Int,
    val primaryColor: Int,
    val primarySoftColor: Int,
    val lunarAccent: Int,
    val lunarSoft: Int,
    val sundayColor: Int
)

object CalendarWidgetRenderer {

    private val WEEKDAYS = arrayOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    fun resolvePalette(context: Context, settings: CalendarWidgetSettings): WidgetPalette {
        val appTheme = ThemeManager.getActiveTheme(context)
        val systemNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = when (settings.themeMode) {
            WidgetThemeMode.SYSTEM -> systemNight
            WidgetThemeMode.LIGHT -> false
            WidgetThemeMode.DARK -> true
        }

        val alpha = ((settings.bgOpacityPercent.coerceIn(0, 100) / 100f) * 255f).toInt()
        val rawBg = if (isDark) Color.parseColor("#1B1920") else Color.WHITE
        val rawPanel = if (isDark) Color.parseColor("#24212B") else appTheme.surfaceSoftColor
        val rawItem = if (isDark) Color.parseColor("#2B2733") else Color.WHITE
        val borderAlpha = if (alpha == 0) 0 else (alpha * 0.85f).toInt().coerceIn(0, 255)
        val rawBorder = if (isDark) Color.parseColor("#3B3647") else appTheme.borderColor

        return WidgetPalette(
            isDark = isDark,
            bgBaseColor = ColorUtils.setAlphaComponent(rawBg, alpha),
            panelBgColor = ColorUtils.setAlphaComponent(rawPanel, (alpha * 0.9f).toInt().coerceIn(0, 255)),
            itemBgColor = ColorUtils.setAlphaComponent(rawItem, alpha.coerceAtLeast(if (alpha > 0) 140 else 0)),
            borderColor = ColorUtils.setAlphaComponent(rawBorder, borderAlpha),
            textPrimary = if (isDark) Color.parseColor("#F4F2F7") else Color.parseColor("#241921"),
            textSecondary = if (isDark) Color.parseColor("#B9B1C4") else Color.parseColor("#6D5D67"),
            textMuted = if (isDark) Color.parseColor("#8B8296") else Color.parseColor("#9C8E96"),
            primaryColor = if (isDark) ColorUtils.blendARGB(appTheme.primaryColor, Color.WHITE, 0.22f) else appTheme.primaryColor,
            primarySoftColor = if (isDark) ColorUtils.setAlphaComponent(appTheme.primaryColor, 72) else appTheme.primarySoftColor,
            lunarAccent = if (isDark) Color.parseColor("#F2B84B") else Color.parseColor("#B7801E"),
            lunarSoft = if (isDark) Color.parseColor("#47391E") else Color.parseColor("#FDF5E2"),
            sundayColor = if (isDark) Color.parseColor("#FF7A7A") else Color.parseColor("#C62828")
        )
    }

    fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        options: Bundle?
    ): RemoteViews {
        val settings = CalendarWidgetPrefs.getSettings(context, appWidgetId)
        val palette = resolvePalette(context, settings)
        val views = RemoteViews(context.packageName, R.layout.widget_calendar)

        val today = EventReminderScheduler.todaySolarDate()
        val lunarToday = VietnameseLunarCalendar.solarToLunar(today.day, today.month, today.year)
        val allEvents = CalendarEventDbHelper.getInstance(context).getAllEvents()

        val maxWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320)?.takeIf { it > 0 } ?: 320
        val maxHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 320)?.takeIf { it > 0 } ?: 320
        val showMiniCalendar = maxHeightDp >= 210
        val maxTotalRows = when {
            maxHeightDp >= 380 -> 5
            maxHeightDp >= 290 -> 3
            maxHeightDp >= 210 -> 2
            else -> 3
        }

        // Background rounded rectangle with user-chosen opacity (XML shape -> 0 bytes Bitmap IPC)
        val bgOpaque = ColorUtils.setAlphaComponent(palette.bgBaseColor, 255)
        val bgAlpha = Color.alpha(palette.bgBaseColor)
        views.setImageViewResource(R.id.ivWidgetBg, R.drawable.bg_widget_rounded)
        views.setInt(R.id.ivWidgetBg, "setColorFilter", bgOpaque)
        views.setInt(R.id.ivWidgetBg, "setImageAlpha", bgAlpha)

        // Header icon badge (mini cuốn lịch)
        val badgeOpaque = ColorUtils.setAlphaComponent(palette.primarySoftColor, 255)
        val badgeAlpha = Color.alpha(palette.primarySoftColor)
        views.setImageViewResource(R.id.ivHeaderBadgeBg, R.drawable.bg_widget_badge)
        views.setInt(R.id.ivHeaderBadgeBg, "setColorFilter", badgeOpaque)
        views.setInt(R.id.ivHeaderBadgeBg, "setImageAlpha", badgeAlpha)
        views.setImageViewResource(R.id.ivHeaderBadgeIcon, R.drawable.ic_calendar)
        views.setInt(R.id.ivHeaderBadgeIcon, "setColorFilter", palette.primaryColor)

        // Header month title & lunar subtitle
        views.setTextViewText(R.id.tvWidgetMonthTitle, "Tháng ${today.month}, ${today.year}")
        views.setTextColor(R.id.tvWidgetMonthTitle, palette.textPrimary)
        views.setTextViewText(
            R.id.tvWidgetLunarSubtitle,
            "${lunarToday.day}/${lunarToday.month} âm • ${VietnameseLunarCalendar.canChiYear(lunarToday.year)}"
        )
        views.setTextColor(R.id.tvWidgetLunarSubtitle, palette.textSecondary)

        // Soft circular '+' button matching UI proposal
        val addBgOpaque = ColorUtils.setAlphaComponent(palette.primarySoftColor, 255)
        val addBgAlpha = Color.alpha(palette.primarySoftColor)
        views.setImageViewResource(R.id.ivWidgetAddBg, R.drawable.bg_widget_circle)
        views.setInt(R.id.ivWidgetAddBg, "setColorFilter", addBgOpaque)
        views.setInt(R.id.ivWidgetAddBg, "setImageAlpha", addBgAlpha)
        views.setInt(R.id.btnWidgetAdd, "setColorFilter", palette.primaryColor)
        views.setInt(R.id.ivWidgetDivider, "setBackgroundColor", palette.borderColor)

        val selectedDate = CalendarWidgetPrefs.getSelectedDate(context, appWidgetId, fallback = today)
        val lunarSelected = VietnameseLunarCalendar.solarToLunar(
            selectedDate.day,
            selectedDate.month,
            selectedDate.year
        )

        // ONLY the '+' button opens the app (pre-filled with currently selected day on the widget!)
        val addIntent = Intent(context, CalendarEventEditorActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(CalendarEventEditorActivity.EXTRA_INITIAL_DAY, selectedDate.day)
            putExtra(CalendarEventEditorActivity.EXTRA_INITIAL_MONTH, selectedDate.month)
            putExtra(CalendarEventEditorActivity.EXTRA_INITIAL_YEAR, selectedDate.year)
        }
        val addPi = PendingIntent.getActivity(
            context,
            appWidgetId * 100 + 2,
            addIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.flWidgetAddButton, addPi)

        // Native weekday header + Mini calendar grid bitmap + interactive touch overlay + legend row
        val weekdayIds = intArrayOf(
            R.id.tvWd0, R.id.tvWd1, R.id.tvWd2, R.id.tvWd3, R.id.tvWd4, R.id.tvWd5, R.id.tvWd6
        )
        val touchCellIds = intArrayOf(
            R.id.touch_c0, R.id.touch_c1, R.id.touch_c2, R.id.touch_c3,
            R.id.touch_c4, R.id.touch_c5, R.id.touch_c6
        )

        if (showMiniCalendar) {
            views.setViewVisibility(R.id.llWidgetWeekdays, View.VISIBLE)
            views.setViewVisibility(R.id.flWidgetCalendarFrame, View.VISIBLE)
            views.setViewVisibility(R.id.llWidgetLegend, View.VISIBLE)

            for (col in 0 until 7) {
                views.setTextColor(weekdayIds[col], if (col == 6) palette.sundayColor else palette.textSecondary)
            }

            val calBitmap = renderMiniCalendarBitmap(
                context = context,
                today = today,
                selectedDate = selectedDate,
                allEvents = allEvents,
                palette = palette,
                markerStyle = settings.markerStyle,
                widthDp = (maxWidthDp - 28).coerceIn(220, 420)
            )
            views.setImageViewBitmap(R.id.ivWidgetMiniCalendar, calBitmap)

            // Build exact matching touch overlay rows (5 or 6 rows x 7 clickable cells)
            val daysInMonth = VietnameseLunarCalendar.getSolarMonthDays(today.month, today.year)
            val firstJd = VietnameseLunarCalendar.jdFromDate(1, today.month, today.year)
            val mondayOffset = ((firstJd % 7) + 7) % 7
            val rowCount = if (mondayOffset + daysInMonth > 35) 6 else 5
            val startSolar = VietnameseLunarCalendar.addDays(SolarDate(1, today.month, today.year), -mondayOffset)

            views.removeAllViews(R.id.llCalendarTouchGrid)
            for (r in 0 until rowCount) {
                val rowView = RemoteViews(context.packageName, R.layout.widget_calendar_touch_row)
                for (c in 0 until 7) {
                    val cellSolar = VietnameseLunarCalendar.addDays(startSolar, r * 7 + c)
                    val selectIntent = Intent(context, CalendarWidgetProvider::class.java).apply {
                        action = CalendarWidgetProvider.ACTION_SELECT_DAY
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        putExtra(CalendarWidgetProvider.EXTRA_DAY, cellSolar.day)
                        putExtra(CalendarWidgetProvider.EXTRA_MONTH, cellSolar.month)
                        putExtra(CalendarWidgetProvider.EXTRA_YEAR, cellSolar.year)
                    }
                    val reqCode = appWidgetId * 1000 + r * 7 + c
                    val selectPi = PendingIntent.getBroadcast(
                        context,
                        reqCode,
                        selectIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    rowView.setOnClickPendingIntent(touchCellIds[c], selectPi)
                }
                views.addView(R.id.llCalendarTouchGrid, rowView)
            }

            views.setImageViewResource(R.id.ivLegendLunarDot, R.drawable.bg_widget_circle)
            views.setInt(R.id.ivLegendLunarDot, "setColorFilter", ColorUtils.setAlphaComponent(palette.lunarAccent, 255))
            views.setImageViewResource(R.id.ivLegendSolarDot, R.drawable.bg_widget_circle)
            views.setInt(R.id.ivLegendSolarDot, "setColorFilter", ColorUtils.setAlphaComponent(palette.primaryColor, 255))
            views.setTextColor(R.id.tvLegendLunar, palette.textSecondary)
            views.setTextColor(R.id.tvLegendSolar, palette.textSecondary)
            views.setTextViewText(
                R.id.tvWidgetSelectedHint,
                "%02d/%02d • %02d/%02d ÂL".format(selectedDate.day, selectedDate.month, lunarSelected.day, lunarSelected.month)
            )
            views.setTextColor(R.id.tvWidgetSelectedHint, palette.primaryColor)
        } else {
            views.setViewVisibility(R.id.llWidgetWeekdays, View.GONE)
            views.setViewVisibility(R.id.flWidgetCalendarFrame, View.GONE)
            views.setViewVisibility(R.id.llWidgetLegend, View.GONE)
        }

        // Group events into TODAY & UPCOMING
        val todayEvents = ArrayList<Pair<CalendarEvent, SolarDate>>()
        val upcomingEvents = ArrayList<Triple<CalendarEvent, SolarDate, Int>>()
        allEvents.forEach { event ->
            val next = VietnameseLunarCalendar.getNextOccurrence(event, today) ?: return@forEach
            val daysUntil = VietnameseLunarCalendar.daysBetween(today, next)
            if (daysUntil == 0) {
                todayEvents.add(event to next)
            } else if (daysUntil > 0) {
                upcomingEvents.add(Triple(event, next, daysUntil))
            }
        }
        upcomingEvents.sortWith(compareBy<Triple<CalendarEvent, SolarDate, Int>> { it.third }.thenBy { it.first.title.lowercase() })

        views.removeAllViews(R.id.llTodayList)
        views.removeAllViews(R.id.llUpcomingList)

        val hasToday = todayEvents.isNotEmpty()
        val hasUpcoming = upcomingEvents.isNotEmpty()

        if (!hasToday && !hasUpcoming) {
            views.setViewVisibility(R.id.llTodayGroup, View.GONE)
            views.setViewVisibility(R.id.llUpcomingGroup, View.GONE)
            views.setViewVisibility(R.id.llWidgetEmpty, View.VISIBLE)
            val emptyBadgeOpaque = ColorUtils.setAlphaComponent(palette.primarySoftColor, 255)
            val emptyBadgeAlpha = Color.alpha(palette.primarySoftColor)
            views.setImageViewResource(R.id.ivWidgetEmptyBadgeBg, R.drawable.bg_widget_badge)
            views.setInt(R.id.ivWidgetEmptyBadgeBg, "setColorFilter", emptyBadgeOpaque)
            views.setInt(R.id.ivWidgetEmptyBadgeBg, "setImageAlpha", emptyBadgeAlpha)
            views.setInt(R.id.ivWidgetEmptyIcon, "setColorFilter", palette.primaryColor)
            views.setTextColor(R.id.tvWidgetEmptyTitle, palette.textPrimary)
            views.setTextColor(R.id.tvWidgetEmptySubtitle, palette.textSecondary)
        } else {
            views.setViewVisibility(R.id.llWidgetEmpty, View.GONE)

            val visibleToday = todayEvents.take(maxTotalRows)
            val remainingSlots = (maxTotalRows - visibleToday.size).coerceAtLeast(if (hasUpcoming && visibleToday.size < maxTotalRows) 1 else 0)
            val visibleUpcoming = upcomingEvents.take(remainingSlots)

            if (hasToday) {
                views.setViewVisibility(R.id.llTodayGroup, View.VISIBLE)
                views.setTextColor(R.id.tvTodayGroupLabel, palette.primaryColor)
                views.setTextViewText(R.id.tvTodayGroupCount, todayEvents.size.toString())
                views.setTextColor(R.id.tvTodayGroupCount, palette.textMuted)
                visibleToday.forEach { (event, date) ->
                    views.addView(
                        R.id.llTodayList,
                        buildEventRowView(context, appWidgetId, event, date, 0, palette, isToday = true)
                    )
                }
            } else {
                views.setViewVisibility(R.id.llTodayGroup, View.GONE)
            }

            if (hasUpcoming && visibleUpcoming.isNotEmpty()) {
                views.setViewVisibility(R.id.llUpcomingGroup, View.VISIBLE)
                views.setTextColor(R.id.tvUpcomingGroupLabel, palette.textSecondary)
                views.setTextViewText(R.id.tvUpcomingGroupCount, upcomingEvents.size.toString())
                views.setTextColor(R.id.tvUpcomingGroupCount, palette.textMuted)
                visibleUpcoming.forEach { (event, date, daysUntil) ->
                    views.addView(
                        R.id.llUpcomingList,
                        buildEventRowView(context, appWidgetId, event, date, daysUntil, palette, isToday = false)
                    )
                }
            } else {
                views.setViewVisibility(R.id.llUpcomingGroup, View.GONE)
            }
        }

        return views
    }

    private fun buildEventRowView(
        context: Context,
        appWidgetId: Int,
        event: CalendarEvent,
        occurrence: SolarDate,
        daysUntil: Int,
        palette: WidgetPalette,
        isToday: Boolean
    ): RemoteViews {
        val row = RemoteViews(context.packageName, R.layout.widget_calendar_event_item)
        val isLunar = event.calendarType == CalendarType.LUNAR
        val badgeBg = if (isLunar) palette.lunarSoft else palette.primarySoftColor
        val badgeFg = if (isLunar) palette.lunarAccent else palette.primaryColor

        val itemOpaque = ColorUtils.setAlphaComponent(palette.itemBgColor, 255)
        val itemAlpha = Color.alpha(palette.itemBgColor)
        row.setImageViewResource(R.id.ivItemBg, R.drawable.bg_widget_item)
        row.setInt(R.id.ivItemBg, "setColorFilter", itemOpaque)
        row.setInt(R.id.ivItemBg, "setImageAlpha", itemAlpha)

        val dayBadgeOpaque = ColorUtils.setAlphaComponent(badgeBg, 255)
        val dayBadgeAlpha = Color.alpha(badgeBg)
        row.setImageViewResource(R.id.ivItemDateBadgeBg, R.drawable.bg_widget_badge)
        row.setInt(R.id.ivItemDateBadgeBg, "setColorFilter", dayBadgeOpaque)
        row.setInt(R.id.ivItemDateBadgeBg, "setImageAlpha", dayBadgeAlpha)
        val isLargeFont = com.minhtu.myfamily.ui.design.DesignSystem.isLargeFont(context)
        row.setTextViewText(R.id.tvItemDay, occurrence.day.toString())
        row.setTextColor(R.id.tvItemDay, badgeFg)
        if (isLargeFont) {
            row.setViewVisibility(R.id.tvItemType, View.GONE)
        } else {
            row.setViewVisibility(R.id.tvItemType, View.VISIBLE)
            row.setTextViewText(R.id.tvItemType, if (isLunar) "ÂL" else "DL")
            row.setTextColor(R.id.tvItemType, badgeFg)
        }

        row.setTextViewText(R.id.tvItemTitle, event.title)
        row.setTextColor(R.id.tvItemTitle, palette.textPrimary)

        val lunar = VietnameseLunarCalendar.solarToLunar(occurrence.day, occurrence.month, occurrence.year)
        val subtitle = "%02d/%02d • %02d/%02d ÂL".format(occurrence.day, occurrence.month, lunar.day, lunar.month)
        row.setTextViewText(R.id.tvItemSubtitle, subtitle)
        row.setTextColor(R.id.tvItemSubtitle, palette.textSecondary)

        val countdown = when (daysUntil) {
            0 -> "Hôm nay"
            1 -> "Ngày mai"
            else -> if (isLargeFont) "Còn $daysUntil..." else "Còn $daysUntil ngày"
        }
        row.setTextViewText(R.id.tvItemCountdown, countdown)
        row.setTextColor(R.id.tvItemCountdown, if (isToday) palette.primaryColor else badgeFg)

        val editIntent = Intent(context, CalendarEventEditorActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(CalendarEventEditorActivity.EXTRA_EVENT_ID, event.id)
        }
        val editPi = PendingIntent.getActivity(
            context,
            (appWidgetId.toString() + event.id).hashCode(),
            editIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        row.setOnClickPendingIntent(R.id.flItemRoot, editPi)
        return row
    }

    internal fun renderMiniCalendarBitmap(
        context: Context,
        today: SolarDate,
        allEvents: List<CalendarEvent>,
        palette: WidgetPalette,
        markerStyle: WidgetMarkerStyle,
        widthDp: Int,
        selectedDate: SolarDate = today
    ): Bitmap {
        val rawDensity = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val daysInMonth = VietnameseLunarCalendar.getSolarMonthDays(today.month, today.year)
        val firstJd = VietnameseLunarCalendar.jdFromDate(1, today.month, today.year)
        val mondayOffset = ((firstJd % 7) + 7) % 7
        val rowCount = if (mondayOffset + daysInMonth > 35) 6 else 5

        val baseHeightDp = rowCount * 34f
        val maxBytes = 550_000f
        val maxScaleForBudget = kotlin.math.sqrt(maxBytes / (4f * widthDp * baseHeightDp))
        val density = minOf(rawDensity, maxScaleForBudget, 1.85f).coerceAtLeast(1f)

        val widthPx = (widthDp * density).toInt().coerceAtLeast(140)
        val cellHeight = 34f * density
        val heightPx = (rowCount * cellHeight).toInt().coerceAtLeast(100)
        val cellWidth = widthPx / 7f

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val solarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val lunarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8.5f * density
            typeface = Typeface.DEFAULT
            textAlign = Paint.Align.CENTER
        }
        val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val selectedFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.primaryColor
            style = Paint.Style.FILL
        }
        val todaySoftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.primarySoftColor
            style = Paint.Style.FILL
        }
        val todayStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.primaryColor
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * density
        }

        val totalCells = rowCount * 7
        val startSolar = VietnameseLunarCalendar.addDays(SolarDate(1, today.month, today.year), -mondayOffset)

        for (i in 0 until totalCells) {
            val row = i / 7
            val col = i % 7
            val solar = VietnameseLunarCalendar.addDays(startSolar, i)
            val lunar = VietnameseLunarCalendar.solarToLunar(solar.day, solar.month, solar.year)
            val isCurrentMonth = solar.month == today.month && solar.year == today.year
            val isToday = solar == today
            val isSelected = solar == selectedDate

            var hasLunar = false
            var hasSolar = false
            for (event in allEvents) {
                if (VietnameseLunarCalendar.doesEventOccurOn(event, solar)) {
                    if (event.calendarType == CalendarType.LUNAR) hasLunar = true else hasSolar = true
                    if (hasLunar && hasSolar) break
                }
            }

            val cx = col * cellWidth + cellWidth / 2f
            val top = row * cellHeight
            val rect = RectF(
                cx - cellWidth * 0.4f,
                top + 2f * density,
                cx + cellWidth * 0.4f,
                top + cellHeight - 2f * density
            )

            val special = com.minhtu.myfamily.calendar.SpecialDays.getForDate(solar, lunar)
            when {
                isSelected -> {
                    canvas.drawRoundRect(rect, 9f * density, 9f * density, selectedFillPaint)
                }

                isToday -> {
                    canvas.drawRoundRect(rect, 9f * density, 9f * density, todaySoftPaint)
                    canvas.drawRoundRect(rect, 9f * density, 9f * density, todayStrokePaint)
                }

                special != null && isCurrentMonth -> {
                    markerPaint.color = special.softBgColor
                    markerPaint.style = Paint.Style.FILL
                    canvas.drawRoundRect(rect, 9f * density, 9f * density, markerPaint)
                    markerPaint.color = special.borderColor
                    markerPaint.style = Paint.Style.STROKE
                    markerPaint.strokeWidth = 0.9f * density
                    canvas.drawRoundRect(rect, 9f * density, 9f * density, markerPaint)
                    markerPaint.style = Paint.Style.FILL
                }
            }

            solarPaint.color = when {
                isSelected -> Color.WHITE
                isToday -> palette.primaryColor
                !isCurrentMonth -> ColorUtils.setAlphaComponent(palette.textMuted, 120)
                special != null -> special.accentColor
                col == 6 -> palette.sundayColor
                else -> palette.textPrimary
            }
            lunarPaint.color = when {
                isSelected -> Color.argb(230, 255, 255, 255)
                isToday -> palette.primaryColor
                !isCurrentMonth -> ColorUtils.setAlphaComponent(palette.textMuted, 95)
                special != null -> special.accentColor
                lunar.day == 1 || lunar.day == 15 -> palette.lunarAccent
                else -> palette.textSecondary
            }

            canvas.drawText(solar.day.toString(), cx, top + 13.5f * density, solarPaint)
            canvas.drawText(lunar.formatCellLabel(), cx, top + 23f * density, lunarPaint)

            if (special != null && (isCurrentMonth || isSelected)) {
                val iconDrawable = androidx.core.content.ContextCompat.getDrawable(context, special.iconRes)?.mutate()
                if (iconDrawable != null) {
                    val iconSize = (12.5f * density).toInt()
                    val left = (rect.right - iconSize + 1.5f * density).toInt()
                    val iconTop = (rect.top - 2.5f * density).toInt().coerceAtLeast(0)
                    iconDrawable.setBounds(left, iconTop, left + iconSize, iconTop + iconSize)
                    iconDrawable.draw(canvas)
                }
            }

            if (hasLunar || hasSolar) {
                val markerY = top + 28f * density
                if (markerStyle == WidgetMarkerStyle.DOT) {
                    val radius = 2.1f * density
                    when {
                        hasLunar && hasSolar -> {
                            markerPaint.color = if (isSelected) Color.WHITE else palette.lunarAccent
                            canvas.drawCircle(cx - 3.2f * density, markerY, radius, markerPaint)
                            markerPaint.color = if (isSelected) Color.argb(220, 255, 255, 255) else palette.primaryColor
                            canvas.drawCircle(cx + 3.2f * density, markerY, radius, markerPaint)
                        }
                        hasLunar -> {
                            markerPaint.color = if (isSelected) Color.WHITE else palette.lunarAccent
                            canvas.drawCircle(cx, markerY, radius, markerPaint)
                        }
                        else -> {
                            markerPaint.color = if (isSelected) Color.WHITE else palette.primaryColor
                            canvas.drawCircle(cx, markerY, radius, markerPaint)
                        }
                    }
                } else {
                    val lineH = 2.5f * density
                    when {
                        hasLunar && hasSolar -> {
                            val halfW = 7.5f * density
                            markerPaint.color = if (isSelected) Color.WHITE else palette.lunarAccent
                            canvas.drawRoundRect(RectF(cx - halfW, markerY - lineH / 2f, cx, markerY + lineH / 2f), lineH, lineH, markerPaint)
                            markerPaint.color = if (isSelected) Color.argb(215, 255, 255, 255) else palette.primaryColor
                            canvas.drawRoundRect(RectF(cx, markerY - lineH / 2f, cx + halfW, markerY + lineH / 2f), lineH, lineH, markerPaint)
                        }
                        hasLunar -> {
                            val halfW = 7f * density
                            markerPaint.color = if (isSelected) Color.WHITE else palette.lunarAccent
                            canvas.drawRoundRect(RectF(cx - halfW, markerY - lineH / 2f, cx + halfW, markerY + lineH / 2f), lineH, lineH, markerPaint)
                        }
                        else -> {
                            val halfW = 7f * density
                            markerPaint.color = if (isSelected) Color.WHITE else palette.primaryColor
                            canvas.drawRoundRect(RectF(cx - halfW, markerY - lineH / 2f, cx + halfW, markerY + lineH / 2f), lineH, lineH, markerPaint)
                        }
                    }
                }
            }
        }

        return bitmap
    }
}
