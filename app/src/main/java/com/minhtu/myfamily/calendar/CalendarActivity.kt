package com.minhtu.myfamily.calendar

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem
import com.minhtu.myfamily.ui.navigation.AppNavigator

class CalendarActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_FOCUS_DAY = "extra_focus_day"
        const val EXTRA_FOCUS_MONTH = "extra_focus_month"
        const val EXTRA_FOCUS_YEAR = "extra_focus_year"
    }

    private lateinit var activeTheme: AppTheme
    private lateinit var db: CalendarEventDbHelper

    private lateinit var topBar: com.minhtu.myfamily.ui.design.DsTopBar
    private lateinit var tvMonthTitle: TextView
    private lateinit var tvMonthLunarSubtitle: TextView
    private lateinit var tvSelectedSolar: TextView
    private lateinit var tvSelectedLunar: TextView
    private lateinit var tvSelectedCanChi: TextView
    private lateinit var tvSelectedDayEmpty: TextView
    private lateinit var rvSelectedDayEvents: RecyclerView
    private lateinit var tvUpcomingCount: TextView
    private lateinit var tvUpcomingEmpty: TextView
    private lateinit var rvUpcomingEvents: RecyclerView
    private lateinit var switchEnhancedReminder: MaterialSwitch
    private lateinit var llEnhancedReminderFooter: View
    private lateinit var tvEnhancedReminderStatus: TextView
    private lateinit var btnPreviewEnhancedReminder: MaterialButton

    private lateinit var monthAdapter: CalendarMonthAdapter
    private lateinit var selectedDayAdapter: CalendarEventAdapter
    private lateinit var upcomingAdapter: CalendarEventAdapter

    private var today: SolarDate = EventReminderScheduler.todaySolarDate()
    private var selectedDate: SolarDate = today
    private var displayedMonth: Int = today.month
    private var displayedYear: Int = today.year
    private var allEvents: List<CalendarEvent> = emptyList()
    private var waitingOverlayPermission: Boolean = false
    private var bindingEnhancedSwitch: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        activeTheme = ThemeManager.applyStyle(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar)
        ThemeManager.applyWindowBackground(this, activeTheme)
        AppNavigator.registerBackHandler(this)

        db = CalendarEventDbHelper.getInstance(this)
        today = EventReminderScheduler.todaySolarDate()

        val focusDay = intent.getIntExtra(EXTRA_FOCUS_DAY, 0)
        val focusMonth = intent.getIntExtra(EXTRA_FOCUS_MONTH, 0)
        val focusYear = intent.getIntExtra(EXTRA_FOCUS_YEAR, 0)
        if (focusDay > 0 && focusMonth in 1..12 && focusYear > 0) {
            selectedDate = SolarDate(focusDay, focusMonth, focusYear)
            displayedMonth = focusMonth
            displayedYear = focusYear
        } else {
            selectedDate = today
            displayedMonth = today.month
            displayedYear = today.year
        }

        bindViews()
        applyThemeAccents()
        setupListeners()
        refreshAll()
    }

    override fun onResume() {
        super.onResume()
        if (ThemeManager.getActiveTheme(this) != activeTheme) {
            recreate()
            return
        }
        today = EventReminderScheduler.todaySolarDate()
        if (waitingOverlayPermission) {
            waitingOverlayPermission = false
            if (CalendarUnlockPopupService.canDrawOverlays(this)) {
                CalendarEnhancedReminderPrefs.setEnabled(this, true)
                CalendarEnhancedReminderPrefs.clearSnooze(this)
                CalendarUnlockPopupService.syncServiceState(this)
                Toast.makeText(
                    this,
                    "Đã cấp quyền và bật nhắc nhở nổi khi mở máy.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    this,
                    "Bạn chưa cấp quyền hiển thị trên ứng dụng khác nên chưa thể bật nhắc nhở nổi.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        renderEnhancedReminderCard()
        CalendarUnlockPopupService.syncServiceState(this)
        refreshAll()
        updateTodayHolidayUi()
    }

    override fun onPause() {
        findViewById<FestiveParticleView>(R.id.festiveParticleView)?.stop()
        super.onPause()
    }

    private fun updateTodayHolidayUi() {
        val lunarToday = VietnameseLunarCalendar.solarToLunar(today.day, today.month, today.year)
        val todaySpecial = SpecialDays.getForDate(today, lunarToday)
        val card = findViewById<com.google.android.material.card.MaterialCardView>(R.id.cardTodayHoliday)
        val particles = findViewById<FestiveParticleView>(R.id.festiveParticleView)
        if (todaySpecial != null) {
            card.visibility = View.VISIBLE
            card.setCardBackgroundColor(todaySpecial.softBgColor)
            card.strokeColor = todaySpecial.borderColor
            findViewById<android.widget.ImageView>(R.id.ivTodayHolidayIcon).setImageResource(todaySpecial.iconRes)
            findViewById<TextView>(R.id.tvTodayHolidayTitle).apply {
                text = "Hôm nay: ${todaySpecial.title}"
                setTextColor(todaySpecial.accentColor)
            }
            findViewById<TextView>(R.id.tvTodayHolidayGreeting).text = todaySpecial.greeting
            particles.start(todaySpecial.particleStyle)
        } else {
            card.visibility = View.GONE
            particles.stop()
        }
    }

    private fun bindViews() {
        topBar = findViewById(R.id.topBar)
        tvMonthTitle = findViewById(R.id.tvMonthTitle)
        tvMonthLunarSubtitle = findViewById(R.id.tvMonthLunarSubtitle)
        tvSelectedSolar = findViewById(R.id.tvSelectedSolar)
        tvSelectedLunar = findViewById(R.id.tvSelectedLunar)
        tvSelectedCanChi = findViewById(R.id.tvSelectedCanChi)
        tvSelectedDayEmpty = findViewById(R.id.tvSelectedDayEmpty)
        rvSelectedDayEvents = findViewById(R.id.rvSelectedDayEvents)
        tvUpcomingCount = findViewById(R.id.tvUpcomingCount)
        tvUpcomingEmpty = findViewById(R.id.tvUpcomingEmpty)
        rvUpcomingEvents = findViewById(R.id.rvUpcomingEvents)
        switchEnhancedReminder = findViewById(R.id.switchEnhancedReminder)
        llEnhancedReminderFooter = findViewById(R.id.llEnhancedReminderFooter)
        tvEnhancedReminderStatus = findViewById(R.id.tvEnhancedReminderStatus)
        btnPreviewEnhancedReminder = findViewById(R.id.btnPreviewEnhancedReminder)

        monthAdapter = CalendarMonthAdapter(activeTheme) { cell ->
            selectedDate = cell.solar
            if (!cell.isCurrentMonth) {
                displayedMonth = cell.solar.month
                displayedYear = cell.solar.year
            }
            renderCalendarGrid()
            renderSelectedDayDetails()
        }
        findViewById<RecyclerView>(R.id.rvCalendarGrid).apply {
            layoutManager = GridLayoutManager(this@CalendarActivity, 7)
            adapter = monthAdapter
        }

        selectedDayAdapter = CalendarEventAdapter(activeTheme) { event ->
            openEditEvent(event.id)
        }
        rvSelectedDayEvents.apply {
            layoutManager = LinearLayoutManager(this@CalendarActivity)
            adapter = selectedDayAdapter
        }

        upcomingAdapter = CalendarEventAdapter(activeTheme) { event ->
            openEditEvent(event.id)
        }
        rvUpcomingEvents.apply {
            layoutManager = LinearLayoutManager(this@CalendarActivity)
            adapter = upcomingAdapter
        }
    }

    private fun applyThemeAccents() {
        topBar.applyTheme(activeTheme)

        findViewById<MaterialButton>(R.id.btnToday).setTextColor(activeTheme.primaryColor)
        val btnAddEventOnDay = findViewById<MaterialButton>(R.id.btnAddEventOnDay)
        DesignSystem.styleTonalButton(btnAddEventOnDay, activeTheme)
        if (DesignSystem.isLargeFont(this)) {
            btnAddEventOnDay.visibility = View.GONE
        }

        findViewById<FloatingActionButton>(R.id.fabAddEvent).backgroundTintList =
            ColorStateList.valueOf(activeTheme.primaryColor)

        val lunarColor = ContextCompat.getColor(this, R.color.tile_amber_fg)
        findViewById<View>(R.id.dotLegendLunar).background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(lunarColor)
        }
        findViewById<View>(R.id.dotLegendSolar).background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(activeTheme.primaryColor)
        }

        tvUpcomingEmpty.background = DesignSystem.roundedBox(
            context = this,
            fillColor = ContextCompat.getColor(this, R.color.surface_card),
            strokeColor = ContextCompat.getColor(this, R.color.border_subtle),
            strokeWidthDp = 1f,
            cornerRadiusDp = 16f
        )

        findViewById<View>(R.id.badgeEnhancedReminder).background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(activeTheme.primarySoftColor)
        }
        findViewById<ImageView>(R.id.ivEnhancedReminderIcon).imageTintList =
            ColorStateList.valueOf(activeTheme.primaryColor)
        btnPreviewEnhancedReminder.setTextColor(activeTheme.primaryColor)
    }

    private fun setupListeners() {
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            AppNavigator.finishBack(this)
        }
        findViewById<ImageButton>(R.id.btnClose).setOnClickListener {
            AppNavigator.closeLayerToHome(this)
        }
        findViewById<ImageButton>(R.id.btnPrevMonth).setOnClickListener {
            if (displayedMonth == 1) {
                displayedMonth = 12
                displayedYear -= 1
            } else {
                displayedMonth -= 1
            }
            renderCalendarGrid()
        }
        findViewById<ImageButton>(R.id.btnNextMonth).setOnClickListener {
            if (displayedMonth == 12) {
                displayedMonth = 1
                displayedYear += 1
            } else {
                displayedMonth += 1
            }
            renderCalendarGrid()
        }
        findViewById<MaterialButton>(R.id.btnToday).setOnClickListener {
            today = EventReminderScheduler.todaySolarDate()
            selectedDate = today
            displayedMonth = today.month
            displayedYear = today.year
            renderCalendarGrid()
            renderSelectedDayDetails()
        }
        findViewById<MaterialButton>(R.id.btnAddEventOnDay).setOnClickListener {
            openCreateEvent(selectedDate)
        }
        findViewById<FloatingActionButton>(R.id.fabAddEvent).setOnClickListener {
            openCreateEvent(selectedDate)
        }
        switchEnhancedReminder.setOnCheckedChangeListener { _, isChecked ->
            if (bindingEnhancedSwitch) return@setOnCheckedChangeListener
            if (isChecked) {
                if (!CalendarUnlockPopupService.canDrawOverlays(this)) {
                    bindingEnhancedSwitch = true
                    switchEnhancedReminder.isChecked = false
                    bindingEnhancedSwitch = false
                    showOverlayPermissionDialog()
                    return@setOnCheckedChangeListener
                }
                CalendarEnhancedReminderPrefs.setEnabled(this, true)
                CalendarEnhancedReminderPrefs.clearSnooze(this)
                CalendarUnlockPopupService.syncServiceState(this)
                renderEnhancedReminderCard()
                Toast.makeText(
                    this,
                    "Đã bật nhắc nhở nổi khi mở máy.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                CalendarEnhancedReminderPrefs.setEnabled(this, false)
                CalendarUnlockPopupService.syncServiceState(this)
                renderEnhancedReminderCard()
                Toast.makeText(
                    this,
                    "Đã tắt nhắc nhở nổi khi mở máy.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        btnPreviewEnhancedReminder.setOnClickListener {
            if (!CalendarUnlockPopupService.canDrawOverlays(this)) {
                showOverlayPermissionDialog()
                return@setOnClickListener
            }
            CalendarUnlockPopupService.showPreview(this)
        }
    }

    private fun renderEnhancedReminderCard() {
        val enabled = CalendarEnhancedReminderPrefs.isEnabled(this)
        val hasPermission = CalendarUnlockPopupService.canDrawOverlays(this)
        val effectiveOn = enabled && hasPermission

        bindingEnhancedSwitch = true
        switchEnhancedReminder.isChecked = effectiveOn
        bindingEnhancedSwitch = false

        if (effectiveOn) {
            llEnhancedReminderFooter.visibility = View.VISIBLE
            tvEnhancedReminderStatus.text = "Đang bật • Tự hiện khi mở khóa máy nếu hôm đó có sự kiện."
            tvEnhancedReminderStatus.setTextColor(activeTheme.primaryColor)
        } else if (enabled && !hasPermission) {
            llEnhancedReminderFooter.visibility = View.VISIBLE
            tvEnhancedReminderStatus.text = "Chưa có quyền hiển thị trên ứng dụng khác. Hãy bật lại để cấp quyền."
            tvEnhancedReminderStatus.setTextColor(ContextCompat.getColor(this, R.color.status_error))
        } else {
            llEnhancedReminderFooter.visibility = View.GONE
        }
    }

    private fun showOverlayPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle("Cần cấp quyền hiển thị")
            .setMessage(
                "Để hiện cửa sổ nhắc lịch ngay trên màn hình chính khi mở khóa điện thoại, bạn hãy bật quyền \"Hiển thị trên ứng dụng khác\" cho My Family ở màn hình tiếp theo nhé."
            )
            .setPositiveButton("Mở cài đặt") { _, _ ->
                waitingOverlayPermission = true
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                runCatching { startActivity(intent) }.onFailure {
                    waitingOverlayPermission = false
                    Toast.makeText(
                        this,
                        "Thiết bị này không mở được trang cài đặt quyền hiển thị.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton("Để sau", null)
            .show()
    }

    private fun openCreateEvent(initialDate: SolarDate) {
        val intent = Intent(this, CalendarEventEditorActivity::class.java).apply {
            putExtra(CalendarEventEditorActivity.EXTRA_INITIAL_DAY, initialDate.day)
            putExtra(CalendarEventEditorActivity.EXTRA_INITIAL_MONTH, initialDate.month)
            putExtra(CalendarEventEditorActivity.EXTRA_INITIAL_YEAR, initialDate.year)
        }
        AppNavigator.pushScreen(this, intent)
    }

    private fun openEditEvent(eventId: String) {
        val intent = Intent(this, CalendarEventEditorActivity::class.java).apply {
            putExtra(CalendarEventEditorActivity.EXTRA_EVENT_ID, eventId)
        }
        AppNavigator.pushScreen(this, intent)
    }

    private fun refreshAll() {
        allEvents = db.getAllEvents()
        val countText = "${allEvents.size} sự kiện"
        topBar.badgeText = countText
        tvUpcomingCount.text = countText
        renderCalendarGrid()
        renderSelectedDayDetails()
        renderUpcomingEvents()
    }

    private fun renderCalendarGrid() {
        tvMonthTitle.text = "Tháng $displayedMonth, $displayedYear"

        val firstOfMonth = SolarDate(1, displayedMonth, displayedYear)
        val daysInMonth = VietnameseLunarCalendar.getSolarMonthDays(displayedMonth, displayedYear)
        val lastOfMonth = SolarDate(daysInMonth, displayedMonth, displayedYear)

        val lunarStart = VietnameseLunarCalendar.solarToLunar(firstOfMonth.day, firstOfMonth.month, firstOfMonth.year)
        val lunarEnd = VietnameseLunarCalendar.solarToLunar(lastOfMonth.day, lastOfMonth.month, lastOfMonth.year)
        tvMonthLunarSubtitle.text = if (lunarStart.month == lunarEnd.month && lunarStart.year == lunarEnd.year) {
            "Tháng ${lunarStart.month} năm ${VietnameseLunarCalendar.canChiYear(lunarStart.year)}"
        } else if (lunarStart.year == lunarEnd.year) {
            "Tháng ${lunarStart.month} – ${lunarEnd.month} năm ${VietnameseLunarCalendar.canChiYear(lunarEnd.year)}"
        } else {
            "Tháng ${lunarStart.month}/${VietnameseLunarCalendar.canChiYear(lunarStart.year)} – ${lunarEnd.month}/${VietnameseLunarCalendar.canChiYear(lunarEnd.year)}"
        }

        // Tính offset thứ Hai = 0 ... Chủ Nhật = 6
        val firstJd = VietnameseLunarCalendar.jdFromDate(1, displayedMonth, displayedYear)
        val mondayOffset = ((firstJd % 7) + 7) % 7
        val totalCells = if (mondayOffset + daysInMonth > 35) 42 else 35

        val startSolar = VietnameseLunarCalendar.addDays(firstOfMonth, -mondayOffset)
        val cells = ArrayList<CalendarDayCell>(totalCells)

        for (i in 0 until totalCells) {
            val solar = VietnameseLunarCalendar.addDays(startSolar, i)
            val lunar = VietnameseLunarCalendar.solarToLunar(solar.day, solar.month, solar.year)
            var hasLunar = false
            var hasSolar = false
            for (event in allEvents) {
                if (VietnameseLunarCalendar.doesEventOccurOn(event, solar)) {
                    if (event.calendarType == CalendarType.LUNAR) hasLunar = true else hasSolar = true
                    if (hasLunar && hasSolar) break
                }
            }
            cells.add(
                CalendarDayCell(
                    solar = solar,
                    lunar = lunar,
                    isCurrentMonth = solar.month == displayedMonth && solar.year == displayedYear,
                    isToday = solar == today,
                    isSelected = solar == selectedDate,
                    isSunday = (i % 7) == 6,
                    hasLunarEvent = hasLunar,
                    hasSolarEvent = hasSolar,
                    specialDay = SpecialDays.getForDate(solar, lunar)
                )
            )
        }

        monthAdapter.submit(cells)
    }

    private fun renderSelectedDayDetails() {
        val dayName = VietnameseLunarCalendar.solarDayOfWeekName(
            selectedDate.day,
            selectedDate.month,
            selectedDate.year
        )
        tvSelectedSolar.text = "$dayName, ${selectedDate.formatShort()}"

        val lunar = VietnameseLunarCalendar.solarToLunar(
            selectedDate.day,
            selectedDate.month,
            selectedDate.year
        )
        tvSelectedLunar.text = "Âm lịch: ${lunar.formatWithYear()}"

        val canChiDay = VietnameseLunarCalendar.canChiDay(
            selectedDate.day,
            selectedDate.month,
            selectedDate.year
        )
        val canChiMonth = VietnameseLunarCalendar.canChiMonth(lunar.month, lunar.year)
        tvSelectedCanChi.text = "Ngày $canChiDay • Tháng $canChiMonth"

        val specialDay = SpecialDays.getForDate(selectedDate, lunar)
        val llSpecialBanner = findViewById<View>(R.id.llSpecialDayBanner)
        if (specialDay != null) {
            llSpecialBanner.visibility = View.VISIBLE
            llSpecialBanner.background = DesignSystem.roundedBox(
                context = this,
                fillColor = specialDay.softBgColor,
                strokeColor = specialDay.borderColor,
                strokeWidthDp = 1f,
                cornerRadiusDp = 12f
            )
            findViewById<android.widget.ImageView>(R.id.ivSpecialDayBannerIcon).setImageResource(specialDay.iconRes)
            findViewById<TextView>(R.id.tvSpecialDayBannerTitle).apply {
                text = specialDay.title
                setTextColor(specialDay.accentColor)
            }
        } else {
            llSpecialBanner.visibility = View.GONE
        }

        val dayRows = allEvents
            .filter { VietnameseLunarCalendar.doesEventOccurOn(it, selectedDate) }
            .map { event ->
                val daysUntil = VietnameseLunarCalendar.daysBetween(today, selectedDate)
                CalendarEventRow(
                    event = event,
                    nextOccurrence = selectedDate,
                    daysUntil = if (daysUntil >= 0) daysUntil else null
                )
            }

        if (dayRows.isEmpty()) {
            tvSelectedDayEmpty.visibility = View.VISIBLE
            rvSelectedDayEvents.visibility = View.GONE
        } else {
            tvSelectedDayEmpty.visibility = View.GONE
            rvSelectedDayEvents.visibility = View.VISIBLE
            selectedDayAdapter.submit(dayRows)
        }
    }

    private fun renderUpcomingEvents() {
        val rows = allEvents.map { event ->
            val next = VietnameseLunarCalendar.getNextOccurrence(event, today)
            val daysUntil = next?.let { VietnameseLunarCalendar.daysBetween(today, it) }
            CalendarEventRow(event, next, daysUntil)
        }.sortedWith(
            compareBy<CalendarEventRow> { it.daysUntil == null }
                .thenBy { it.daysUntil ?: Int.MAX_VALUE }
                .thenBy { it.event.title.lowercase() }
        )

        if (rows.isEmpty()) {
            tvUpcomingEmpty.visibility = View.VISIBLE
            rvUpcomingEvents.visibility = View.GONE
        } else {
            tvUpcomingEmpty.visibility = View.GONE
            rvUpcomingEvents.visibility = View.VISIBLE
            upcomingAdapter.submit(rows)
        }
    }
}
