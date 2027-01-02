package com.minhtu.myfamily.calendar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.ThemeManager

/**
 * Dịch vụ chạy nền nhẹ để lắng nghe sự kiện mở khóa điện thoại (`ACTION_USER_PRESENT`).
 * Khi bật "Nhắc nhở nổi khi mở máy" và có sự kiện cần nhắc trong ngày hôm đó,
 * ứng dụng sẽ hiện cửa sổ nhắc ngay trên màn hình chính.
 */
class CalendarUnlockPopupService : Service() {

    companion object {
        const val CHANNEL_ID_MONITOR = "calendar_enhanced_monitor"
        private const val MONITOR_NOTIFICATION_ID = 42019

        const val ACTION_START_MONITOR = "com.minhtu.myfamily.calendar.ACTION_START_MONITOR"
        const val ACTION_CHECK_NOW = "com.minhtu.myfamily.calendar.ACTION_CHECK_NOW"
        const val ACTION_PREVIEW_POPUP = "com.minhtu.myfamily.calendar.ACTION_PREVIEW_POPUP"

        fun canDrawOverlays(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
            }
        }

        fun syncServiceState(context: Context) {
            val appContext = context.applicationContext
            val shouldRun = CalendarEnhancedReminderPrefs.isEnabled(appContext) &&
                canDrawOverlays(appContext)
            val intent = Intent(appContext, CalendarUnlockPopupService::class.java).apply {
                action = ACTION_START_MONITOR
            }
            if (shouldRun) {
                runCatching {
                    ContextCompat.startForegroundService(appContext, intent)
                }
            } else {
                runCatching {
                    appContext.stopService(Intent(appContext, CalendarUnlockPopupService::class.java))
                }
            }
        }

        fun showPreview(context: Context) {
            val appContext = context.applicationContext
            if (!canDrawOverlays(appContext)) return
            val intent = Intent(appContext, CalendarUnlockPopupService::class.java).apply {
                action = ACTION_PREVIEW_POPUP
            }
            runCatching {
                ContextCompat.startForegroundService(appContext, intent)
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var receiverRegistered = false

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_USER_PRESENT) {
                mainHandler.postDelayed({
                    maybeShowOverlay(forcePreview = false)
                }, 350L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundSafely()
        registerUnlockReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafely()

        if (!canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_PREVIEW_POPUP -> {
                mainHandler.post { maybeShowOverlay(forcePreview = true) }
            }

            ACTION_CHECK_NOW -> {
                if (!CalendarEnhancedReminderPrefs.isEnabled(this)) {
                    removeOverlay()
                    stopSelf()
                    return START_NOT_STICKY
                }
                mainHandler.post { maybeShowOverlay(forcePreview = false) }
            }

            else -> {
                if (!CalendarEnhancedReminderPrefs.isEnabled(this)) {
                    removeOverlay()
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        unregisterUnlockReceiver()
        removeOverlay()
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely() {
        ensureMonitorChannel()
        val notification = buildMonitorNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                MONITOR_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(MONITOR_NOTIFICATION_ID, notification)
        }
    }

    private fun ensureMonitorChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID_MONITOR) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID_MONITOR,
                    "Theo dõi nhắc nhở nổi",
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    description = "Giữ tính năng hiện cửa sổ nhắc lịch khi mở khóa điện thoại."
                    setShowBadge(false)
                    enableLights(false)
                    enableVibration(false)
                    setSound(null, null)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun buildMonitorNotification(): Notification {
        val openIntent = Intent(this, CalendarActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            MONITOR_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID_MONITOR)
            .setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle("Nhắc nhở nổi đang bật")
            .setContentText("Sẽ hiện cửa sổ nhắc khi mở khóa máy vào ngày có sự kiện.")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun registerUnlockReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        ContextCompat.registerReceiver(
            this,
            unlockReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private fun unregisterUnlockReceiver() {
        if (!receiverRegistered) return
        runCatching { unregisterReceiver(unlockReceiver) }
        receiverRegistered = false
    }

    private fun maybeShowOverlay(forcePreview: Boolean) {
        if (!canDrawOverlays(this)) return
        if (!forcePreview && !CalendarEnhancedReminderPrefs.isEnabled(this)) return

        val today = EventReminderScheduler.todaySolarDate()
        val allEvents = CalendarEventDbHelper.getInstance(this).getAllEvents()
        val items = if (forcePreview) {
            val todayItems = CalendarEnhancedReminderPrefs.selectEventsForToday(allEvents, today)
            if (todayItems.isNotEmpty()) {
                todayItems
            } else {
                listOf(
                    UnlockReminderItem(
                        event = CalendarEvent(
                            id = "__preview__",
                            title = "Ví dụ: Giỗ ông nội (Xem trước)",
                            note = "Cửa sổ này sẽ hiện ngay trên màn hình chính khi mở khóa máy vào ngày có sự kiện.",
                            calendarType = CalendarType.LUNAR,
                            day = 15,
                            month = 8,
                            year = today.year
                        ),
                        occurrence = today,
                        daysUntil = 0
                    )
                )
            }
        } else {
            val todayItems = CalendarEnhancedReminderPrefs.selectEventsForToday(allEvents, today)
            val ackIds = CalendarEnhancedReminderPrefs.getAcknowledgedIdsForDate(this, today)
            val snoozeUntil = CalendarEnhancedReminderPrefs.getSnoozeUntilMillis(this)
            CalendarEnhancedReminderPrefs.filterPendingItems(
                items = todayItems,
                acknowledgedIds = ackIds,
                nowMillis = System.currentTimeMillis(),
                snoozeUntilMillis = snoozeUntil
            )
        }

        if (items.isEmpty()) return
        showOverlayWindow(items, today, isPreview = forcePreview)
    }

    private fun showOverlayWindow(
        items: List<UnlockReminderItem>,
        today: SolarDate,
        isPreview: Boolean
    ) {
        removeOverlay()

        val activeTheme = ThemeManager.getActiveTheme(this)
        val themedContext = ContextThemeWrapper(this, activeTheme.styleRes)
        val inflater = LayoutInflater.from(themedContext)
        val root = inflater.inflate(R.layout.overlay_calendar_reminder_popup, null)

        val card = root.findViewById<MaterialCardView>(R.id.cardPopup)
        card.strokeColor = activeTheme.primaryColor

        val badgeIcon = root.findViewById<View>(R.id.badgePopupIcon)
        badgeIcon.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(activeTheme.primarySoftColor)
        }
        root.findViewById<ImageView>(R.id.ivPopupIcon).imageTintList =
            ColorStateList.valueOf(activeTheme.primaryColor)

        val heading = root.findViewById<TextView>(R.id.tvPopupHeading)
        val subtitle = root.findViewById<TextView>(R.id.tvPopupSubtitle)
        if (isPreview) {
            heading.text = "Xem trước nhắc nhở nổi"
            subtitle.text = "Hiển thị như thế này khi mở khóa máy"
        } else if (items.size == 1) {
            val item = items.first()
            heading.text = if (item.daysUntil == 0) "Sự kiện hôm nay" else "Sắp có sự kiện"
            subtitle.text = "Nhắc nhở từ lịch gia đình My Family"
        } else {
            heading.text = "Có ${items.size} sự kiện cần nhớ"
            subtitle.text = "Nhắc nhở từ lịch gia đình My Family"
        }

        val svItems = root.findViewById<android.widget.ScrollView>(R.id.svPopupItems)
        if (items.size > 2) {
            svItems.layoutParams = svItems.layoutParams.apply {
                height = (280f * resources.displayMetrics.density).toInt()
            }
        }
        val itemsContainer = root.findViewById<LinearLayout>(R.id.llPopupItems)
        itemsContainer.removeAllViews()
        val lunarColor = ContextCompat.getColor(themedContext, R.color.tile_amber_fg)
        val lunarSoftColor = ContextCompat.getColor(themedContext, R.color.tile_amber_bg)

        for (item in items) {
            val row = inflater.inflate(R.layout.item_overlay_calendar_reminder, itemsContainer, false)
            val tvBadge = row.findViewById<TextView>(R.id.tvPopupItemBadge)
            val tvType = row.findViewById<TextView>(R.id.tvPopupItemType)
            val tvTitle = row.findViewById<TextView>(R.id.tvPopupItemTitle)
            val tvDate = row.findViewById<TextView>(R.id.tvPopupItemDate)
            val tvNote = row.findViewById<TextView>(R.id.tvPopupItemNote)

            tvBadge.text = if (item.daysUntil == 0) "Hôm nay" else "Còn ${item.daysUntil} ngày"
            val isLunar = item.event.calendarType == CalendarType.LUNAR
            val accentColor = if (isLunar) lunarColor else activeTheme.primaryColor
            val softBg = if (isLunar) lunarSoftColor else activeTheme.primarySoftColor

            tvBadge.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 999f
                setColor(accentColor)
            }
            tvBadge.setTextColor(Color.WHITE)
            tvType.text = item.event.calendarType.displayName()
            tvType.setTextColor(accentColor)

            row.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = resources.displayMetrics.density * 14f
                setColor(softBg)
            }

            tvTitle.text = item.event.title
            val lunar = VietnameseLunarCalendar.solarToLunar(
                item.occurrence.day,
                item.occurrence.month,
                item.occurrence.year
            )
            tvDate.text = "Dương lịch ${item.occurrence.formatShort()} • Âm lịch ${lunar.formatShort()}"
            if (item.event.note.isNotBlank()) {
                tvNote.visibility = View.VISIBLE
                tvNote.text = item.event.note
            } else {
                tvNote.visibility = View.GONE
            }
            itemsContainer.addView(row)
        }

        val btnOpenCalendar = root.findViewById<MaterialButton>(R.id.btnPopupOpenCalendar)
        btnOpenCalendar.backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        btnOpenCalendar.setTextColor(Color.WHITE)
        btnOpenCalendar.setOnClickListener {
            val first = items.firstOrNull()
            val openIntent = Intent(this, CalendarActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (first != null && !isPreview) {
                    putExtra(CalendarActivity.EXTRA_FOCUS_DAY, first.occurrence.day)
                    putExtra(CalendarActivity.EXTRA_FOCUS_MONTH, first.occurrence.month)
                    putExtra(CalendarActivity.EXTRA_FOCUS_YEAR, first.occurrence.year)
                }
            }
            runCatching { startActivity(openIntent) }
            removeOverlay()
            if (isPreview && !CalendarEnhancedReminderPrefs.isEnabled(this)) {
                stopSelf()
            }
        }

        val btnSnooze = root.findViewById<MaterialButton>(R.id.btnPopupSnooze)
        btnSnooze.setTextColor(activeTheme.primaryColor)
        btnSnooze.strokeColor = ColorStateList.valueOf(activeTheme.primaryColor)
        btnSnooze.setOnClickListener {
            if (!isPreview) {
                CalendarEnhancedReminderPrefs.snooze(this)
            }
            removeOverlay()
            if (isPreview && !CalendarEnhancedReminderPrefs.isEnabled(this)) {
                stopSelf()
            }
        }

        val btnAck = root.findViewById<MaterialButton>(R.id.btnPopupAck)
        btnAck.backgroundTintList = ColorStateList.valueOf(activeTheme.primarySoftColor)
        btnAck.setTextColor(activeTheme.primaryColor)
        btnAck.setOnClickListener {
            if (!isPreview) {
                CalendarEnhancedReminderPrefs.acknowledgeEventsForDate(
                    this,
                    today,
                    items.map { it.event.id }
                )
            }
            removeOverlay()
            if (isPreview && !CalendarEnhancedReminderPrefs.isEnabled(this)) {
                stopSelf()
            }
        }

        root.findViewById<ImageButton>(R.id.btnPopupClose).setOnClickListener {
            removeOverlay()
            if (isPreview && !CalendarEnhancedReminderPrefs.isEnabled(this)) {
                stopSelf()
            }
        }
        root.findViewById<View>(R.id.overlayBackdrop).setOnClickListener {
            removeOverlay()
            if (isPreview && !CalendarEnhancedReminderPrefs.isEnabled(this)) {
                stopSelf()
            }
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        runCatching {
            windowManager?.addView(root, params)
            overlayView = root
        }
    }

    private fun removeOverlay() {
        val current = overlayView ?: return
        runCatching {
            windowManager?.removeView(current)
        }
        overlayView = null
    }
}
