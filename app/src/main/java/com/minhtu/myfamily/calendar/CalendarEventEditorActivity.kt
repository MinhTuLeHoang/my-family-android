package com.minhtu.myfamily.calendar

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem
import com.minhtu.myfamily.ui.navigation.AppNavigator

class CalendarEventEditorActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_EVENT_ID = "extra_event_id"
        const val EXTRA_INITIAL_DAY = "extra_initial_day"
        const val EXTRA_INITIAL_MONTH = "extra_initial_month"
        const val EXTRA_INITIAL_YEAR = "extra_initial_year"

        private val PRESET_REMINDER_DAYS = listOf(
            CalendarEvent.REMINDER_PREVIOUS_SATURDAY,
            CalendarEvent.REMINDER_PREVIOUS_SUNDAY,
            0,
            1,
            3,
            7
        )
    }

    private lateinit var activeTheme: AppTheme
    private lateinit var db: CalendarEventDbHelper

    private lateinit var tvEditorTitle: TextView
    private lateinit var btnDeleteEvent: ImageButton
    private lateinit var etTitle: TextInputEditText
    private lateinit var etNote: TextInputEditText
    private lateinit var btnTypeLunar: MaterialButton
    private lateinit var btnTypeSolar: MaterialButton
    private lateinit var llDatePickerCard: LinearLayout
    private lateinit var tvPickedDate: TextView
    private lateinit var tvConvertedPreview: TextView
    private lateinit var cbLeapMonth: CheckBox
    private lateinit var btnRepeatYearly: MaterialButton
    private lateinit var btnRepeatNone: MaterialButton
    private lateinit var switchReminder: MaterialSwitch
    private lateinit var llReminderOptions: LinearLayout
    private lateinit var chipGroupReminders: ChipGroup
    private lateinit var llReminderTime: LinearLayout
    private lateinit var tvReminderTime: TextView
    private lateinit var btnSaveEvent: MaterialButton

    private var editingEvent: CalendarEvent? = null
    private var selectedCalendarType: CalendarType = CalendarType.LUNAR
    private var selectedRepeatType: RepeatType = RepeatType.YEARLY
    private var selectedDay: Int = 1
    private var selectedMonth: Int = 1
    private var selectedYear: Int = 2026
    private var selectedIsLeapMonth: Boolean = false
    private val selectedReminderDays: MutableSet<Int> = linkedSetOf(3, 0)
    private var reminderHour: Int = 8
    private var reminderMinute: Int = 0

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                this,
                "Bạn chưa cấp quyền thông báo nên ứng dụng sẽ không gửi được nhắc nhở.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        activeTheme = ThemeManager.applyStyle(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar_event_editor)
        ThemeManager.applyWindowBackground(this, activeTheme)
        AppNavigator.registerBackHandler(this)

        db = CalendarEventDbHelper.getInstance(this)
        bindViews()
        DesignSystem.styleAllTextInputs(findViewById(R.id.llEditorContent), activeTheme)
        applyStaticStyles()
        loadInitialState()
        setupListeners()
        renderState()
    }

    private fun bindViews() {
        tvEditorTitle = findViewById(R.id.tvEditorTitle)
        btnDeleteEvent = findViewById(R.id.btnDeleteEvent)
        etTitle = findViewById(R.id.etTitle)
        etNote = findViewById(R.id.etNote)
        btnTypeLunar = findViewById(R.id.btnTypeLunar)
        btnTypeSolar = findViewById(R.id.btnTypeSolar)
        llDatePickerCard = findViewById(R.id.llDatePickerCard)
        tvPickedDate = findViewById(R.id.tvPickedDate)
        tvConvertedPreview = findViewById(R.id.tvConvertedPreview)
        cbLeapMonth = findViewById(R.id.cbLeapMonth)
        btnRepeatYearly = findViewById(R.id.btnRepeatYearly)
        btnRepeatNone = findViewById(R.id.btnRepeatNone)
        switchReminder = findViewById(R.id.switchReminder)
        llReminderOptions = findViewById(R.id.llReminderOptions)
        chipGroupReminders = findViewById(R.id.chipGroupReminders)
        llReminderTime = findViewById(R.id.llReminderTime)
        tvReminderTime = findViewById(R.id.tvReminderTime)
        btnSaveEvent = findViewById(R.id.btnSaveEvent)
    }

    private fun applyStaticStyles() {
        val softBorder = androidx.core.graphics.ColorUtils.setAlphaComponent(activeTheme.primaryColor, 72)
        llDatePickerCard.background = DesignSystem.roundedBox(
            context = this,
            fillColor = activeTheme.primarySoftColor,
            strokeColor = softBorder,
            strokeWidthDp = 1f,
            cornerRadiusDp = 16f
        )
        findViewById<android.view.View>(R.id.flDateIconBadge).background = DesignSystem.roundedBox(
            context = this,
            fillColor = activeTheme.primaryColor,
            cornerRadiusDp = 12f
        )
        findViewById<android.widget.ImageView>(R.id.ivDateChevron).imageTintList =
            ColorStateList.valueOf(activeTheme.primaryColor)
        tvConvertedPreview.setTextColor(activeTheme.primaryColor)

        DesignSystem.applyNestedCard(llReminderTime, activeTheme)
        tvReminderTime.setTextColor(activeTheme.primaryColor)
        btnSaveEvent.backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
    }

    private fun loadInitialState() {
        val eventId = intent.getStringExtra(EXTRA_EVENT_ID)
        if (!eventId.isNullOrBlank()) {
            val existing = db.getEventById(eventId)
            if (existing != null) {
                editingEvent = existing
                tvEditorTitle.text = "Sửa sự kiện"
                btnDeleteEvent.visibility = View.VISIBLE
                etTitle.setText(existing.title)
                etNote.setText(existing.note)
                selectedCalendarType = existing.calendarType
                selectedRepeatType = existing.repeatType
                selectedDay = existing.day
                selectedMonth = existing.month
                selectedYear = existing.year
                selectedIsLeapMonth = existing.isLeapMonth
                switchReminder.isChecked = existing.reminderEnabled
                selectedReminderDays.clear()
                selectedReminderDays.addAll(existing.reminderDaysBefore)
                reminderHour = existing.reminderHour
                reminderMinute = existing.reminderMinute
                return
            }
        }

        val today = EventReminderScheduler.todaySolarDate()
        val initDay = intent.getIntExtra(EXTRA_INITIAL_DAY, today.day)
        val initMonth = intent.getIntExtra(EXTRA_INITIAL_MONTH, today.month)
        val initYear = intent.getIntExtra(EXTRA_INITIAL_YEAR, today.year)
        val initialLunar = VietnameseLunarCalendar.solarToLunar(initDay, initMonth, initYear)

        selectedCalendarType = CalendarType.LUNAR
        selectedRepeatType = RepeatType.YEARLY
        selectedDay = initialLunar.day
        selectedMonth = initialLunar.month
        selectedYear = initialLunar.year
        selectedIsLeapMonth = initialLunar.isLeapMonth
        switchReminder.isChecked = true
        selectedReminderDays.clear()
        selectedReminderDays.addAll(listOf(3, 0))
        reminderHour = 8
        reminderMinute = 0
    }

    private fun setupListeners() {
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            AppNavigator.finishBack(this)
        }
        findViewById<ImageButton>(R.id.btnClose).setOnClickListener {
            AppNavigator.closeLayerToHome(this)
        }

        btnDeleteEvent.setOnClickListener {
            val current = editingEvent ?: return@setOnClickListener
            AlertDialog.Builder(this)
                .setTitle("Xóa sự kiện?")
                .setMessage("Bạn có chắc muốn xóa sự kiện \"${current.title}\" không?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa") { _, _ ->
                    EventReminderScheduler.cancelForEvent(this, current.id)
                    db.deleteEvent(current.id)
                    com.minhtu.myfamily.calendar.widget.CalendarWidgetProvider.refreshAll(this)
                    Toast.makeText(this, "Đã xóa sự kiện", Toast.LENGTH_SHORT).show()
                    AppNavigator.finishBack(this)
                }
                .show()
        }

        btnTypeLunar.setOnClickListener {
            if (selectedCalendarType != CalendarType.LUNAR) {
                val lunar = VietnameseLunarCalendar.solarToLunar(selectedDay, selectedMonth, selectedYear)
                selectedCalendarType = CalendarType.LUNAR
                selectedDay = lunar.day
                selectedMonth = lunar.month
                selectedYear = lunar.year
                selectedIsLeapMonth = lunar.isLeapMonth
                renderState()
            }
        }

        btnTypeSolar.setOnClickListener {
            if (selectedCalendarType != CalendarType.SOLAR) {
                val solar = VietnameseLunarCalendar.lunarToSolarSafe(
                    selectedDay,
                    selectedMonth,
                    selectedYear,
                    selectedIsLeapMonth
                )
                selectedCalendarType = CalendarType.SOLAR
                selectedDay = solar.day
                selectedMonth = solar.month
                selectedYear = solar.year
                selectedIsLeapMonth = false
                renderState()
            }
        }

        cbLeapMonth.setOnCheckedChangeListener { _, isChecked ->
            selectedIsLeapMonth = isChecked
            renderDatePreview()
        }

        btnRepeatYearly.setOnClickListener {
            selectedRepeatType = RepeatType.YEARLY
            renderToggleButtons()
            renderDatePreview()
        }

        btnRepeatNone.setOnClickListener {
            selectedRepeatType = RepeatType.NONE
            renderToggleButtons()
            renderDatePreview()
        }

        llDatePickerCard.setOnClickListener {
            showDatePickerDialog()
        }

        switchReminder.setOnCheckedChangeListener { _, isChecked ->
            llReminderOptions.visibility = if (isChecked) View.VISIBLE else View.GONE
            if (isChecked) {
                maybeRequestNotificationPermission()
            }
        }

        llReminderTime.setOnClickListener {
            TimePickerDialog(
                this,
                { _, hourOfDay, minute ->
                    reminderHour = hourOfDay
                    reminderMinute = minute
                    tvReminderTime.text = "%02d:%02d".format(reminderHour, reminderMinute)
                },
                reminderHour,
                reminderMinute,
                true
            ).show()
        }

        btnSaveEvent.setOnClickListener {
            saveEvent()
        }
    }

    private fun renderState() {
        renderToggleButtons()
        cbLeapMonth.visibility = if (selectedCalendarType == CalendarType.LUNAR) View.VISIBLE else View.GONE
        cbLeapMonth.isChecked = selectedIsLeapMonth
        renderDatePreview()
        llReminderOptions.visibility = if (switchReminder.isChecked) View.VISIBLE else View.GONE
        tvReminderTime.text = "%02d:%02d".format(reminderHour, reminderMinute)
        renderReminderChips()
    }

    private fun renderToggleButtons() {
        styleSelectableButton(btnTypeLunar, selectedCalendarType == CalendarType.LUNAR)
        styleSelectableButton(btnTypeSolar, selectedCalendarType == CalendarType.SOLAR)
        styleSelectableButton(btnRepeatYearly, selectedRepeatType == RepeatType.YEARLY)
        styleSelectableButton(btnRepeatNone, selectedRepeatType == RepeatType.NONE)
    }

    private fun styleSelectableButton(button: MaterialButton, selected: Boolean) {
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

    private fun renderDatePreview() {
        val leapText = if (selectedCalendarType == CalendarType.LUNAR && selectedIsLeapMonth) " nhuận" else ""
        if (selectedCalendarType == CalendarType.LUNAR) {
            tvPickedDate.text = if (selectedRepeatType == RepeatType.YEARLY) {
                "Ngày $selectedDay tháng $selectedMonth$leapText âm lịch"
            } else {
                "Ngày $selectedDay tháng $selectedMonth$leapText năm $selectedYear (âm lịch)"
            }
        } else {
            tvPickedDate.text = if (selectedRepeatType == RepeatType.YEARLY) {
                "Ngày $selectedDay tháng $selectedMonth dương lịch"
            } else {
                "Ngày $selectedDay tháng $selectedMonth năm $selectedYear (dương lịch)"
            }
        }

        val draft = CalendarEvent(
            title = "",
            calendarType = selectedCalendarType,
            day = selectedDay,
            month = selectedMonth,
            year = selectedYear,
            isLeapMonth = selectedIsLeapMonth,
            repeatType = selectedRepeatType
        )
        val today = EventReminderScheduler.todaySolarDate()
        val next = VietnameseLunarCalendar.getNextOccurrence(draft, today)
        if (next != null) {
            val lunarOfNext = VietnameseLunarCalendar.solarToLunar(next.day, next.month, next.year)
            val daysUntil = VietnameseLunarCalendar.daysBetween(today, next)
            val countdownText = when (daysUntil) {
                0 -> "hôm nay"
                1 -> "ngày mai"
                else -> "còn $daysUntil ngày"
            }
            tvConvertedPreview.text = if (selectedCalendarType == CalendarType.LUNAR) {
                "Dương lịch lần tới: ${next.formatShort()} ($countdownText)"
            } else {
                "Âm lịch tương ứng: ${lunarOfNext.formatShort()} ($countdownText)"
            }
        } else {
            tvConvertedPreview.text = "Ngày đã chọn nằm trong quá khứ"
        }
    }

    private fun renderReminderChips() {
        chipGroupReminders.removeAllViews()
        val allOptions = CalendarEvent.sortReminderRules(PRESET_REMINDER_DAYS + selectedReminderDays)
        allOptions.forEach { ruleCode ->
            val label = CalendarEvent.formatReminderRuleChipLabel(ruleCode)
            val chip = DesignSystem.createTagChip(
                context = this,
                label = label,
                theme = activeTheme,
                isChecked = selectedReminderDays.contains(ruleCode)
            ) { checked ->
                if (checked) {
                    selectedReminderDays.add(ruleCode)
                } else {
                    selectedReminderDays.remove(ruleCode)
                }
            }
            chipGroupReminders.addView(chip)
        }

        val addCustomChip = DesignSystem.createTagChip(
            context = this,
            label = "+ Tùy chỉnh",
            theme = activeTheme,
            isChecked = false
        ) { _ ->
            renderReminderChips()
            showCustomReminderDaysDialog()
        }
        chipGroupReminders.addView(addCustomChip)
    }

    private fun showCustomReminderDaysDialog() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "Ví dụ: 2, 5, 10, 14"
            setPadding(48, 32, 48, 24)
        }
        AlertDialog.Builder(this)
            .setTitle("Nhắc trước bao nhiêu ngày?")
            .setView(input)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Thêm") { _, _ ->
                val days = input.text?.toString()?.trim()?.toIntOrNull()
                if (days == null || days < 0 || days > 365) {
                    Toast.makeText(this, "Vui lòng nhập số ngày từ 0 đến 365", Toast.LENGTH_SHORT).show()
                } else {
                    selectedReminderDays.add(days)
                    renderReminderChips()
                }
            }
            .show()
    }

    private fun showDatePickerDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 16)
        }

        val maxDay = if (selectedCalendarType == CalendarType.LUNAR) 30 else 31
        val npDay = NumberPicker(this).apply {
            minValue = 1
            maxValue = maxDay
            value = selectedDay.coerceIn(1, maxDay)
            wrapSelectorWheel = true
        }
        val npMonth = NumberPicker(this).apply {
            minValue = 1
            maxValue = 12
            value = selectedMonth.coerceIn(1, 12)
            wrapSelectorWheel = true
            displayedValues = Array(12) { idx -> "Th.${idx + 1}" }
        }
        val npYear = NumberPicker(this).apply {
            minValue = 1900
            maxValue = 2100
            value = selectedYear.coerceIn(1900, 2100)
            wrapSelectorWheel = false
        }

        fun updateMaxDay() {
            val newMax = if (selectedCalendarType == CalendarType.LUNAR) {
                if (selectedRepeatType == RepeatType.YEARLY) 30
                else VietnameseLunarCalendar.getLunarMonthDays(npYear.value, npMonth.value, selectedIsLeapMonth)
            } else {
                if (selectedRepeatType == RepeatType.YEARLY && npMonth.value == 2) 29
                else VietnameseLunarCalendar.getSolarMonthDays(npMonth.value, npYear.value)
            }
            npDay.maxValue = newMax
            if (npDay.value > newMax) npDay.value = newMax
        }

        npMonth.setOnValueChangedListener { _, _, _ -> updateMaxDay() }
        npYear.setOnValueChangedListener { _, _, _ -> updateMaxDay() }

        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = 8
            marginEnd = 8
        }
        container.addView(npDay, lp)
        container.addView(npMonth, lp)
        if (selectedRepeatType == RepeatType.NONE) {
            container.addView(npYear, lp)
        }
        updateMaxDay()

        val title = if (selectedCalendarType == CalendarType.LUNAR) {
            "Chọn ngày âm lịch"
        } else {
            "Chọn ngày dương lịch"
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(container)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xong") { _, _ ->
                selectedDay = npDay.value
                selectedMonth = npMonth.value
                if (selectedRepeatType == RepeatType.NONE) {
                    selectedYear = npYear.value
                }
                renderDatePreview()
            }
            .show()
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun saveEvent() {
        val title = etTitle.text?.toString()?.trim().orEmpty()
        if (title.isEmpty()) {
            etTitle.error = "Vui lòng nhập tên sự kiện"
            etTitle.requestFocus()
            return
        }

        val reminderEnabled = switchReminder.isChecked
        val reminderDays = if (reminderEnabled) {
            CalendarEvent.sortReminderRules(selectedReminderDays.toList())
        } else {
            emptyList()
        }

        if (reminderEnabled && reminderDays.isEmpty()) {
            Toast.makeText(
                this,
                "Vui lòng chọn ít nhất một thời điểm nhắc hoặc tắt nhắc nhở",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (reminderEnabled) {
            maybeRequestNotificationPermission()
        }

        val event = (editingEvent ?: CalendarEvent(
            title = title,
            day = selectedDay,
            month = selectedMonth,
            year = selectedYear
        )).copy(
            title = title,
            note = etNote.text?.toString()?.trim().orEmpty(),
            calendarType = selectedCalendarType,
            day = selectedDay,
            month = selectedMonth,
            year = selectedYear,
            isLeapMonth = selectedCalendarType == CalendarType.LUNAR && selectedIsLeapMonth,
            repeatType = selectedRepeatType,
            reminderEnabled = reminderEnabled,
            reminderDaysBefore = reminderDays,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            updatedAt = System.currentTimeMillis()
        )

        db.upsertEvent(event)
        EventReminderScheduler.scheduleForEvent(this, event)
        com.minhtu.myfamily.calendar.widget.CalendarWidgetProvider.refreshAll(this)

        Toast.makeText(this, "Đã lưu sự kiện", Toast.LENGTH_SHORT).show()
        AppNavigator.finishBack(this)
    }
}
