package com.minhtu.myfamily.calendar.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem

class CalendarWidgetConfigActivity : AppCompatActivity() {

    private lateinit var activeTheme: AppTheme
    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    private lateinit var flPreviewContainer: FrameLayout
    private lateinit var flWidgetPreviewHost: FrameLayout
    private lateinit var btnThemeSystem: MaterialButton
    private lateinit var btnThemeLight: MaterialButton
    private lateinit var btnThemeDark: MaterialButton
    private lateinit var tvOpacityValue: TextView
    private lateinit var seekOpacity: SeekBar
    private lateinit var btnMarkerDot: MaterialButton
    private lateinit var btnMarkerUnderline: MaterialButton
    private lateinit var btnApplyWidget: MaterialButton

    private var themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM
    private var bgOpacityPercent: Int = 92
    private var markerStyle: WidgetMarkerStyle = WidgetMarkerStyle.DOT

    override fun onCreate(savedInstanceState: Bundle?) {
        activeTheme = ThemeManager.applyStyle(this)
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        setContentView(R.layout.activity_calendar_widget_config)
        ThemeManager.applyWindowBackground(this, activeTheme)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val current = CalendarWidgetPrefs.getSettings(this, appWidgetId)
        themeMode = current.themeMode
        bgOpacityPercent = current.bgOpacityPercent
        markerStyle = current.markerStyle

        bindViews()
        setupListeners()
        renderControlsAndPreview()
    }

    private fun bindViews() {
        flPreviewContainer = findViewById(R.id.flPreviewContainer)
        flWidgetPreviewHost = findViewById(R.id.flWidgetPreviewHost)
        btnThemeSystem = findViewById(R.id.btnThemeSystem)
        btnThemeLight = findViewById(R.id.btnThemeLight)
        btnThemeDark = findViewById(R.id.btnThemeDark)
        tvOpacityValue = findViewById(R.id.tvOpacityValue)
        seekOpacity = findViewById(R.id.seekOpacity)
        btnMarkerDot = findViewById(R.id.btnMarkerDot)
        btnMarkerUnderline = findViewById(R.id.btnMarkerUnderline)
        btnApplyWidget = findViewById(R.id.btnApplyWidget)

        flPreviewContainer.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#5C6BC0"),
                Color.parseColor("#C94F7C"),
                Color.parseColor("#F59E7A")
            )
        ).apply {
            cornerRadius = DesignSystem.dp(this@CalendarWidgetConfigActivity, 24f).toFloat()
        }

        tvOpacityValue.setTextColor(activeTheme.primaryColor)
        seekOpacity.progress = bgOpacityPercent
        seekOpacity.progressTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        seekOpacity.thumbTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        btnApplyWidget.backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
    }

    private fun setupListeners() {
        findViewById<com.minhtu.myfamily.ui.design.DsTopBar>(R.id.topBar).apply {
            onBackClick = { finish() }
            onCloseClick = { finish() }
        }

        btnThemeSystem.setOnClickListener {
            themeMode = WidgetThemeMode.SYSTEM
            renderControlsAndPreview()
        }
        btnThemeLight.setOnClickListener {
            themeMode = WidgetThemeMode.LIGHT
            renderControlsAndPreview()
        }
        btnThemeDark.setOnClickListener {
            themeMode = WidgetThemeMode.DARK
            renderControlsAndPreview()
        }

        btnMarkerDot.setOnClickListener {
            markerStyle = WidgetMarkerStyle.DOT
            renderControlsAndPreview()
        }
        btnMarkerUnderline.setOnClickListener {
            markerStyle = WidgetMarkerStyle.UNDERLINE
            renderControlsAndPreview()
        }

        seekOpacity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                bgOpacityPercent = progress
                tvOpacityValue.text = "$bgOpacityPercent%"
                renderPreview()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        btnApplyWidget.setOnClickListener {
            val settings = CalendarWidgetSettings(
                themeMode = themeMode,
                bgOpacityPercent = bgOpacityPercent,
                markerStyle = markerStyle
            )
            CalendarWidgetPrefs.saveSettings(this, appWidgetId, settings)

            val manager = AppWidgetManager.getInstance(this)
            CalendarWidgetProvider.updateWidget(this, manager, appWidgetId)

            val resultValue = Intent().apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            setResult(RESULT_OK, resultValue)
            finish()
        }
    }

    private fun renderControlsAndPreview() {
        styleToggle(btnThemeSystem, themeMode == WidgetThemeMode.SYSTEM)
        styleToggle(btnThemeLight, themeMode == WidgetThemeMode.LIGHT)
        styleToggle(btnThemeDark, themeMode == WidgetThemeMode.DARK)
        styleToggle(btnMarkerDot, markerStyle == WidgetMarkerStyle.DOT)
        styleToggle(btnMarkerUnderline, markerStyle == WidgetMarkerStyle.UNDERLINE)
        tvOpacityValue.text = "$bgOpacityPercent%"
        renderPreview()
    }

    private fun renderPreview() {
        val previewSettings = CalendarWidgetSettings(
            themeMode = themeMode,
            bgOpacityPercent = bgOpacityPercent,
            markerStyle = markerStyle
        )
        val palette = CalendarWidgetRenderer.resolvePalette(this, previewSettings)
        val today = com.minhtu.myfamily.calendar.EventReminderScheduler.todaySolarDate()
        val lunarToday = com.minhtu.myfamily.calendar.VietnameseLunarCalendar.solarToLunar(
            today.day,
            today.month,
            today.year
        )
        val realEvents = com.minhtu.myfamily.calendar.CalendarEventDbHelper.getInstance(this).getAllEvents()
        val allEvents = if (realEvents.isEmpty()) buildPreviewSampleEvents(today) else realEvents

        flWidgetPreviewHost.removeAllViews()
        val preview = layoutInflater.inflate(R.layout.widget_calendar, flWidgetPreviewHost, false)

        // Background + opacity
        preview.findViewById<android.widget.ImageView>(R.id.ivWidgetBg).apply {
            setImageResource(R.drawable.bg_widget_rounded)
            setColorFilter(androidx.core.graphics.ColorUtils.setAlphaComponent(palette.bgBaseColor, 255))
            imageAlpha = Color.alpha(palette.bgBaseColor)
        }

        // Header badge
        preview.findViewById<android.widget.ImageView>(R.id.ivHeaderBadgeBg).apply {
            setImageResource(R.drawable.bg_widget_badge)
            setColorFilter(androidx.core.graphics.ColorUtils.setAlphaComponent(palette.primarySoftColor, 255))
            imageAlpha = Color.alpha(palette.primarySoftColor)
        }
        preview.findViewById<android.widget.ImageView>(R.id.ivHeaderBadgeIcon).apply {
            setImageResource(R.drawable.ic_calendar)
            setColorFilter(palette.primaryColor)
        }

        // Header text
        preview.findViewById<TextView>(R.id.tvWidgetMonthTitle).apply {
            text = "Tháng ${today.month}, ${today.year}"
            setTextColor(palette.textPrimary)
        }
        preview.findViewById<TextView>(R.id.tvWidgetLunarSubtitle).apply {
            text = "${lunarToday.day}/${lunarToday.month} âm • ${com.minhtu.myfamily.calendar.VietnameseLunarCalendar.canChiYear(lunarToday.year)}"
            setTextColor(palette.textSecondary)
        }

        // Soft circular '+' button
        preview.findViewById<android.widget.ImageView>(R.id.ivWidgetAddBg).apply {
            setImageResource(R.drawable.bg_widget_circle)
            setColorFilter(androidx.core.graphics.ColorUtils.setAlphaComponent(palette.primarySoftColor, 255))
            imageAlpha = Color.alpha(palette.primarySoftColor)
        }
        preview.findViewById<android.widget.ImageView>(R.id.btnWidgetAdd).setColorFilter(palette.primaryColor)

        // Native weekday header + Mini calendar + legend
        val weekdayIds = intArrayOf(
            R.id.tvWd0, R.id.tvWd1, R.id.tvWd2, R.id.tvWd3, R.id.tvWd4, R.id.tvWd5, R.id.tvWd6
        )
        for (col in 0 until 7) {
            preview.findViewById<TextView>(weekdayIds[col]).setTextColor(
                if (col == 6) palette.sundayColor else palette.textSecondary
            )
        }
        val selectedDate = CalendarWidgetPrefs.getSelectedDate(this, appWidgetId, fallback = today)
        val lunarSelected = com.minhtu.myfamily.calendar.VietnameseLunarCalendar.solarToLunar(
            selectedDate.day,
            selectedDate.month,
            selectedDate.year
        )
        preview.findViewById<android.widget.ImageView>(R.id.ivWidgetMiniCalendar).setImageBitmap(
            CalendarWidgetRenderer.renderMiniCalendarBitmap(
                context = this,
                today = today,
                selectedDate = selectedDate,
                allEvents = allEvents,
                palette = palette,
                markerStyle = previewSettings.markerStyle,
                widthDp = 290
            )
        )
        preview.findViewById<android.widget.ImageView>(R.id.ivLegendLunarDot)
            .setColorFilter(androidx.core.graphics.ColorUtils.setAlphaComponent(palette.lunarAccent, 255))
        preview.findViewById<android.widget.ImageView>(R.id.ivLegendSolarDot)
            .setColorFilter(androidx.core.graphics.ColorUtils.setAlphaComponent(palette.primaryColor, 255))
        preview.findViewById<TextView>(R.id.tvLegendLunar).setTextColor(palette.textSecondary)
        preview.findViewById<TextView>(R.id.tvLegendSolar).setTextColor(palette.textSecondary)
        preview.findViewById<TextView>(R.id.tvWidgetSelectedHint).apply {
            text = "%02d/%02d • %02d/%02d ÂL".format(selectedDate.day, selectedDate.month, lunarSelected.day, lunarSelected.month)
            setTextColor(palette.primaryColor)
        }
        preview.findViewById<android.widget.ImageView>(R.id.ivWidgetDivider).setBackgroundColor(palette.borderColor)

        // Events preview (real events or empty state)
        val todayEvents = ArrayList<Pair<com.minhtu.myfamily.calendar.CalendarEvent, com.minhtu.myfamily.calendar.SolarDate>>()
        val upcomingEvents = ArrayList<Triple<com.minhtu.myfamily.calendar.CalendarEvent, com.minhtu.myfamily.calendar.SolarDate, Int>>()
        allEvents.forEach { event ->
            val next = com.minhtu.myfamily.calendar.VietnameseLunarCalendar.getNextOccurrence(event, today) ?: return@forEach
            val days = com.minhtu.myfamily.calendar.VietnameseLunarCalendar.daysBetween(today, next)
            if (days == 0) todayEvents.add(event to next)
            else if (days > 0) upcomingEvents.add(Triple(event, next, days))
        }
        upcomingEvents.sortWith(compareBy<Triple<com.minhtu.myfamily.calendar.CalendarEvent, com.minhtu.myfamily.calendar.SolarDate, Int>> { it.third }.thenBy { it.first.title.lowercase() })

        val llEmpty = preview.findViewById<android.widget.LinearLayout>(R.id.llWidgetEmpty)
        val llTodayGroup = preview.findViewById<android.widget.LinearLayout>(R.id.llTodayGroup)
        val llUpcomingGroup = preview.findViewById<android.widget.LinearLayout>(R.id.llUpcomingGroup)
        val llTodayList = preview.findViewById<android.widget.LinearLayout>(R.id.llTodayList)
        val llUpcomingList = preview.findViewById<android.widget.LinearLayout>(R.id.llUpcomingList)

        if (todayEvents.isEmpty() && upcomingEvents.isEmpty()) {
            llTodayGroup.visibility = android.view.View.GONE
            llUpcomingGroup.visibility = android.view.View.GONE
            llEmpty.visibility = android.view.View.VISIBLE
            llEmpty.layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            )
            val pad = DesignSystem.dp(this, 18f)
            llEmpty.setPadding(0, pad, 0, pad)
            preview.findViewById<android.widget.ImageView>(R.id.ivWidgetEmptyBadgeBg).apply {
                setImageResource(R.drawable.bg_widget_badge)
                setColorFilter(androidx.core.graphics.ColorUtils.setAlphaComponent(palette.primarySoftColor, 255))
                imageAlpha = Color.alpha(palette.primarySoftColor)
            }
            preview.findViewById<android.widget.ImageView>(R.id.ivWidgetEmptyIcon).setColorFilter(palette.primaryColor)
            preview.findViewById<TextView>(R.id.tvWidgetEmptyTitle).setTextColor(palette.textPrimary)
            preview.findViewById<TextView>(R.id.tvWidgetEmptySubtitle).setTextColor(palette.textSecondary)
        } else {
            llEmpty.visibility = android.view.View.GONE
            if (todayEvents.isNotEmpty()) {
                llTodayGroup.visibility = android.view.View.VISIBLE
                preview.findViewById<TextView>(R.id.tvTodayGroupLabel).setTextColor(palette.primaryColor)
                preview.findViewById<TextView>(R.id.tvTodayGroupCount).apply {
                    text = todayEvents.size.toString()
                    setTextColor(palette.textMuted)
                }
                todayEvents.take(2).forEach { (ev, occ) ->
                    llTodayList.addView(buildPreviewEventRow(llTodayList, ev, occ, 0, palette, true))
                }
            } else {
                llTodayGroup.visibility = android.view.View.GONE
            }
            if (upcomingEvents.isNotEmpty()) {
                llUpcomingGroup.visibility = android.view.View.VISIBLE
                preview.findViewById<TextView>(R.id.tvUpcomingGroupLabel).setTextColor(palette.textSecondary)
                preview.findViewById<TextView>(R.id.tvUpcomingGroupCount).apply {
                    text = upcomingEvents.size.toString()
                    setTextColor(palette.textMuted)
                }
                upcomingEvents.take(2).forEach { (ev, occ, days) ->
                    llUpcomingList.addView(buildPreviewEventRow(llUpcomingList, ev, occ, days, palette, false))
                }
            } else {
                llUpcomingGroup.visibility = android.view.View.GONE
            }
        }

        // Let preview wrap content naturally
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )
        flWidgetPreviewHost.addView(preview, lp)
    }

    private fun buildPreviewEventRow(
        parent: android.widget.LinearLayout,
        event: com.minhtu.myfamily.calendar.CalendarEvent,
        occ: com.minhtu.myfamily.calendar.SolarDate,
        daysUntil: Int,
        palette: WidgetPalette,
        isToday: Boolean
    ): android.view.View {
        val row = layoutInflater.inflate(R.layout.widget_calendar_event_item, parent, false)
        val isLunar = event.calendarType == com.minhtu.myfamily.calendar.CalendarType.LUNAR
        val badgeBg = if (isLunar) palette.lunarSoft else palette.primarySoftColor
        val badgeFg = if (isLunar) palette.lunarAccent else palette.primaryColor

        row.findViewById<android.widget.ImageView>(R.id.ivItemBg).apply {
            setImageResource(R.drawable.bg_widget_item)
            setColorFilter(androidx.core.graphics.ColorUtils.setAlphaComponent(palette.itemBgColor, 255))
            imageAlpha = Color.alpha(palette.itemBgColor)
        }
        row.findViewById<android.widget.ImageView>(R.id.ivItemDateBadgeBg).apply {
            setImageResource(R.drawable.bg_widget_badge)
            setColorFilter(androidx.core.graphics.ColorUtils.setAlphaComponent(badgeBg, 255))
            imageAlpha = Color.alpha(badgeBg)
        }
        val isLargeFont = com.minhtu.myfamily.ui.design.DesignSystem.isLargeFont(this)
        row.findViewById<TextView>(R.id.tvItemDay).apply {
            text = occ.day.toString()
            setTextColor(badgeFg)
        }
        row.findViewById<TextView>(R.id.tvItemType).apply {
            if (isLargeFont) {
                visibility = View.GONE
            } else {
                visibility = View.VISIBLE
                text = if (isLunar) "ÂL" else "DL"
                setTextColor(badgeFg)
            }
        }
        row.findViewById<TextView>(R.id.tvItemTitle).apply {
            text = event.title
            setTextColor(palette.textPrimary)
        }
        val lunar = com.minhtu.myfamily.calendar.VietnameseLunarCalendar.solarToLunar(occ.day, occ.month, occ.year)
        row.findViewById<TextView>(R.id.tvItemSubtitle).apply {
            text = "%02d/%02d • %02d/%02d ÂL".format(occ.day, occ.month, lunar.day, lunar.month)
            setTextColor(palette.textSecondary)
        }
        row.findViewById<TextView>(R.id.tvItemCountdown).apply {
            text = when (daysUntil) {
                0 -> "Hôm nay"
                1 -> "Ngày mai"
                else -> if (isLargeFont) "Còn $daysUntil..." else "Còn $daysUntil ngày"
            }
            setTextColor(if (isToday) palette.primaryColor else badgeFg)
        }
        return row
    }

    private fun styleToggle(button: MaterialButton, selected: Boolean) {
        if (selected) {
            button.backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
            button.setTextColor(Color.WHITE)
            button.strokeColor = ColorStateList.valueOf(activeTheme.primaryColor)
        } else {
            button.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
            button.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            button.strokeColor = ColorStateList.valueOf(activeTheme.borderColor)
        }
        button.cornerRadius = DesignSystem.dp(this, 12f)
    }

    /**
     * Generates 2 in-memory sample events (1 Lunar, 1 Solar) strictly for the widget
     * configuration preview so users can see DOT vs UNDERLINE markers even with an empty DB.
     */
    private fun buildPreviewSampleEvents(today: com.minhtu.myfamily.calendar.SolarDate): List<com.minhtu.myfamily.calendar.CalendarEvent> {
        val daysInMonth = com.minhtu.myfamily.calendar.VietnameseLunarCalendar.getSolarMonthDays(today.month, today.year)
        val lunarSampleDay = if (today.day + 2 <= daysInMonth) today.day + 2 else (today.day - 2).coerceAtLeast(1)
        val solarSampleDay = if (today.day + 5 <= daysInMonth) today.day + 5 else (today.day - 5).coerceAtLeast(1)

        val lunarDate = com.minhtu.myfamily.calendar.VietnameseLunarCalendar.solarToLunar(
            lunarSampleDay,
            today.month,
            today.year
        )
        return listOf(
            com.minhtu.myfamily.calendar.CalendarEvent(
                id = "preview_sample_lunar",
                title = "Sự kiện âm lịch (mẫu)",
                calendarType = com.minhtu.myfamily.calendar.CalendarType.LUNAR,
                day = lunarDate.day,
                month = lunarDate.month,
                year = lunarDate.year,
                isLeapMonth = lunarDate.isLeapMonth,
                repeatType = com.minhtu.myfamily.calendar.RepeatType.YEARLY
            ),
            com.minhtu.myfamily.calendar.CalendarEvent(
                id = "preview_sample_solar",
                title = "Sự kiện dương lịch (mẫu)",
                calendarType = com.minhtu.myfamily.calendar.CalendarType.SOLAR,
                day = solarSampleDay,
                month = today.month,
                year = today.year,
                isLeapMonth = false,
                repeatType = com.minhtu.myfamily.calendar.RepeatType.YEARLY
            )
        )
    }
}
