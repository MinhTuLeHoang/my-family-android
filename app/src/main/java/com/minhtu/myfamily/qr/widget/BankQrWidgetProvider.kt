package com.minhtu.myfamily.qr.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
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

    companion object {
        const val STYLE_NAMESPACE = "bank_qr_widget"
        const val ACTION_PREV_QR = "com.minhtu.myfamily.qr.ACTION_PREV_QR"
        const val ACTION_NEXT_QR = "com.minhtu.myfamily.qr.ACTION_NEXT_QR"
        const val ACTION_SELECT_QR = "com.minhtu.myfamily.qr.ACTION_SELECT_QR"
        const val EXTRA_QR_ID = "extra_qr_id"

        private const val MAX_LOGO_BADGES = 5
        internal val DEFAULT_STYLE = SimpleWidgetStyle(
            themeMode = com.minhtu.myfamily.calendar.widget.WidgetThemeMode.LIGHT,
            bgOpacityPercent = 97
        )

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
            appWidgetId: Int
        ) {
            val views = buildRemoteViews(context, appWidgetId)
            appWidgetManager.updateAppWidget(appWidgetId, views)
            @Suppress("DEPRECATION")
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.stackQrCards)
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
            styleOverride: SimpleWidgetStyle? = null
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_bank_qr)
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
                views.setViewVisibility(R.id.llQrWidgetSwipeContainer, View.GONE)
                views.setInt(R.id.ivQrWidgetEmptyIcon, "setColorFilter", theme.primaryColor)
                views.setTextColor(R.id.tvQrWidgetEmptyTitle, primaryText)
                views.setTextColor(R.id.tvQrWidgetEmptyHint, secondaryText)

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

            val currentIdx = resolveCurrentIndex(context, appWidgetId, items)
            val activeItem = items[currentIdx]

            // Use real vertical swipeable StackView on home screen when there are 2+ QRs.
            // (Settings live preview uses static layout because RemoteViewsService isn't bound there.)
            if (items.size > 1 && styleOverride == null) {
                views.setViewVisibility(R.id.llQrWidgetEmpty, View.GONE)
                views.setViewVisibility(R.id.llQrWidgetContent, View.GONE)
                views.setViewVisibility(R.id.llQrWidgetSwipeContainer, View.VISIBLE)

                val serviceIntent = Intent(context, BankQrStackWidgetService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                @Suppress("DEPRECATION")
                views.setRemoteAdapter(R.id.stackQrCards, serviceIntent)

                val popupTemplateIntent = Intent(context, BankQrPopupActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                val templateFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val popupTemplatePi = PendingIntent.getActivity(
                    context,
                    ("qr_stack_popup_$appWidgetId").hashCode(),
                    popupTemplateIntent,
                    templateFlags
                )
                views.setPendingIntentTemplate(R.id.stackQrCards, popupTemplatePi)

                views.setInt(R.id.btnStackPrev, "setColorFilter", theme.primaryColor)
                views.setInt(R.id.btnStackNext, "setColorFilter", theme.primaryColor)

                val prevIntent = Intent(context, BankQrWidgetProvider::class.java).apply {
                    action = ACTION_PREV_QR
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                val nextIntent = Intent(context, BankQrWidgetProvider::class.java).apply {
                    action = ACTION_NEXT_QR
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                views.setOnClickPendingIntent(
                    R.id.btnStackPrev,
                    PendingIntent.getBroadcast(
                        context,
                        ("qr_prev_$appWidgetId").hashCode(),
                        prevIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
                views.setOnClickPendingIntent(
                    R.id.btnStackNext,
                    PendingIntent.getBroadcast(
                        context,
                        ("qr_next_$appWidgetId").hashCode(),
                        nextIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )

                views.removeAllViews(R.id.llStackLogoStrip)
                items.take(MAX_LOGO_BADGES).forEach { item ->
                    val logoView = RemoteViews(context.packageName, R.layout.widget_bank_qr_logo)
                    val isSelected = item.id == activeItem.id
                    val badgeBmp = BankLogoResolver.renderSquareLogoBitmap(
                        context = context,
                        item = item,
                        sizePx = 76,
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
                    views.addView(R.id.llStackLogoStrip, logoView)
                }
                return views
            }

            views.setViewVisibility(R.id.llQrWidgetEmpty, View.GONE)
            views.setViewVisibility(R.id.llQrWidgetSwipeContainer, View.GONE)
            views.setViewVisibility(R.id.llQrWidgetContent, View.VISIBLE)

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

            // QR box background tinted softly with active theme
            views.setImageViewResource(R.id.ivQrCodeBg, R.drawable.bg_widget_item)
            views.setInt(R.id.ivQrCodeBg, "setColorFilter", ColorUtils.setAlphaComponent(qrColors.bgColor, 255))

            // Render crisp high-contrast theme-synced QR bitmap (RGB_565 keeps IPC ~156KB)
            runCatching {
                QrCodeHelper.renderQrBitmap(
                    payload = activeItem.payload,
                    sizePx = 280,
                    fgColor = qrColors.fgColor,
                    bgColor = qrColors.bgColor,
                    marginModules = 2,
                    config = Bitmap.Config.RGB_565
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
            views.setOnClickPendingIntent(R.id.tvQrWidgetBankName, popupPi)
            views.setOnClickPendingIntent(R.id.tvQrWidgetAccount, popupPi)
            views.setOnClickPendingIntent(R.id.ivQrWidgetActiveLogo, popupPi)

            val hasMultiple = items.size > 1
            if (hasMultiple) {
                views.setViewVisibility(R.id.tvQrSingleOwner, View.GONE)
                views.setViewVisibility(R.id.flQrSingleHint, View.GONE)
                views.setViewVisibility(R.id.llQrMultiControls, View.VISIBLE)
                views.setViewVisibility(R.id.tvQrIndex, View.VISIBLE)

                views.setTextViewText(R.id.tvQrIndex, "${currentIdx + 1} / ${items.size}")
                views.setTextColor(R.id.tvQrIndex, theme.primaryColor)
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

                // Clickable compact strip of bank logo dots
                views.removeAllViews(R.id.llBankLogoStrip)
                val visibleItems = items.take(MAX_LOGO_BADGES)
                visibleItems.forEach { item ->
                    val logoView = RemoteViews(context.packageName, R.layout.widget_bank_qr_logo)
                    val isSelected = item.id == activeItem.id
                    val badgeBmp = BankLogoResolver.renderSquareLogoBitmap(
                        context = context,
                        item = item,
                        sizePx = 76,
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
            } else {
                views.setViewVisibility(R.id.llQrMultiControls, View.GONE)
                views.setViewVisibility(R.id.tvQrIndex, View.GONE)
                if (activeItem.accountName.isNotBlank()) {
                    views.setViewVisibility(R.id.tvQrSingleOwner, View.VISIBLE)
                    views.setTextViewText(R.id.tvQrSingleOwner, activeItem.accountName)
                    views.setTextColor(R.id.tvQrSingleOwner, primaryText)
                } else {
                    views.setViewVisibility(R.id.tvQrSingleOwner, View.GONE)
                }
                views.setViewVisibility(R.id.flQrSingleHint, View.VISIBLE)
                views.setImageViewResource(R.id.ivQrSingleHintBg, R.drawable.bg_widget_badge)
                views.setInt(R.id.ivQrSingleHintBg, "setColorFilter", ColorUtils.setAlphaComponent(theme.primarySoftColor, 255))
                views.setTextColor(R.id.tvQrSingleHint, theme.primaryColor)
                views.setOnClickPendingIntent(R.id.flQrSingleHint, popupPi)
            }

            return views
        }
    }
}
