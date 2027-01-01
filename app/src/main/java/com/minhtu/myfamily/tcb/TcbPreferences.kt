package com.minhtu.myfamily.tcb

import android.content.Context

/**
 * Persists the user-selected source app whose notifications should be parsed
 * for TCB balance changes. Storing this in SharedPreferences lets the user pick
 * or switch apps freely without relying on hardcoded package IDs.
 */
object TcbPreferences {
    private const val PREFS_NAME = "tcb_prefs"
    private const val KEY_SOURCE_PACKAGE = "source_package"
    private const val KEY_SOURCE_LABEL = "source_label"
    private const val KEY_LAST_CHECKPOINT_MILLIS = "last_summary_checkpoint_millis"

    fun getSelectedPackage(context: Context): String? {
        val pkg = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SOURCE_PACKAGE, null)
            ?.trim()
        return pkg?.takeIf { it.isNotEmpty() }
    }

    fun getSelectedAppLabel(context: Context): String? {
        val label = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SOURCE_LABEL, null)
            ?.trim()
        return label?.takeIf { it.isNotEmpty() }
    }

    fun setSelectedApp(context: Context, packageName: String, appLabel: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SOURCE_PACKAGE, packageName.trim())
            .putString(KEY_SOURCE_LABEL, appLabel.trim())
            .apply()
    }

    fun getLastSummaryCheckpointMillis(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECKPOINT_MILLIS, 0L)
            .coerceAtLeast(0L)
    }

    fun setLastSummaryCheckpointMillis(context: Context, timestampMillis: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_CHECKPOINT_MILLIS, timestampMillis.coerceAtLeast(0L))
            .apply()
    }
}
