package com.minhtu.myfamily.qr.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.minhtu.myfamily.R
import com.minhtu.myfamily.qr.BankLogoResolver
import com.minhtu.myfamily.qr.BankQrDbHelper
import com.minhtu.myfamily.qr.BankQrItem
import com.minhtu.myfamily.qr.BankQrPopupActivity
import com.minhtu.myfamily.qr.BankQrPreferences
import com.minhtu.myfamily.qr.QrCodeHelper
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.widget.SimpleWidgetStylePrefs

/**
 * Provides swipeable vertical StackView cards for the 4x2 Bank QR widget.
 * Horizontal swipe is reserved by Android launchers for home-screen paging, so
 * StackView delivers real touch-driven vertical swipe directly inside the widget.
 */
class BankQrStackWidgetService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        return BankQrStackViewsFactory(applicationContext, appWidgetId)
    }
}

private class BankQrStackViewsFactory(
    private val context: Context,
    private val appWidgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    private var rotatedItems: List<Pair<Int, BankQrItem>> = emptyList()
    private var totalCount: Int = 0

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val items = BankQrDbHelper.getInstance(context).getAll()
        totalCount = items.size
        if (items.isEmpty()) {
            rotatedItems = emptyList()
            return
        }
        val savedId = BankQrPreferences.getSelectedQrId(context, appWidgetId)
        val startIdx = when {
            savedId != null -> items.indexOfFirst { it.id == savedId }.takeIf { it >= 0 }
            else -> null
        } ?: items.indexOfFirst { it.isDefault }.takeIf { it >= 0 } ?: 0

        rotatedItems = List(items.size) { offset ->
            val origIdx = (startIdx + offset) % items.size
            origIdx to items[origIdx]
        }
    }

    override fun onDestroy() {
        rotatedItems = emptyList()
    }

    override fun getCount(): Int = rotatedItems.size

    override fun getViewAt(position: Int): RemoteViews? {
        if (position !in rotatedItems.indices) return null
        val (origIdx, item) = rotatedItems[position]

        val theme = ThemeManager.getActiveTheme(context)
        val style = SimpleWidgetStylePrefs.get(
            context = context,
            namespace = BankQrWidgetProvider.STYLE_NAMESPACE,
            appWidgetId = appWidgetId,
            defaultStyle = BankQrWidgetProvider.DEFAULT_STYLE
        )
        val isDark = SimpleWidgetStylePrefs.resolveIsDark(context, style.themeMode)
        val bgAlpha = ((style.bgOpacityPercent.coerceIn(0, 100) / 100f) * 255f).toInt()
        val bgColor = if (isDark) Color.parseColor("#211E28") else Color.WHITE
        val primaryText = if (isDark) Color.parseColor("#F4F2F7") else ContextCompat.getColor(context, R.color.text_primary)
        val secondaryText = if (isDark) Color.parseColor("#B9B1C4") else ContextCompat.getColor(context, R.color.text_secondary)
        val qrColors = QrCodeHelper.computeThemeQrColors(theme)

        val views = RemoteViews(context.packageName, R.layout.widget_bank_qr_stack_item)
        views.setImageViewResource(R.id.ivStackItemBg, R.drawable.bg_widget_rounded)
        views.setInt(R.id.ivStackItemBg, "setColorFilter", bgColor)
        views.setInt(R.id.ivStackItemBg, "setImageAlpha", bgAlpha)

        val logoBmp = BankLogoResolver.renderSquareLogoBitmap(
            context = context,
            item = item,
            sizePx = 80,
            fallbackColor = theme.primaryColor,
            ringColor = null,
            alpha = 255
        )
        views.setImageViewBitmap(R.id.ivStackLogo, logoBmp)

        val hasCustomLabel = item.label.isNotBlank()
        val displayTitle = item.label.ifBlank { item.bankName.ifBlank { "Mã QR" } }
        views.setTextViewText(R.id.tvStackTitle, displayTitle)
        views.setTextColor(R.id.tvStackTitle, primaryText)

        val subParts = mutableListOf<String>()
        if (hasCustomLabel && item.bankName.isNotBlank()) subParts.add(item.bankName)
        if (item.accountNumber.isNotBlank()) subParts.add(item.accountNumber)
        views.setTextViewText(R.id.tvStackSubtitle, subParts.joinToString(" • ").ifBlank { item.accountName })
        views.setTextColor(R.id.tvStackSubtitle, secondaryText)

        if (item.accountName.isNotBlank() && subParts.isNotEmpty()) {
            views.setViewVisibility(R.id.tvStackOwner, View.VISIBLE)
            views.setTextViewText(R.id.tvStackOwner, item.accountName)
            views.setTextColor(R.id.tvStackOwner, primaryText)
        } else {
            views.setViewVisibility(R.id.tvStackOwner, View.GONE)
        }

        views.setTextViewText(R.id.tvStackHint, "${origIdx + 1}/$totalCount • Vuốt lên/xuống để đổi")
        views.setTextColor(R.id.tvStackHint, theme.primaryColor)

        views.setImageViewResource(R.id.ivStackQrBg, R.drawable.bg_widget_item)
        views.setInt(R.id.ivStackQrBg, "setColorFilter", ColorUtils.setAlphaComponent(qrColors.bgColor, 255))

        runCatching {
            QrCodeHelper.renderQrBitmap(
                payload = item.payload,
                sizePx = 240,
                fgColor = qrColors.fgColor,
                bgColor = qrColors.bgColor,
                marginModules = 2,
                config = Bitmap.Config.RGB_565
            )
        }.onSuccess { bmp ->
            views.setImageViewBitmap(R.id.ivStackQrCode, bmp)
        }.onFailure {
            views.setImageViewResource(R.id.ivStackQrCode, R.drawable.ic_qr_code)
        }

        val fillInIntent = Intent().apply {
            putExtra(BankQrPopupActivity.EXTRA_QR_ID, item.id)
        }
        views.setOnClickFillInIntent(R.id.flStackItemRoot, fillInIntent)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        val item = rotatedItems.getOrNull(position)?.second ?: return position.toLong()
        return item.id.hashCode().toLong()
    }

    override fun hasStableIds(): Boolean = true
}
