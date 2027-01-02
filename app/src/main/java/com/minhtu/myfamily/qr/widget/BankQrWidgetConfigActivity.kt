package com.minhtu.myfamily.qr.widget

import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.minhtu.myfamily.R
import com.minhtu.myfamily.calendar.widget.WidgetThemeMode
import com.minhtu.myfamily.qr.BankLogoResolver
import com.minhtu.myfamily.qr.BankQrDbHelper
import com.minhtu.myfamily.qr.BankQrPreferences
import com.minhtu.myfamily.qr.QrCodeHelper
import com.minhtu.myfamily.ui.widget.BaseSimpleWidgetConfigActivity
import com.minhtu.myfamily.ui.widget.SimpleWidgetStyle
import com.minhtu.myfamily.ui.widget.SimpleWidgetStylePrefs

class BankQrWidgetConfigActivity : BaseSimpleWidgetConfigActivity() {

    override val prefNamespace: String = BankQrWidgetProvider.STYLE_NAMESPACE
    override val configTitle: String = "Cài đặt tiện ích QR"
    override val previewHeightDp: Int = 154
    override val defaultStyle: SimpleWidgetStyle = SimpleWidgetStyle(
        themeMode = WidgetThemeMode.LIGHT,
        bgOpacityPercent = 97
    )

    private var previewIndex: Int = -1

    override fun inflatePreviewView(
        parent: ViewGroup,
        appWidgetId: Int,
        style: SimpleWidgetStyle
    ): View {
        val ctx = this
        val view = layoutInflater.inflate(R.layout.widget_bank_qr, parent, false)
        val isDark = SimpleWidgetStylePrefs.resolveIsDark(ctx, style.themeMode)
        val bgAlpha = ((style.bgOpacityPercent.coerceIn(0, 100) / 100f) * 255f).toInt()
        val bgColor = if (isDark) Color.parseColor("#1B1920") else Color.WHITE
        val primaryText = if (isDark) Color.parseColor("#F4F2F7") else ContextCompat.getColor(ctx, R.color.text_primary)
        val secondaryText = if (isDark) Color.parseColor("#B9B1C4") else ContextCompat.getColor(ctx, R.color.text_secondary)
        val qrColors = QrCodeHelper.computeThemeQrColors(activeTheme)

        view.findViewById<ImageView>(R.id.ivQrWidgetBg).apply {
            setImageResource(R.drawable.bg_widget_rounded)
            setColorFilter(bgColor)
            imageAlpha = bgAlpha
        }

        val items = BankQrDbHelper.getInstance(ctx).getAll()
        val emptyView = view.findViewById<View>(R.id.llQrWidgetEmpty)
        val contentView = view.findViewById<View>(R.id.llQrWidgetContent)

        if (items.isEmpty()) {
            emptyView.visibility = View.VISIBLE
            contentView.visibility = View.GONE
            view.findViewById<ImageView>(R.id.ivQrWidgetEmptyIcon).setColorFilter(activeTheme.primaryColor)
            view.findViewById<TextView>(R.id.tvQrWidgetEmptyTitle).setTextColor(primaryText)
            view.findViewById<TextView>(R.id.tvQrWidgetEmptyHint).setTextColor(secondaryText)
            return view
        }

        emptyView.visibility = View.GONE
        contentView.visibility = View.VISIBLE

        if (previewIndex !in items.indices) {
            val savedId = BankQrPreferences.getSelectedQrId(ctx, appWidgetId)
            previewIndex = savedId?.let { id -> items.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
                ?: items.indexOfFirst { it.isDefault }.takeIf { it >= 0 }
                ?: 0
        }
        val activeItem = items[previewIndex]

        view.findViewById<ImageView>(R.id.ivQrWidgetActiveLogo).setImageBitmap(
            BankLogoResolver.renderSquareLogoBitmap(
                context = ctx,
                item = activeItem,
                sizePx = 84,
                fallbackColor = activeTheme.primaryColor,
                ringColor = null,
                alpha = 255
            )
        )

        val hasCustomLabel = activeItem.label.isNotBlank()
        view.findViewById<TextView>(R.id.tvQrWidgetBankName).apply {
            text = activeItem.label.ifBlank { activeItem.bankName.ifBlank { "Mã QR" } }
            setTextColor(primaryText)
        }

        val subtitleParts = mutableListOf<String>()
        if (hasCustomLabel && activeItem.bankName.isNotBlank()) subtitleParts.add(activeItem.bankName)
        if (activeItem.accountNumber.isNotBlank()) subtitleParts.add(activeItem.accountNumber)
        view.findViewById<TextView>(R.id.tvQrWidgetAccount).apply {
            text = subtitleParts.joinToString(" • ").ifBlank { activeItem.accountName }
            setTextColor(secondaryText)
        }

        view.findViewById<ImageView>(R.id.ivQrCodeBg).apply {
            setImageResource(R.drawable.bg_widget_item)
            setColorFilter(ColorUtils.setAlphaComponent(qrColors.bgColor, 255))
        }

        val ivQr = view.findViewById<ImageView>(R.id.ivQrWidgetCode)
        runCatching {
            QrCodeHelper.renderQrBitmap(
                payload = activeItem.payload,
                sizePx = 280,
                fgColor = qrColors.fgColor,
                bgColor = qrColors.bgColor,
                marginModules = 2,
                config = Bitmap.Config.RGB_565
            )
        }.onSuccess { ivQr.setImageBitmap(it) }
            .onFailure { ivQr.setImageResource(R.drawable.ic_qr_code) }

        val tvSingleOwner = view.findViewById<TextView>(R.id.tvQrSingleOwner)
        val flSingleHint = view.findViewById<View>(R.id.flQrSingleHint)
        val llMultiControls = view.findViewById<View>(R.id.llQrMultiControls)
        val tvIndex = view.findViewById<TextView>(R.id.tvQrIndex)

        if (items.size > 1) {
            tvSingleOwner.visibility = View.GONE
            flSingleHint.visibility = View.GONE
            llMultiControls.visibility = View.VISIBLE
            tvIndex.visibility = View.VISIBLE

            tvIndex.text = "${previewIndex + 1} / ${items.size}"
            tvIndex.setTextColor(activeTheme.primaryColor)

            view.findViewById<ImageButton>(R.id.btnQrPrev).apply {
                setColorFilter(activeTheme.primaryColor)
                setOnClickListener {
                    previewIndex = if (previewIndex - 1 < 0) items.lastIndex else previewIndex - 1
                    renderControlsAndPreview()
                }
            }
            view.findViewById<ImageButton>(R.id.btnQrNext).apply {
                setColorFilter(activeTheme.primaryColor)
                setOnClickListener {
                    previewIndex = (previewIndex + 1) % items.size
                    renderControlsAndPreview()
                }
            }

            val strip = view.findViewById<LinearLayout>(R.id.llBankLogoStrip)
            strip.removeAllViews()
            items.take(5).forEachIndexed { idx, item ->
                val isSelected = item.id == activeItem.id
                val logoView = layoutInflater.inflate(R.layout.widget_bank_qr_logo, strip, false) as ImageView
                logoView.setImageBitmap(
                    BankLogoResolver.renderSquareLogoBitmap(
                        context = ctx,
                        item = item,
                        sizePx = 76,
                        fallbackColor = activeTheme.primaryColor,
                        ringColor = if (isSelected) activeTheme.primaryColor else null,
                        ringWidthPx = 5f,
                        alpha = if (isSelected) 255 else 190
                    )
                )
                logoView.setOnClickListener {
                    previewIndex = idx
                    renderControlsAndPreview()
                }
                strip.addView(logoView)
            }
        } else {
            llMultiControls.visibility = View.GONE
            tvIndex.visibility = View.GONE
            if (activeItem.accountName.isNotBlank()) {
                tvSingleOwner.visibility = View.VISIBLE
                tvSingleOwner.text = activeItem.accountName
                tvSingleOwner.setTextColor(primaryText)
            } else {
                tvSingleOwner.visibility = View.GONE
            }
            flSingleHint.visibility = View.VISIBLE
            view.findViewById<ImageView>(R.id.ivQrSingleHintBg).apply {
                setImageResource(R.drawable.bg_widget_badge)
                setColorFilter(ColorUtils.setAlphaComponent(activeTheme.primarySoftColor, 255))
            }
            view.findViewById<TextView>(R.id.tvQrSingleHint).setTextColor(activeTheme.primaryColor)
        }

        return view
    }

    override fun onApplyAndRefresh(appWidgetId: Int) {
        BankQrWidgetProvider.updateWidget(
            context = this,
            appWidgetManager = AppWidgetManager.getInstance(this),
            appWidgetId = appWidgetId
        )
    }
}
