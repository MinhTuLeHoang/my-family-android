package com.minhtu.myfamily.ui.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.minhtu.myfamily.R
import com.minhtu.myfamily.calendar.widget.WidgetThemeMode
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem
import com.minhtu.myfamily.ui.design.DsTopBar

/**
 * Reusable configuration screen for widgets with theme mode (System/Light/Dark),
 * background opacity slider, and direct in-process live View preview.
 */
abstract class BaseSimpleWidgetConfigActivity : AppCompatActivity() {

    protected abstract val prefNamespace: String
    protected abstract val configTitle: String
    protected abstract val defaultStyle: SimpleWidgetStyle
    protected open val previewHeightDp: Int = 152

    protected abstract fun inflatePreviewView(
        parent: ViewGroup,
        appWidgetId: Int,
        style: SimpleWidgetStyle
    ): View

    protected abstract fun onApplyAndRefresh(appWidgetId: Int)

    protected lateinit var activeTheme: AppTheme
    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    private lateinit var flPreviewContainer: FrameLayout
    private lateinit var flWidgetPreviewHost: FrameLayout
    private lateinit var btnThemeSystem: MaterialButton
    private lateinit var btnThemeLight: MaterialButton
    private lateinit var btnThemeDark: MaterialButton
    private lateinit var tvOpacityValue: TextView
    private lateinit var seekOpacity: SeekBar
    private lateinit var btnApplyWidget: MaterialButton

    private var themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM
    private var bgOpacityPercent: Int = 95

    override fun onCreate(savedInstanceState: Bundle?) {
        activeTheme = ThemeManager.applyStyle(this)
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        setContentView(R.layout.activity_simple_widget_config)
        ThemeManager.applyWindowBackground(this, activeTheme)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val current = SimpleWidgetStylePrefs.get(this, prefNamespace, appWidgetId, defaultStyle)
        themeMode = current.themeMode
        bgOpacityPercent = current.bgOpacityPercent

        bindViews()
        setupListeners()
        renderControlsAndPreview()
    }

    private fun bindViews() {
        findViewById<DsTopBar>(R.id.topBar).apply {
            title = configTitle
            onBackClick = { finish() }
            onCloseClick = { finish() }
        }
        flPreviewContainer = findViewById(R.id.flPreviewContainer)
        flWidgetPreviewHost = findViewById(R.id.flWidgetPreviewHost)
        btnThemeSystem = findViewById(R.id.btnThemeSystem)
        btnThemeLight = findViewById(R.id.btnThemeLight)
        btnThemeDark = findViewById(R.id.btnThemeDark)
        tvOpacityValue = findViewById(R.id.tvOpacityValue)
        seekOpacity = findViewById(R.id.seekOpacity)
        btnApplyWidget = findViewById(R.id.btnApplyWidget)

        flWidgetPreviewHost.layoutParams = flWidgetPreviewHost.layoutParams.apply {
            height = DesignSystem.dp(this@BaseSimpleWidgetConfigActivity, previewHeightDp.toFloat())
        }

        flPreviewContainer.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#5C6BC0"),
                Color.parseColor("#C94F7C"),
                Color.parseColor("#F59E7A")
            )
        ).apply {
            cornerRadius = DesignSystem.dp(this@BaseSimpleWidgetConfigActivity, 24f).toFloat()
        }

        tvOpacityValue.setTextColor(activeTheme.primaryColor)
        seekOpacity.progress = bgOpacityPercent
        seekOpacity.progressTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        seekOpacity.thumbTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        btnApplyWidget.backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
    }

    private fun setupListeners() {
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

        seekOpacity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                bgOpacityPercent = progress
                renderControlsAndPreview()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        btnApplyWidget.setOnClickListener {
            val style = SimpleWidgetStyle(themeMode = themeMode, bgOpacityPercent = bgOpacityPercent)
            SimpleWidgetStylePrefs.save(this, prefNamespace, appWidgetId, style)
            onApplyAndRefresh(appWidgetId)
            val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(RESULT_OK, resultIntent)
            finish()
        }
    }

    protected fun renderControlsAndPreview() {
        val style = SimpleWidgetStyle(themeMode = themeMode, bgOpacityPercent = bgOpacityPercent)
        tvOpacityValue.text = "${bgOpacityPercent}%"

        styleChoiceButton(btnThemeSystem, themeMode == WidgetThemeMode.SYSTEM)
        styleChoiceButton(btnThemeLight, themeMode == WidgetThemeMode.LIGHT)
        styleChoiceButton(btnThemeDark, themeMode == WidgetThemeMode.DARK)

        val previewView = inflatePreviewView(flWidgetPreviewHost, appWidgetId, style)
        flWidgetPreviewHost.removeAllViews()
        flWidgetPreviewHost.addView(
            previewView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun styleChoiceButton(btn: MaterialButton, selected: Boolean) {
        if (selected) {
            btn.backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
            btn.strokeColor = ColorStateList.valueOf(activeTheme.primaryColor)
            btn.setTextColor(Color.WHITE)
        } else {
            btn.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            btn.strokeColor = ColorStateList.valueOf(activeTheme.borderColor)
            btn.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
        }
    }
}
