package com.minhtu.myfamily.ui.design

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager

/**
 * Reusable modern pill-style segmented toggle control synced with the active app theme.
 * Replaces bulky MaterialButtonToggleGroup with a clean, cohesive switch.
 */
class DsSegmentedToggle @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private var theme: AppTheme = ThemeManager.getActiveTheme(context)
    private var labels: List<String> = emptyList()
    private val segmentViews = mutableListOf<TextView>()

    var selectedIndex: Int = 0
        private set

    var onOptionSelected: ((Int) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val pad = DesignSystem.dp(context, 3f)
        setPadding(pad, pad, pad, pad)
        applyTrackBackground()
    }

    fun applyTheme(appTheme: AppTheme) {
        theme = appTheme
        applyTrackBackground()
        updateSegmentStyles()
    }

    fun setOptions(options: List<String>, initialIndex: Int = 0) {
        labels = options
        selectedIndex = initialIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
        removeAllViews()
        segmentViews.clear()

        val hPad = DesignSystem.dp(context, 12f)
        val vPad = DesignSystem.dp(context, 4f)
        val segMinHeight = DesignSystem.dp(context, 32f)
        val useScroll = DesignSystem.isLargeFont(context)

        val hostRow: LinearLayout = if (useScroll) {
            LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            }.also { row ->
                val scroll = android.widget.HorizontalScrollView(context).apply {
                    isHorizontalScrollBarEnabled = false
                    isFillViewport = true
                    layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                    addView(row)
                }
                addView(scroll)
            }
        } else {
            this
        }

        options.forEachIndexed { index, label ->
            val tv = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 1
                minHeight = segMinHeight
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(hPad, vPad, hPad, vPad)
                layoutParams = if (useScroll) {
                    LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
                } else {
                    LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                        weight = 1f
                    }
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (selectedIndex != index) {
                        setSelectedIndex(index, notify = true)
                    }
                }
            }
            segmentViews.add(tv)
            hostRow.addView(tv)
        }
        updateSegmentStyles()
    }

    fun setSelectedIndex(index: Int, notify: Boolean = false) {
        if (labels.isEmpty()) return
        val clamped = index.coerceIn(0, labels.lastIndex)
        val changed = clamped != selectedIndex
        selectedIndex = clamped
        updateSegmentStyles()
        if (notify && changed) {
            onOptionSelected?.invoke(clamped)
        }
    }

    private fun applyTrackBackground() {
        background = DesignSystem.roundedBox(
            context = context,
            fillColor = theme.primarySoftColor,
            strokeColor = theme.borderColor,
            strokeWidthDp = 1f,
            cornerRadiusDp = 12f
        )
    }

    private fun updateSegmentStyles() {
        val secondaryText = ContextCompat.getColor(context, R.color.text_secondary)
        segmentViews.forEachIndexed { index, tv ->
            val active = (index == selectedIndex)
            if (active) {
                tv.background = DesignSystem.roundedBox(
                    context = context,
                    fillColor = theme.primaryColor,
                    cornerRadiusDp = 9f
                )
                tv.setTextColor(Color.WHITE)
                tv.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            } else {
                tv.background = null
                tv.setTextColor(secondaryText)
                tv.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
        }
    }
}
