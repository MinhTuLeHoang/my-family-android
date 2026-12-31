package com.minhtu.myfamily.tcb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.minhtu.myfamily.R
import com.minhtu.myfamily.search.HomeFuzzySearchEngine
import com.minhtu.myfamily.search.SearchableItem
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem
import com.minhtu.myfamily.ui.design.DsSegmentedToggle
import com.minhtu.myfamily.ui.navigation.AppNavigator

class TcbSummaryActivity : AppCompatActivity() {

    private lateinit var activeTheme: AppTheme
    private lateinit var db: TcbDbHelper
    private lateinit var adapter: TcbTransactionAdapter

    private lateinit var topBar: com.minhtu.myfamily.ui.design.DsTopBar
    private lateinit var cardPermission: View
    private lateinit var tvPermissionStatus: TextView
    private lateinit var btnGrantPermission: MaterialButton
    private lateinit var ivSourceAppIcon: ImageView
    private lateinit var tvSourceAppName: TextView
    private lateinit var tvSourceAppPackage: TextView
    private lateinit var btnSelectSourceApp: MaterialButton
    private lateinit var togglePeriod: DsSegmentedToggle
    private lateinit var tvNetAmount: TextView
    private lateinit var tvTotalIn: TextView
    private lateinit var tvTotalOut: TextView
    private lateinit var tvCountSummary: TextView
    private lateinit var tvLatestBalance: TextView
    private lateinit var btnClearHistory: MaterialButton
    private lateinit var rvTransactions: RecyclerView
    private lateinit var llEmptyState: View
    private lateinit var tvEmptyHint: TextView

    private var currentPeriod: TcbFilterPeriod = TcbFilterPeriod.THIS_MONTH

    private val transactionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == TcbNotificationListenerService.ACTION_TRANSACTION_ADDED) {
                refreshData()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        activeTheme = ThemeManager.applyStyle(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tcb_summary)
        ThemeManager.applyWindowBackground(this, activeTheme)

        db = TcbDbHelper.getInstance(this)
        bindViews()
        setupListeners()
        refreshPermissionUi()
        refreshData()
    }

    override fun onResume() {
        super.onResume()
        if (ThemeManager.getActiveTheme(this) != activeTheme) {
            recreate()
            return
        }
        refreshPermissionUi()
        refreshData()
        val filter = IntentFilter(TcbNotificationListenerService.ACTION_TRANSACTION_ADDED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(transactionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(transactionReceiver, filter)
        }
    }

    override fun onPause() {
        runCatching { unregisterReceiver(transactionReceiver) }
        super.onPause()
    }

    private fun bindViews() {
        topBar = findViewById(R.id.topBar)
        cardPermission = findViewById(R.id.cardPermission)
        tvPermissionStatus = findViewById(R.id.tvPermissionStatus)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
        ivSourceAppIcon = findViewById(R.id.ivSourceAppIcon)
        tvSourceAppName = findViewById(R.id.tvSourceAppName)
        tvSourceAppPackage = findViewById(R.id.tvSourceAppPackage)
        btnSelectSourceApp = findViewById(R.id.btnSelectSourceApp)
        togglePeriod = findViewById(R.id.togglePeriod)
        tvNetAmount = findViewById(R.id.tvNetAmount)
        tvTotalIn = findViewById(R.id.tvTotalIn)
        tvTotalOut = findViewById(R.id.tvTotalOut)
        tvCountSummary = findViewById(R.id.tvCountSummary)
        tvLatestBalance = findViewById(R.id.tvLatestBalance)
        btnClearHistory = findViewById(R.id.btnClearHistory)
        rvTransactions = findViewById(R.id.rvTransactions)
        llEmptyState = findViewById(R.id.llEmptyState)
        tvEmptyHint = findViewById(R.id.tvEmptyHint)

        togglePeriod.applyTheme(activeTheme)
        togglePeriod.setOptions(listOf("Hôm nay", "Tháng này", "Tất cả"), 1)
        DesignSystem.styleTonalButton(btnGrantPermission, activeTheme)
        DesignSystem.styleTonalButton(btnSelectSourceApp, activeTheme)
        DesignSystem.styleOutlinedButton(btnClearHistory, activeTheme)

        adapter = TcbTransactionAdapter(activeTheme) { tx ->
            confirmDeleteTransaction(tx)
        }
        rvTransactions.layoutManager = LinearLayoutManager(this)
        rvTransactions.adapter = adapter
    }

    private fun setupListeners() {
        AppNavigator.registerBackHandler(this)
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            AppNavigator.finishBack(this)
        }
        findViewById<ImageButton>(R.id.btnClose).setOnClickListener {
            AppNavigator.closeLayerToHome(this)
        }

        btnGrantPermission.setOnClickListener {
            openNotificationListenerSettings()
        }

        btnSelectSourceApp.setOnClickListener {
            showSourceAppPickerDialog()
        }

        togglePeriod.onOptionSelected = { idx ->
            currentPeriod = when (idx) {
                0 -> TcbFilterPeriod.TODAY
                1 -> TcbFilterPeriod.THIS_MONTH
                else -> TcbFilterPeriod.ALL
            }
            refreshData()
        }

        btnClearHistory.setOnClickListener {
            confirmClearAll()
        }
    }

    private fun refreshPermissionUi() {
        val granted = TcbNotificationListenerService.isPermissionGranted(this)
        val selectedPkg = TcbPreferences.getSelectedPackage(this)
        val selectedLabel = TcbPreferences.getSelectedAppLabel(this)

        if (selectedPkg != null) {
            tvSourceAppName.text = selectedLabel ?: selectedPkg
            tvSourceAppPackage.visibility = View.VISIBLE
            tvSourceAppPackage.text = selectedPkg
            btnSelectSourceApp.text = "Đổi"
            val appIcon = runCatching { packageManager.getApplicationIcon(selectedPkg) }.getOrNull()
            if (appIcon != null) {
                ivSourceAppIcon.imageTintList = null
                ivSourceAppIcon.setImageDrawable(appIcon)
            } else {
                ivSourceAppIcon.setImageResource(R.drawable.ic_wallet)
                ivSourceAppIcon.imageTintList = android.content.res.ColorStateList.valueOf(activeTheme.primaryColor)
            }
        } else {
            tvSourceAppName.text = "Chưa chọn ứng dụng"
            tvSourceAppPackage.visibility = View.GONE
            btnSelectSourceApp.text = "Chọn"
            ivSourceAppIcon.setImageResource(R.drawable.ic_wallet)
            ivSourceAppIcon.imageTintList = android.content.res.ColorStateList.valueOf(activeTheme.primaryColor)
        }

        if (granted) {
            cardPermission.visibility = View.GONE
            tvEmptyHint.text = if (selectedPkg == null) {
                "Hãy chọn ứng dụng ngân hàng ở khung phía trên để bắt đầu theo dõi thông báo."
            } else {
                "Đang lắng nghe thông báo mới từ ${selectedLabel ?: selectedPkg}. Khi có biến động số dư, giao dịch sẽ tự động hiện ở đây."
            }
        } else {
            cardPermission.visibility = View.VISIBLE
            tvPermissionStatus.text = "Cần cấp quyền đọc thông báo để ứng dụng tự ghi nhận biến động số dư."
            tvEmptyHint.text = "Hãy cấp quyền đọc thông báo và chọn ứng dụng ngân hàng ở phía trên để bắt đầu."
        }
    }

    private data class InstalledAppItem(
        val packageName: String,
        val label: String,
        val icon: Drawable?
    )

    private fun loadInstalledApps(): List<InstalledAppItem> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }
        val byPackage = linkedMapOf<String, InstalledAppItem>()
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == packageName || pkg in byPackage) continue
            val label = runCatching { ri.loadLabel(packageManager).toString() }
                .getOrDefault(pkg)
                .trim()
                .ifEmpty { pkg }
            val icon = runCatching { ri.loadIcon(packageManager) }.getOrNull()
            byPackage[pkg] = InstalledAppItem(packageName = pkg, label = label, icon = icon)
        }
        return byPackage.values.sortedBy { it.label.lowercase() }
    }

    private fun showSourceAppPickerDialog() {
        val allApps = loadInstalledApps()
        if (allApps.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy ứng dụng nào trên thiết bị.", Toast.LENGTH_SHORT).show()
            return
        }
        val currentPkg = TcbPreferences.getSelectedPackage(this)
        val sheet = BottomSheetDialog(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padH = DesignSystem.dp(this@TcbSummaryActivity, 20f)
            setPadding(padH, DesignSystem.dp(this@TcbSummaryActivity, 14f), padH, DesignSystem.dp(this@TcbSummaryActivity, 24f))
            val topR = DesignSystem.dp(this@TcbSummaryActivity, 26f).toFloat()
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(topR, topR, topR, topR, 0f, 0f, 0f, 0f)
                setColor(ContextCompat.getColor(this@TcbSummaryActivity, R.color.surface_card))
            }
        }

        container.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                DesignSystem.dp(this@TcbSummaryActivity, 40f),
                DesignSystem.dp(this@TcbSummaryActivity, 4f)
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = DesignSystem.dp(this@TcbSummaryActivity, 14f)
            }
            background = DesignSystem.roundedBox(this@TcbSummaryActivity, activeTheme.borderColor, cornerRadiusDp = 99f)
        })

        container.addView(TextView(this).apply {
            text = "Chọn ứng dụng cần đọc thông báo"
            textSize = 17.5f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(this@TcbSummaryActivity, R.color.text_primary))
        })
        container.addView(TextView(this).apply {
            text = "Chỉ những thông báo từ ứng dụng bạn chọn mới được phân tích. Bạn có thể đổi bất cứ lúc nào."
            textSize = 12.5f
            setTextColor(ContextCompat.getColor(this@TcbSummaryActivity, R.color.text_secondary))
            setPadding(0, DesignSystem.dp(this@TcbSummaryActivity, 4f), 0, DesignSystem.dp(this@TcbSummaryActivity, 12f))
        })

        val etFilter = EditText(this).apply {
            hint = "Tìm tên hoặc mã ứng dụng…"
            textSize = 14f
            setSingleLine(true)
            setTextColor(ContextCompat.getColor(this@TcbSummaryActivity, R.color.text_primary))
            setHintTextColor(ContextCompat.getColor(this@TcbSummaryActivity, R.color.text_hint))
            val pad = DesignSystem.dp(this@TcbSummaryActivity, 12f)
            setPadding(pad, pad, pad, pad)
            background = DesignSystem.roundedBox(
                context = this@TcbSummaryActivity,
                fillColor = activeTheme.surfaceSoftColor,
                strokeColor = activeTheme.borderColor,
                strokeWidthDp = 1f,
                cornerRadiusDp = 12f
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = DesignSystem.dp(this@TcbSummaryActivity, 12f)
            }
        }
        container.addView(etFilter)

        val maxListHeight = (resources.displayMetrics.heightPixels * 0.5).toInt()
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                maxListHeight
            )
        }
        val listLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(listLayout)
        container.addView(scroll)

        fun renderApps(query: String) {
            listLayout.removeAllViews()
            val filtered = HomeFuzzySearchEngine.search(
                items = allApps,
                rawQuery = query
            ) { app ->
                SearchableItem(
                    id = app.packageName,
                    title = app.label,
                    subtitle = app.packageName
                )
            }
            if (filtered.isEmpty()) {
                listLayout.addView(TextView(this).apply {
                    text = "Không tìm thấy ứng dụng phù hợp."
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(ContextCompat.getColor(this@TcbSummaryActivity, R.color.text_secondary))
                    setPadding(0, DesignSystem.dp(this@TcbSummaryActivity, 24f), 0, DesignSystem.dp(this@TcbSummaryActivity, 24f))
                })
                return
            }
            filtered.forEach { app ->
                val isSelected = app.packageName == currentPkg
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = DesignSystem.dp(this@TcbSummaryActivity, 8f)
                    }
                    val padH = DesignSystem.dp(this@TcbSummaryActivity, 12f)
                    val padV = DesignSystem.dp(this@TcbSummaryActivity, 10f)
                    setPadding(padH, padV, padH, padV)
                    background = DesignSystem.roundedBox(
                        context = this@TcbSummaryActivity,
                        fillColor = if (isSelected) activeTheme.primarySoftColor else activeTheme.surfaceSoftColor,
                        strokeColor = if (isSelected) activeTheme.primaryColor else activeTheme.borderColor,
                        strokeWidthDp = if (isSelected) 1.4f else 1f,
                        cornerRadiusDp = 14f
                    )
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        TcbPreferences.setSelectedApp(this@TcbSummaryActivity, app.packageName, app.label)
                        refreshPermissionUi()
                        Toast.makeText(
                            this@TcbSummaryActivity,
                            "Đã chọn theo dõi ${app.label}",
                            Toast.LENGTH_SHORT
                        ).show()
                        sheet.dismiss()
                    }
                }
                row.addView(ImageView(this).apply {
                    val size = DesignSystem.dp(this@TcbSummaryActivity, 34f)
                    layoutParams = LinearLayout.LayoutParams(size, size).apply {
                        marginEnd = DesignSystem.dp(this@TcbSummaryActivity, 10f)
                    }
                    if (app.icon != null) setImageDrawable(app.icon) else setImageResource(R.drawable.ic_wallet)
                })
                val textCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                textCol.addView(TextView(this).apply {
                    text = app.label
                    textSize = 14f
                    setTypeface(null, if (isSelected) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                    setTextColor(
                        if (isSelected) activeTheme.primaryColor
                        else ContextCompat.getColor(this@TcbSummaryActivity, R.color.text_primary)
                    )
                })
                textCol.addView(TextView(this).apply {
                    text = app.packageName
                    textSize = 11f
                    setTextColor(ContextCompat.getColor(this@TcbSummaryActivity, R.color.text_hint))
                })
                row.addView(textCol)
                if (isSelected) {
                    row.addView(TextView(this).apply {
                        text = "Đang chọn"
                        textSize = 11.5f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        setTextColor(activeTheme.primaryColor)
                    })
                }
                listLayout.addView(row)
            }
        }

        etFilter.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                renderApps(s?.toString().orEmpty())
            }
        })

        renderApps("")
        sheet.setContentView(container)
        sheet.show()
        sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
    }

    private fun refreshData() {
        val items = db.getByPeriod(currentPeriod)
        val summary = TcbNotificationParser.computeSummary(items)

        topBar.badgeText = "${items.size} giao dịch"
        val netPrefix = when {
            summary.net > 0L -> "+"
            else -> ""
        }
        tvNetAmount.text = "$netPrefix${TcbNotificationParser.formatCurrency(summary.net)}"
        tvNetAmount.setTextColor(
            ContextCompat.getColor(
                this,
                when {
                    summary.net > 0L -> R.color.status_ok
                    summary.net < 0L -> R.color.status_error
                    else -> R.color.text_primary
                }
            )
        )
        tvTotalIn.text = "+${TcbNotificationParser.formatCurrency(summary.totalIn)}"
        tvTotalOut.text = "-${TcbNotificationParser.formatCurrency(summary.totalOut)}"
        tvCountSummary.text = "${summary.countIn} khoản vào • ${summary.countOut} khoản ra"

        if (summary.latestBalance != null) {
            tvLatestBalance.visibility = View.VISIBLE
            tvLatestBalance.text = "Số dư gần nhất: ${TcbNotificationParser.formatCurrency(summary.latestBalance)}"
        } else {
            tvLatestBalance.visibility = View.GONE
        }

        btnClearHistory.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
        adapter.submit(items)
        llEmptyState.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        rvTransactions.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun openNotificationListenerSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }.onFailure {
            Toast.makeText(
                this,
                "Không thể mở trang cài đặt quyền đọc thông báo.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun confirmDeleteTransaction(tx: TcbTransaction) {
        AlertDialog.Builder(this)
            .setTitle("Xóa giao dịch này?")
            .setMessage(
                "${TcbNotificationParser.formatSignedCurrency(tx.direction, tx.amount)}\n${tx.content}"
            )
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                db.deleteById(tx.id)
                refreshData()
            }
            .show()
    }

    private fun confirmClearAll() {
        AlertDialog.Builder(this)
            .setTitle("Xóa toàn bộ lịch sử?")
            .setMessage("Toàn bộ giao dịch đã ghi nhận trên thiết bị sẽ bị xóa. Hành động này không thể hoàn tác.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa hết") { _, _ ->
                db.deleteAll()
                refreshData()
            }
            .show()
    }
}
