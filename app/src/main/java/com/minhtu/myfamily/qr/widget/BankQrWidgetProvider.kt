package com.minhtu.myfamily.qr.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.minhtu.myfamily.R
import com.minhtu.myfamily.qr.BankLogoResolver
import com.minhtu.myfamily.qr.BankQrDbHelper
import com.minhtu.myfamily.qr.BankQrItem
import com.minhtu.myfamily.qr.BankQrListActivity
import com.minhtu.myfamily.qr.BankQrPopupActivity
import com.minhtu.myfamily.qr.BankQrPreferences
import com.minhtu.myfamily.qr.QrCodeHelper
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.widget.SimpleWidgetStyle
import com.minhtu.myfamily.ui.widget.SimpleWidgetStylePrefs

class BankQrWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id ->
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            BankQrPreferences.clearWidget(context, id)
            SimpleWidgetStylePrefs.delete(context, STYLE_NAMESPACE, id)
        }
        super.onDeleted(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val items = BankQrDbHelper.getInstance(context).getAll()
        if (items.isEmpty()) return

        when (intent.action) {
            ACTION_PREV_QR -> {
                val currentIdx = resolveCurrentIndex(context, appWidgetId, items)
                val nextIdx = if (currentIdx - 1 < 0) items.lastIndex else currentIdx - 1
                BankQrPreferences.setSelectedQrId(context, appWidgetId, items[nextIdx].id)
                updateWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
            }
            ACTION_NEXT_QR -> {
                val currentIdx = resolveCurrentIndex(context, appWidgetId, items)
                val nextIdx = (currentIdx + 1) % items.size
                BankQrPreferences.setSelectedQrId(context, appWidgetId, items[nextIdx].id)
                updateWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
            }
            ACTION_SELECT_QR -> {
                val qrId = intent.getStringExtra(EXTRA_QR_ID) ?: return
                if (items.any { it.id == qrId }) {
                    BankQrPreferences.setSelectedQrId(context, appWidgetId, qrId)
                    updateWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
                }
            }
        }
    }

    enum class QrWidgetLayoutMode {
        TINY_1X1,
        COMPACT_4X1,
        REGULAR
    }

    companion object {
        const val STYLE_NAMESPACE = "bank_qr_widget"
        const val ACTION_PREV_QR = "com.minhtu.myfamily.qr.ACTION_PREV_QR"
        const val ACTION_NEXT_QR = "com.minhtu.myfamily.qr.ACTION_NEXT_QR"
        const val ACTION_SELECT_QR = "com.minhtu.myfamily.qr.ACTION_SELECT_QR"
        const val EXTRA_QR_ID = "extra_qr_id"

        private const val MAX_LOGO_BADGES = 5
        private const val DEFAULT_WIDTH_DP = 320
        private const val DEFAULT_HEIGHT_DP = 80
        private const val TINY_MAX_WIDTH_DP = 230
        private const val COMPACT_MAX_HEIGHT_DP = 110

        private val DEFAULT_STYLE = SimpleWidgetStyle(
            themeMode = com.minhtu.myfamily.calendar.widget.WidgetThemeMode.LIGHT,
            bgOpacityPercent = 97
        )

        fun resolveLayoutMode(widthDp: Int, heightDp: Int): QrWidgetLayoutMode {
            return when {
                widthDp < TINY_MAX_WIDTH_DP -> QrWidgetLayoutMode.TINY_1X1
                heightDp < COMPACT_MAX_HEIGHT_DP -> QrWidgetLayoutMode.COMPACT_4X1
                else -> QrWidgetLayoutMode.REGULAR
            }
        }

        fun resolveLayoutMode(options: Bundle?): QrWidgetLayoutMode {
            val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                ?.takeIf { it > 0 } ?: DEFAULT_WIDTH_DP
            val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
                ?.takeIf { it > 0 }
                ?: options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
                    ?.takeIf { it > 0 }
                ?: DEFAULT_HEIGHT_DP
            return resolveLayoutMode(widthDp, heightDp)
        }

        fun selectVisibleWindowIndices(totalSize: Int, currentIdx: Int, maxCount: Int): List<Int> {
            if (totalSize <= 0 || maxCount <= 0) return emptyList()
            if (totalSize <= maxCount) return (0 until totalSize).toList()
            val safeIdx = currentIdx.coerceIn(0, totalSize - 1)
            val half = maxCount / 2
            val start = (safeIdx - half).coerceIn(0, totalSize - maxCount)
            return (start until start + maxCount).toList()
        }

        fun refreshAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, BankQrWidgetProvider::class.java)
            )
            ids.forEach { id ->
                updateWidget(appContext, manager, id)
            }
        }

        /**
         * Clears per-widget overrides and refreshes all placed widgets so they
         * immediately jump to the newly chosen default QR.
         */
        fun resetToDefaultAndRefreshAll(context: Context) {
            BankQrPreferences.clearAllWidgets(context.applicationContext)
            refreshAll(context)
        }

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            options: Bundle? = null
        ) {
            val resolvedOptions = options ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            val views = buildRemoteViews(context, appWidgetId, options = resolvedOptions)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun resolveCurrentIndex(
            context: Context,
            appWidgetId: Int,
            items: List<BankQrItem>
        ): Int {
            val savedId = BankQrPreferences.getSelectedQrId(context, appWidgetId)
            if (savedId != null) {
                val savedIdx = items.indexOfFirst { it.id == savedId }
                if (savedIdx >= 0) return savedIdx
            }
            val defaultIdx = items.indexOfFirst { it.isDefault }
            return if (defaultIdx >= 0) defaultIdx else 0
        }

        fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            styleOverride: SimpleWidgetStyle? = null,
            options: Bundle? = null
        ): RemoteViews {
            val mode = resolveLayoutMode(options)
            val layoutRes = when (mode) {
                QrWidgetLayoutMode.TINY_1X1 -> R.layout.widget_bank_qr_1x1
                QrWidgetLayoutMode.COMPACT_4X1 -> R.layout.widget_bank_qr_compact
                QrWidgetLayoutMode.REGULAR -> R.layout.widget_bank_qr
            }
            val views = RemoteViews(context.packageName, layoutRes)
            val theme = ThemeManager.getActiveTheme(context)
            val style = styleOverride ?: SimpleWidgetStylePrefs.get(
                context = context,
                namespace = STYLE_NAMESPACE,
                appWidgetId = appWidgetId,
                defaultStyle = DEFAULT_STYLE
            )
            val isDark = SimpleWidgetStylePrefs.resolveIsDark(context, style.themeMode)
            val bgAlpha = ((style.bgOpacityPercent.coerceIn(0, 100) / 100f) * 255f).toInt()
            val bgColor = if (isDark) Color.parseColor("#1B1920") else Color.WHITE
            val primaryText = if (isDark) Color.parseColor("#F4F2F7") else ContextCompat.getColor(context, R.color.text_primary)
            val secondaryText = if (isDark) Color.parseColor("#B9B1C4") else ContextCompat.getColor(context, R.color.text_secondary)
            val qrColors = QrCodeHelper.computeThemeQrColors(theme)

            views.setImageViewResource(R.id.ivQrWidgetBg, R.drawable.bg_widget_rounded)
            views.setInt(R.id.ivQrWidgetBg, "setColorFilter", bgColor)
            views.setInt(R.id.ivQrWidgetBg, "setImageAlpha", bgAlpha)

            val items = BankQrDbHelper.getInstance(context).getAll()
            if (items.isEmpty()) {
                views.setViewVisibility(R.id.llQrWidgetEmpty, View.VISIBLE)
                views.setViewVisibility(R.id.llQrWidgetContent, View.GONE)
                views.setInt(R.id.ivQrWidgetEmptyIcon, "setColorFilter", theme.primaryColor)
                if (mode != QrWidgetLayoutMode.TINY_1X1) {
                    views.setTextColor(R.id.tvQrWidgetEmptyTitle, primaryText)
                    views.setTextColor(R.id.tvQrWidgetEmptyHint, secondaryText)
                }

                val openAppIntent = Intent(context, BankQrListActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPi = PendingIntent.getActivity(
                    context,
                    ("qr_empty_$appWidgetId").hashCode(),
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.llQrWidgetEmpty, openPi)
                return views
            }

            views.setViewVisibility(R.id.llQrWidgetEmpty, View.GONE)
            views.setViewVisibility(R.id.llQrWidgetContent, View.VISIBLE)

            val currentIdx = resolveCurrentIndex(context, appWidgetId, items)
            val activeItem = items[currentIdx]

            // QR box background tinted softly with active theme
            views.setImageViewResource(R.id.ivQrCodeBg, R.drawable.bg_widget_item)
            views.setInt(R.id.ivQrCodeBg, "setColorFilter", ColorUtils.setAlphaComponent(qrColors.bgColor, 255))

            // Render crisp high-contrast theme-synced QR with transparent background so
            // the rounded bg_widget_item frame never gets covered by sharp bitmap corners.
            val centerLogoBmp = if (mode == QrWidgetLayoutMode.TINY_1X1) {
                BankLogoResolver.renderSquareLogoBitmap(
                    context = context,
                    item = activeItem,
                    sizePx = 72,
                    fallbackColor = theme.primaryColor,
                    ringColor = null,
                    alpha = 255
                )
            } else {
                null
            }
            val qrSizePx = 220
            runCatching {
                QrCodeHelper.renderQrBitmap(
                    payload = activeItem.payload,
                    sizePx = qrSizePx,
                    fgColor = qrColors.fgColor,
                    bgColor = Color.TRANSPARENT,
                    marginModules = 1,
                    config = Bitmap.Config.ARGB_8888,
                    centerLogo = centerLogoBmp,
                    plateColor = Color.WHITE
                )
            }.onSuccess { bmp ->
                views.setImageViewBitmap(R.id.ivQrWidgetCode, bmp)
            }.onFailure {
                views.setImageViewResource(R.id.ivQrWidgetCode, R.drawable.ic_qr_code)
            }

            // Tapping the QR or info opens transparent popup directly over the home screen
            val popupIntent = Intent(context, BankQrPopupActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra(BankQrPopupActivity.EXTRA_QR_ID, activeItem.id)
            }
            val popupPi = PendingIntent.getActivity(
                context,
                ("qr_popup_$appWidgetId").hashCode(),
                popupIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.flQrCodeBox, popupPi)

            if (mode != QrWidgetLayoutMode.TINY_1X1) {
                // Active 1:1 bank/e-wallet logo (overrides to ZaloPay/MoMo when label matches)
                val activeLogoBmp = BankLogoResolver.renderSquareLogoBitmap(
                    context = context,
                    item = activeItem,
                    sizePx = 84,
                    fallbackColor = theme.primaryColor,
                    ringColor = null,
                    alpha = 255
                )
                views.setImageViewBitmap(R.id.ivQrWidgetActiveLogo, activeLogoBmp)

                // Label overrides bankName on widget when user provided a custom label
                val hasCustomLabel = activeItem.label.isNotBlank()
                val displayTitle = activeItem.label.ifBlank { activeItem.bankName.ifBlank { "Mã QR" } }
                views.setTextViewText(R.id.tvQrWidgetBankName, displayTitle)
                views.setTextColor(R.id.tvQrWidgetBankName, primaryText)

                val subtitleParts = mutableListOf<String>()
                if (hasCustomLabel && activeItem.bankName.isNotBlank()) {
                    subtitleParts.add(activeItem.bankName)
                }
                if (activeItem.accountNumber.isNotBlank()) {
                    subtitleParts.add(activeItem.accountNumber)
                }
                val accountLine = subtitleParts.joinToString(" • ").ifBlank { activeItem.accountName }
                views.setTextViewText(R.id.tvQrWidgetAccount, accountLine)
                views.setTextColor(R.id.tvQrWidgetAccount, secondaryText)

                views.setOnClickPendingIntent(R.id.tvQrWidgetBankName, popupPi)
                views.setOnClickPendingIntent(R.id.tvQrWidgetAccount, popupPi)
                views.setOnClickPendingIntent(R.id.ivQrWidgetActiveLogo, popupPi)
            }

            val hasMultiple = items.size > 1
            if (hasMultiple) {
                if (mode != QrWidgetLayoutMode.TINY_1X1) {
                    views.setViewVisibility(R.id.tvQrSingleOwner, View.GONE)
                    views.setViewVisibility(R.id.tvQrIndex, View.VISIBLE)
                    views.setTextViewText(R.id.tvQrIndex, "${currentIdx + 1} / ${items.size}")
                    views.setTextColor(R.id.tvQrIndex, theme.primaryColor)
                }
                if (mode == QrWidgetLayoutMode.REGULAR) {
                    views.setViewVisibility(R.id.flQrSingleHint, View.GONE)
                }
                views.setViewVisibility(R.id.llQrMultiControls, View.VISIBLE)

                views.setInt(R.id.btnQrPrev, "setColorFilter", theme.primaryColor)
                views.setInt(R.id.btnQrNext, "setColorFilter", theme.primaryColor)

                val prevIntent = Intent(context, BankQrWidgetProvider::class.java).apply {
                    action = ACTION_PREV_QR
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                val nextIntent = Intent(context, BankQrWidgetProvider::class.java).apply {
                    action = ACTION_NEXT_QR
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                views.setOnClickPendingIntent(
                    R.id.btnQrPrev,
                    PendingIntent.getBroadcast(
                        context,
                        ("qr_prev_$appWidgetId").hashCode(),
                        prevIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
                views.setOnClickPendingIntent(
                    R.id.btnQrNext,
                    PendingIntent.getBroadcast(
                        context,
                        ("qr_next_$appWidgetId").hashCode(),
                        nextIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )

                if (mode != QrWidgetLayoutMode.TINY_1X1) {
                    // Clickable compact strip of bank logo dots centered around active item
                    views.removeAllViews(R.id.llBankLogoStrip)
                    val logoLayoutRes = if (mode == QrWidgetLayoutMode.COMPACT_4X1) {
                        R.layout.widget_bank_qr_logo_compact
                    } else {
                        R.layout.widget_bank_qr_logo
                    }
                    val badgeSizePx = if (mode == QrWidgetLayoutMode.COMPACT_4X1) 64 else 76
                    val visibleIndices = selectVisibleWindowIndices(items.size, currentIdx, MAX_LOGO_BADGES)
                    visibleIndices.forEach { idx ->
                        val item = items[idx]
                        val logoView = RemoteViews(context.packageName, logoLayoutRes)
                        val isSelected = item.id == activeItem.id
                        val badgeBmp = BankLogoResolver.renderSquareLogoBitmap(
                            context = context,
                            item = item,
                            sizePx = badgeSizePx,
                            fallbackColor = theme.primaryColor,
                            ringColor = if (isSelected) theme.primaryColor else null,
                            ringWidthPx = 5f,
                            alpha = if (isSelected) 255 else 190
                        )
                        logoView.setImageViewBitmap(R.id.ivBankLogoDot, badgeBmp)

                        val selectIntent = Intent(context, BankQrWidgetProvider::class.java).apply {
                            action = ACTION_SELECT_QR
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            putExtra(EXTRA_QR_ID, item.id)
                        }
                        logoView.setOnClickPendingIntent(
                            R.id.ivBankLogoDot,
                            PendingIntent.getBroadcast(
                                context,
                                ("qr_sel_${appWidgetId}_${item.id}").hashCode(),
                                selectIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )
                        views.addView(R.id.llBankLogoStrip, logoView)
                    }
                }
            } else {
                views.setViewVisibility(R.id.llQrMultiControls, View.GONE)
                if (mode != QrWidgetLayoutMode.TINY_1X1) {
                    views.setViewVisibility(R.id.tvQrIndex, View.GONE)
                    if (activeItem.accountName.isNotBlank()) {
                        views.setViewVisibility(R.id.tvQrSingleOwner, View.VISIBLE)
                        views.setTextViewText(R.id.tvQrSingleOwner, activeItem.accountName)
                        views.setTextColor(R.id.tvQrSingleOwner, primaryText)
                    } else {
                        views.setViewVisibility(R.id.tvQrSingleOwner, View.GONE)
                    }
                }
                if (mode == QrWidgetLayoutMode.REGULAR) {
                    views.setViewVisibility(R.id.flQrSingleHint, View.VISIBLE)
                    views.setImageViewResource(R.id.ivQrSingleHintBg, R.drawable.bg_widget_badge)
                    views.setInt(R.id.ivQrSingleHintBg, "setColorFilter", ColorUtils.setAlphaComponent(theme.primarySoftColor, 255))
                    views.setTextColor(R.id.tvQrSingleHint, theme.primaryColor)
                    views.setOnClickPendingIntent(R.id.flQrSingleHint, popupPi)
                }
            }

            return views
        }
    }
}
