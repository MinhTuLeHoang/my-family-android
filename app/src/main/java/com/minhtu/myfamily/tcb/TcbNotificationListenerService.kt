package com.minhtu.myfamily.tcb

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Listens for notifications posted by the Techcombank app, parses balance-change
 * messages, persists them in SQLite, and notifies the summary screen to refresh.
 */
class TcbNotificationListenerService : NotificationListenerService() {

    companion object {
        const val ACTION_TRANSACTION_ADDED = "com.minhtu.myfamily.tcb.ACTION_TRANSACTION_ADDED"

        fun isPermissionGranted(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val expected = ComponentName(context, TcbNotificationListenerService::class.java)
            return flat.split(':').any { ComponentName.unflattenFromString(it) == expected }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        val targetPkg = TcbPreferences.getSelectedPackage(applicationContext)
        if (!TcbNotificationParser.matchesTargetPackage(pkg, targetPkg)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val timestamp = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()

        val tx = TcbNotificationParser.parse(
            title = title,
            text = text,
            bigText = bigText,
            occurredAtMillis = timestamp,
            sourcePackage = pkg
        ) ?: return

        val inserted = TcbDbHelper.getInstance(applicationContext).insertIfNew(tx)
        if (inserted) {
            val intent = Intent(ACTION_TRANSACTION_ADDED).apply {
                setPackage(packageName)
            }
            sendBroadcast(intent)
        }
    }
}
