package com.minhtu.myfamily.ui.design

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.navigation.AppNavigator

/**
 * Shared canonical navigation top bar for every child screen.
 * Enforces uniform height (60dp), padding (8dp), title typography (20sp bold),
 * subtitle (12sp), theme-synced count badge, optional delete action, back arrow,
 * and close (X) button (always shown by default).
 *
 * Automatically wires back -> [AppNavigator.finishBack] and close -> [AppNavigator.closeLayerToHome]
 * unless overridden via [onBackClick] / [onCloseClick].
 */
class DsTopBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val btnBack: ImageButton
    private val tvTitle: TextView
    private val tvSubtitle: TextView
    private val tvBadge: TextView
    private val btnDelete: ImageButton
    private val btnClose: ImageButton

    private var theme: AppTheme = ThemeManager.getActiveTheme(context)

    var onBackClick: (() -> Unit)? = null
    var onCloseClick: (() -> Unit)? = null
    var onDeleteClick: (() -> Unit)? = null

    var title: CharSequence?
        get() = tvTitle.text
        set(value) {
            tvTitle.text = value
        }

    var subtitle: CharSequence?
        get() = tvSubtitle.text
        set(value) {
            tvSubtitle.text = value
            tvSubtitle.visibility = if (value.isNullOrBlank()) View.GONE else View.VISIBLE
        }

    var badgeText: CharSequence?
        get() = tvBadge.text
        set(value) {
            tvBadge.text = value
            val shouldShow = !value.isNullOrBlank() && !DesignSystem.isLargeFont(context)
            tvBadge.visibility = if (shouldShow) View.VISIBLE else View.GONE
        }

    var showBack: Boolean
        get() = btnBack.visibility == View.VISIBLE
        set(value) {
            btnBack.visibility = if (value) View.VISIBLE else View.GONE
        }

    var showClose: Boolean
        get() = btnClose.visibility == View.VISIBLE
        set(value) {
            btnClose.visibility = if (value) View.VISIBLE else View.GONE
        }

    var showDelete: Boolean
        get() = btnDelete.visibility == View.VISIBLE
        set(value) {
            btnDelete.visibility = if (value) View.VISIBLE else View.GONE
        }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val padH = DesignSystem.dp(context, 8f)
        setPaddingRelative(padH, 0, padH, 0)
        minimumHeight = DesignSystem.dp(context, 60f)

        LayoutInflater.from(context).inflate(R.layout.view_ds_top_bar, this, true)

        btnBack = findViewById(R.id.btnBack)
        tvTitle = findViewById(R.id.tvTopBarTitle)
        tvSubtitle = findViewById(R.id.tvTopBarSubtitle)
        tvBadge = findViewById(R.id.tvTopBarBadge)
        btnDelete = findViewById(R.id.btnTopBarDelete)
        btnClose = findViewById(R.id.btnClose)

        if (attrs != null) {
            val ta = context.obtainStyledAttributes(attrs, R.styleable.DsTopBar, defStyleAttr, 0)
            try {
                title = ta.getString(R.styleable.DsTopBar_title)
                subtitle = ta.getString(R.styleable.DsTopBar_subtitle)
                badgeText = ta.getString(R.styleable.DsTopBar_badgeText)
                showBack = ta.getBoolean(R.styleable.DsTopBar_showBack, true)
                showClose = ta.getBoolean(R.styleable.DsTopBar_showClose, true)
                ta.getString(R.styleable.DsTopBar_deleteContentDescription)?.let { desc ->
                    btnDelete.contentDescription = desc
                }
            } finally {
                ta.recycle()
            }
        }

        btnBack.setOnClickListener {
            val custom = onBackClick
            if (custom != null) {
                custom.invoke()
            } else {
                findActivity()?.let { AppNavigator.finishBack(it) }
            }
        }

        btnClose.setOnClickListener {
            val custom = onCloseClick
            if (custom != null) {
                custom.invoke()
            } else {
                findActivity()?.let { AppNavigator.closeLayerToHome(it) }
            }
        }

        btnDelete.setOnClickListener {
            onDeleteClick?.invoke()
        }

        applyTheme(theme)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val canonicalHeight = DesignSystem.dp(context, 60f)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (measuredHeight < canonicalHeight) {
            super.onMeasure(
                widthMeasureSpec,
                MeasureSpec.makeMeasureSpec(canonicalHeight, MeasureSpec.EXACTLY)
            )
        }
    }

    fun applyTheme(appTheme: AppTheme = ThemeManager.getActiveTheme(context)) {
        theme = appTheme
        tvBadge.backgroundTintList = ColorStateList.valueOf(appTheme.primarySoftColor)
        tvBadge.setTextColor(appTheme.primaryColor)
    }

    private fun findActivity(): Activity? {
        var ctx: Context? = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }
}
