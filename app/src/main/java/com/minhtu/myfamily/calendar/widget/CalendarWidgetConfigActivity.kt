package com.minhtu.myfamily.calendar.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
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
        // Lưu tạm settings hiện tại để render RemoteViews trực tiếp mà không làm thay đổi màn hình chính trước khi bấm Lưu
        val previous = CalendarWidgetPrefs.getSettings(this, appWidgetId)
        val previewSettings = CalendarWidgetSettings(
            themeMode = themeMode,
            bgOpacityPercent = bgOpacityPercent,
            markerStyle = markerStyle
        )
        CalendarWidgetPrefs.saveSettings(this, appWidgetId, previewSettings)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 360)
        }
        val remoteViews = CalendarWidgetRenderer.buildRemoteViews(this, appWidgetId, options)
        CalendarWidgetPrefs.saveSettings(this, appWidgetId, previous)

        flWidgetPreviewHost.removeAllViews()
        val applied = remoteViews.apply(this, flWidgetPreviewHost)
        flWidgetPreviewHost.addView(applied)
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
}
