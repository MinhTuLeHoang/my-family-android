package com.minhtu.myfamily.qr

import android.content.Context

/**
 * Persists the currently displayed QR ID for each placed 4x2 bank QR widget instance.
 */
object BankQrPreferences {
    private const val PREFS_NAME = "bank_qr_widget_prefs"
    private const val KEY_SELECTED_PREFIX = "widget_qr_id_"

    fun getSelectedQrId(context: Context, appWidgetId: Int): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("$KEY_SELECTED_PREFIX$appWidgetId", null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun setSelectedQrId(context: Context, appWidgetId: Int, qrId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("$KEY_SELECTED_PREFIX$appWidgetId", qrId)
            .apply()
    }

    fun clearWidget(context: Context, appWidgetId: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("$KEY_SELECTED_PREFIX$appWidgetId")
            .apply()
    }

    fun clearAllWidgets(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
