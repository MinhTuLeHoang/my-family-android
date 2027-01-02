package com.minhtu.myfamily.calendar

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.minhtu.myfamily.R

class EventReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                EventReminderScheduler.rescheduleAll(context)
                com.minhtu.myfamily.calendar.widget.CalendarWidgetProvider.refreshAll(context)
                CalendarUnlockPopupService.syncServiceState(context)
            }

            EventReminderScheduler.ACTION_SHOW_REMINDER -> {
                val eventId = intent.getStringExtra(EventReminderScheduler.EXTRA_EVENT_ID) ?: return
                val daysBefore = intent.getIntExtra(EventReminderScheduler.EXTRA_DAYS_BEFORE, 0)
                val occYear = intent.getIntExtra(EventReminderScheduler.EXTRA_OCCURRENCE_YEAR, 0)
                val occMonth = intent.getIntExtra(EventReminderScheduler.EXTRA_OCCURRENCE_MONTH, 0)
                val occDay = intent.getIntExtra(EventReminderScheduler.EXTRA_OCCURRENCE_DAY, 0)

                val event = CalendarEventDbHelper.getInstance(context).getEventById(eventId) ?: return
                showReminderNotification(context, event, daysBefore, occDay, occMonth, occYear)

                // Lên lịch nhắc cho năm tiếp theo (nếu lặp hằng năm) hoặc các mốc khác
                EventReminderScheduler.scheduleForEvent(context, event)
            }
        }
    }

    private fun showReminderNotification(
        context: Context,
        event: CalendarEvent,
        daysBefore: Int,
        occDay: Int,
        occMonth: Int,
        occYear: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        EventReminderScheduler.ensureNotificationChannel(context)

        val prefix = if (daysBefore == 0) "Hôm nay" else "Còn $daysBefore ngày nữa"
        val title = "$prefix: ${event.title}"

        val dateInfo = if (occYear > 0 && occMonth > 0 && occDay > 0) {
            val solar = SolarDate(occDay, occMonth, occYear)
            val lunar = VietnameseLunarCalendar.solarToLunar(occDay, occMonth, occYear)
            "Dương lịch ${solar.formatShort()} • Âm lịch ${lunar.formatShort()}"
        } else {
            event.formatDateRule()
        }
        val body = if (event.note.isNotBlank()) {
            "$dateInfo\n${event.note}"
        } else {
            dateInfo
        }

        val openIntent = Intent(context, CalendarActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (occYear > 0 && occMonth > 0 && occDay > 0) {
                putExtra(CalendarActivity.EXTRA_FOCUS_DAY, occDay)
                putExtra(CalendarActivity.EXTRA_FOCUS_MONTH, occMonth)
                putExtra(CalendarActivity.EXTRA_FOCUS_YEAR, occYear)
            }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            event.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, EventReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(("${event.id}:$daysBefore").hashCode(), notification)
        }
    }
}
