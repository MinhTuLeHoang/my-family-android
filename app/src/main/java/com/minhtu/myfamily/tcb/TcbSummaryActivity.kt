package com.minhtu.myfamily.tcb

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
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
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.minhtu.myfamily.R
import com.minhtu.myfamily.search.HomeFuzzySearchEngine
import com.minhtu.myfamily.search.SearchableItem
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem
import com.minhtu.myfamily.ui.design.DsSegmentedToggle
import com.minhtu.myfamily.ui.design.DsTopBar
import com.minhtu.myfamily.ui.navigation.AppNavigator
import java.util.Calendar

class TcbSummaryActivity : AppCompatActivity() {

    private lateinit var activeTheme: AppTheme
    private lateinit var db: TcbDbHelper

    private lateinit var topBar: DsTopBar
    private lateinit var cardPermission: View
    private lateinit var tvPermissionStatus: TextView
    private lateinit var btnGrantPermission: MaterialButton
    private lateinit var ivSourceAppIcon: ImageView
    private lateinit var tvSourceAppName: TextView
    private lateinit var tvSourceAppPackage: TextView
    private lateinit var btnSelectSourceApp: MaterialButton
    private lateinit var togglePeriod: DsSegmentedToggle
    private lateinit var llCustomRange: View
    private lateinit var rowFromTime: View
    private lateinit var rowToTime: View
    private lateinit var tvFromValue: TextView
    private lateinit var tvFromAction: TextView
    private lateinit var tvToValue: TextView
    private lateinit var tvToAction: TextView
    private lateinit var btnResetRange: MaterialButton
    private lateinit var llViewOnlyNav: View
    private lateinit var btnPeriodPrev: ImageButton
    private lateinit var btnPeriodNext: ImageButton
    private lateinit var tvPeriodTitle: TextView
    private lateinit var tvNetAmount: TextView
    private lateinit var tvTotalIn: TextView
    private lateinit var tvTotalOut: TextView
    private lateinit var tvCountSummary: TextView
    private lateinit var tvLatestBalance: TextView
    private lateinit var tvWithdrawalNotice: TextView
    private lateinit var tvInferredNotice: TextView
    private lateinit var cardCheckpoint: View
    private lateinit var tvLastCheckpoint: TextView
    private lateinit var btnRecordWithdrawal: MaterialButton
    private lateinit var btnConfirmSummary: MaterialButton

    private var currentPeriod: TcbFilterPeriod = TcbFilterPeriod.CUSTOM
    private var periodOffset: Int = 0
    private var customFromMillis: Long? = null
    private var customToMillis: Long? = null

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
        llCustomRange = findViewById(R.id.llCustomRange)
        rowFromTime = findViewById(R.id.rowFromTime)
        rowToTime = findViewById(R.id.rowToTime)
        tvFromValue = findViewById(R.id.tvFromValue)
        tvFromAction = findViewById(R.id.tvFromAction)
        tvToValue = findViewById(R.id.tvToValue)
        tvToAction = findViewById(R.id.tvToAction)
        btnResetRange = findViewById(R.id.btnResetRange)
        llViewOnlyNav = findViewById(R.id.llViewOnlyNav)
        btnPeriodPrev = findViewById(R.id.btnPeriodPrev)
        btnPeriodNext = findViewById(R.id.btnPeriodNext)
        tvPeriodTitle = findViewById(R.id.tvPeriodTitle)
        tvNetAmount = findViewById(R.id.tvNetAmount)
        tvTotalIn = findViewById(R.id.tvTotalIn)
        tvTotalOut = findViewById(R.id.tvTotalOut)
        tvCountSummary = findViewById(R.id.tvCountSummary)
        tvLatestBalance = findViewById(R.id.tvLatestBalance)
        tvWithdrawalNotice = findViewById(R.id.tvWithdrawalNotice)
        tvInferredNotice = findViewById(R.id.tvInferredNotice)
        cardCheckpoint = findViewById(R.id.cardCheckpoint)
        tvLastCheckpoint = findViewById(R.id.tvLastCheckpoint)
        btnRecordWithdrawal = findViewById(R.id.btnRecordWithdrawal)
        btnConfirmSummary = findViewById(R.id.btnConfirmSummary)

        DesignSystem.applyNestedCard(llViewOnlyNav, activeTheme, cornerRadiusDp = 14f)
        btnPeriodPrev.imageTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        btnPeriodNext.imageTintList = ColorStateList.valueOf(activeTheme.primaryColor)

        tvWithdrawalNotice.background = DesignSystem.roundedBox(
            context = this,
            fillColor = activeTheme.surfaceSoftColor,
            strokeColor = activeTheme.borderColor,
            strokeWidthDp = 1f,
            cornerRadiusDp = 12f
        )

        tvInferredNotice.background = DesignSystem.roundedBox(
            context = this,
            fillColor = ContextCompat.getColor(this, R.color.status_warn_soft),
            strokeColor = ContextCompat.getColor(this, R.color.status_warn_border),
            strokeWidthDp = 1f,
            cornerRadiusDp = 12f
        )

        togglePeriod.applyTheme(activeTheme)
        togglePeriod.setOptions(listOf("Tùy chỉnh", "Ngày", "Tháng", "Năm"), 0)

        DesignSystem.styleTonalButton(btnSelectSourceApp, activeTheme)
        DesignSystem.styleOutlinedButton(btnRecordWithdrawal, activeTheme)
        DesignSystem.applyNestedCard(rowFromTime, activeTheme, cornerRadiusDp = 14f)
        DesignSystem.applyNestedCard(rowToTime, activeTheme, cornerRadiusDp = 14f)
        tvFromAction.setTextColor(activeTheme.primaryColor)
        tvToAction.setTextColor(activeTheme.primaryColor)
        btnResetRange.setTextColor(activeTheme.primaryColor)

        btnConfirmSummary.backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        btnConfirmSummary.setTextColor(ContextCompat.getColor(this, android.R.color.white))
        btnConfirmSummary.rippleColor = ColorStateList.valueOf(ContextCompat.getColor(this, android.R.color.white)).withAlpha(48)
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
                0 -> TcbFilterPeriod.CUSTOM
                1 -> TcbFilterPeriod.DAY
                2 -> TcbFilterPeriod.MONTH
                else -> TcbFilterPeriod.YEAR
            }
            periodOffset = 0
            refreshData()
        }

        btnPeriodPrev.setOnClickListener {
            periodOffset -= 1
            refreshData()
        }

        btnPeriodNext.setOnClickListener {
            if (periodOffset < 0) {
                periodOffset += 1
                refreshData()
            }
        }

        rowFromTime.setOnClickListener {
            val checkpoint = TcbPreferences.getLastSummaryCheckpointMillis(this)
            val initial = customFromMillis ?: checkpoint.takeIf { it > 0L } ?: System.currentTimeMillis()
            pickDateTime(initial) { pickedMillis ->
                customFromMillis = pickedMillis
                if (customToMillis != null && customToMillis!! < pickedMillis) {
                    customToMillis = pickedMillis
                }
                refreshData()
            }
        }

        rowToTime.setOnClickListener {
            val initial = customToMillis ?: System.currentTimeMillis()
            pickDateTime(initial) { pickedMillis ->
                val checkpoint = TcbPreferences.getLastSummaryCheckpointMillis(this)
                val effectiveFrom = customFromMillis ?: checkpoint
                if (effectiveFrom > 0L && pickedMillis < effectiveFrom) {
                    Toast.makeText(
                        this,
                        "Mốc kết thúc phải sau hoặc bằng mốc bắt đầu.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@pickDateTime
                }
                customToMillis = pickedMillis
                refreshData()
            }
        }

        btnResetRange.setOnClickListener {
            customFromMillis = null
            customToMillis = null
            refreshData()
        }

        btnRecordWithdrawal.setOnClickListener {
            showRecordWithdrawalDialog()
        }

        btnConfirmSummary.setOnClickListener {
            confirmSummaryCheckpoint()
        }
    }

    private fun pickDateTime(initialMillis: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    this,
                    { _, hourOfDay, minute ->
                        val selected = Calendar.getInstance().apply {
                            set(Calendar.YEAR, year)
                            set(Calendar.MONTH, month)
                            set(Calendar.DAY_OF_MONTH, dayOfMonth)
                            set(Calendar.HOUR_OF_DAY, hourOfDay)
                            set(Calendar.MINUTE, minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        onPicked(selected)
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    true
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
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
                ivSourceAppIcon.imageTintList = ColorStateList.valueOf(activeTheme.primaryColor)
            }
        } else {
            tvSourceAppName.text = "Chưa chọn ứng dụng"
            tvSourceAppPackage.visibility = View.GONE
            btnSelectSourceApp.text = "Chọn"
            ivSourceAppIcon.setImageResource(R.drawable.ic_wallet)
            ivSourceAppIcon.imageTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        }

        if (granted) {
            cardPermission.visibility = View.GONE
        } else {
            cardPermission.visibility = View.VISIBLE
            tvPermissionStatus.text = "Cần cấp quyền đọc thông báo để ứng dụng tự ghi nhận biến động số dư."
        }
    }

    private fun refreshData() {
        val now = System.currentTimeMillis()
        val checkpoint = TcbPreferences.getLastSummaryCheckpointMillis(this)
        val range = TcbNotificationParser.resolveRange(
            period = currentPeriod,
            checkpointMillis = checkpoint,
            customFromMillis = customFromMillis,
            customToMillis = customToMillis,
            nowMillis = now,
            periodOffset = periodOffset
        )
        val items = db.getByRange(range)
        val baselines = db.getLatestBalancesBefore(range)
        val withdrawals = db.getWithdrawalsByRange(range)
        val summary = TcbNotificationParser.computeSummary(items, baselines, withdrawals)
        val totalInferredCount = summary.inferredInCount + summary.inferredOutCount

        topBar.badgeText = "${summary.countIn + summary.countOut} giao dịch"

        if (currentPeriod == TcbFilterPeriod.CUSTOM) {
            llCustomRange.visibility = View.VISIBLE
            llViewOnlyNav.visibility = View.GONE
            cardCheckpoint.visibility = View.VISIBLE
            tvFromValue.text = when {
                customFromMillis != null -> TcbNotificationParser.formatDateTime(customFromMillis!!)
                checkpoint > 0L -> "Mốc cũ: ${TcbNotificationParser.formatDateTime(checkpoint)}"
                else -> "Từ đầu (chưa có mốc cũ)"
            }
            tvToValue.text = if (customToMillis != null) {
                TcbNotificationParser.formatDateTime(customToMillis!!)
            } else {
                "Hiện tại"
            }
            btnResetRange.visibility = if (customFromMillis != null || customToMillis != null) {
                View.VISIBLE
            } else {
                View.GONE
            }
        } else {
            llCustomRange.visibility = View.GONE
            llViewOnlyNav.visibility = View.VISIBLE
            cardCheckpoint.visibility = View.GONE
            tvPeriodTitle.text = TcbNotificationParser.formatPeriodTitle(currentPeriod, periodOffset, now)
            val canGoNext = periodOffset < 0
            btnPeriodNext.isEnabled = canGoNext
            btnPeriodNext.alpha = if (canGoNext) 1f else 0.3f
        }

        val netPrefix = if (summary.net > 0L) "+" else ""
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
        tvCountSummary.text = if (totalInferredCount > 0) {
            "${summary.countIn} khoản vào • ${summary.countOut} khoản ra (gồm $totalInferredCount bù chênh lệch)"
        } else {
            "${summary.countIn} khoản vào • ${summary.countOut} khoản ra"
        }

        if (summary.latestBalance != null) {
            tvLatestBalance.visibility = View.VISIBLE
            tvLatestBalance.text = "Số dư gần nhất: ${TcbNotificationParser.formatCurrency(summary.latestBalance)}"
        } else {
            tvLatestBalance.visibility = View.GONE
        }

        if (summary.withdrawalCount > 0) {
            val totalRecorded = summary.withdrawalMatchedTotal + summary.withdrawalPendingTotal
            val detailParts = mutableListOf<String>()
            if (summary.withdrawalMatchedTotal > 0L) {
                detailParts.add("đã khớp ${TcbNotificationParser.formatCurrency(summary.withdrawalMatchedTotal)}")
            }
            if (summary.withdrawalPendingTotal > 0L) {
                detailParts.add("chờ khớp ${TcbNotificationParser.formatCurrency(summary.withdrawalPendingTotal)}")
            }
            tvWithdrawalNotice.visibility = View.VISIBLE
            tvWithdrawalNotice.text =
                "Rút tiền đã ghi (${summary.withdrawalCount} lần): ${TcbNotificationParser.formatCurrency(totalRecorded)} (${detailParts.joinToString(" • ")})."
        } else {
            tvWithdrawalNotice.visibility = View.GONE
        }

        if (totalInferredCount > 0) {
            val parts = mutableListOf<String>()
            if (summary.inferredInTotal > 0L) {
                parts.add("+${TcbNotificationParser.formatCurrency(summary.inferredInTotal)}")
            }
            if (summary.inferredOutTotal > 0L) {
                parts.add("-${TcbNotificationParser.formatCurrency(summary.inferredOutTotal)}")
            }
            tvInferredNotice.visibility = View.VISIBLE
            tvInferredNotice.text =
                "Đã tự động bù $totalInferredCount giao dịch chưa rõ (${parts.joinToString(" / ")}) từ chênh lệch số dư còn lại."
        } else {
            tvInferredNotice.visibility = View.GONE
        }

        tvLastCheckpoint.text = if (checkpoint > 0L) {
            "Lần tổng kết cuối: ${TcbNotificationParser.formatDateTime(checkpoint)}"
        } else {
            "Chưa có lần tổng kết nào"
        }
    }

    private fun showRecordWithdrawalDialog() {
        val padH = DesignSystem.dp(this, 20f)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, DesignSystem.dp(this@TcbSummaryActivity, 12f), padH, DesignSystem.dp(this@TcbSummaryActivity, 8f))
        }

        container.addView(TextView(this).apply {
            text = "Khi mẹ rút tiền trên ứng dụng ngân hàng (không có thông báo), ghi nhận vào đây để tự cấn trừ khi giao dịch tiếp theo về."
            textSize = 12.5f
            setTextColor(ContextCompat.getColor(this@TcbSummaryActivity, R.color.text_secondary))
            setPadding(0, 0, 0, DesignSystem.dp(this@TcbSummaryActivity, 10f))
        })

        val etAmount = EditText(this).apply {
            hint = "Số tiền rút (₫)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            textSize = 15f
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
                bottomMargin = DesignSystem.dp(this@TcbSummaryActivity, 8f)
            }
        }
        container.addView(etAmount)

        val quickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = DesignSystem.dp(this@TcbSummaryActivity, 10f)
            }
        }
        val quickAmounts = listOf(
            "200k" to 200_000L,
            "500k" to 500_000L,
            "1 triệu" to 1_000_000L,
            "2 triệu" to 2_000_000L
        )
        quickAmounts.forEachIndexed { idx, (label, value) ->
            val btn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = label
                textSize = 11.5f
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                val pH = DesignSystem.dp(this@TcbSummaryActivity, 6f)
                val pV = DesignSystem.dp(this@TcbSummaryActivity, 6f)
                setPadding(pH, pV, pH, pV)
                cornerRadius = DesignSystem.dp(this@TcbSummaryActivity, 10f)
                strokeColor = ColorStateList.valueOf(activeTheme.borderColor)
                setTextColor(activeTheme.primaryColor)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < quickAmounts.lastIndex) marginEnd = DesignSystem.dp(this@TcbSummaryActivity, 6f)
                }
                setOnClickListener {
                    etAmount.setText(value.toString())
                    etAmount.setSelection(etAmount.text.length)
                }
            }
            quickRow.addView(btn)
        }
        container.addView(quickRow)

        val etNote = EditText(this).apply {
            hint = "Ghi chú (không bắt buộc)"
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
            )
        }
        container.addView(etNote)

        AlertDialog.Builder(this)
            .setTitle("Ghi nhận rút tiền")
            .setView(container)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val amount = TcbNotificationParser.parseAmount(etAmount.text?.toString())
                if (amount <= 0L) {
                    Toast.makeText(this, "Vui lòng nhập số tiền hợp lệ.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val note = etNote.text?.toString()?.trim().orEmpty().ifBlank { "Rút tiền" }
                val now = System.currentTimeMillis()
                val withdrawal = TcbWithdrawal(
                    id = "wd_${now}_${java.util.UUID.randomUUID().toString().take(8)}",
                    amount = amount,
                    note = note,
                    createdAtMillis = now
                )
                db.insertWithdrawal(withdrawal)
                refreshData()
                Toast.makeText(
                    this,
                    "Đã ghi nhận rút ${TcbNotificationParser.formatCurrency(amount)}.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .show()
    }

    private fun confirmSummaryCheckpoint() {
        val now = System.currentTimeMillis()
        val checkpoint = TcbPreferences.getLastSummaryCheckpointMillis(this)
        val range = TcbNotificationParser.resolveRange(
            period = currentPeriod,
            checkpointMillis = checkpoint,
            customFromMillis = customFromMillis,
            customToMillis = customToMillis,
            nowMillis = now
        )
        val items = db.getByRange(range)
        val baselines = db.getLatestBalancesBefore(range)
        val withdrawals = db.getWithdrawalsByRange(range)
        val summary = TcbNotificationParser.computeSummary(items, baselines, withdrawals)
        val totalInferredCount = summary.inferredInCount + summary.inferredOutCount
        val newCheckpoint = if (currentPeriod == TcbFilterPeriod.CUSTOM && customToMillis != null) {
            customToMillis!!
        } else {
            now
        }
        val fromText = if (range.fromMillis > 0L) {
            TcbNotificationParser.formatDateTime(range.fromMillis)
        } else {
            "Từ đầu"
        }
        val toText = TcbNotificationParser.formatDateTime(newCheckpoint)
        val netPrefix = if (summary.net > 0L) "+" else ""
        val notes = mutableListOf<String>()
        if (summary.withdrawalCount > 0) {
            val wTotal = summary.withdrawalMatchedTotal + summary.withdrawalPendingTotal
            notes.add("Rút tiền đã ghi: ${TcbNotificationParser.formatCurrency(wTotal)}")
        }
        if (totalInferredCount > 0) {
            notes.add("Đã gồm $totalInferredCount giao dịch bù từ chênh lệch số dư còn lại")
        }
        val extraNote = if (notes.isNotEmpty()) "\n(${notes.joinToString(" • ")})" else ""
        val pendingWarning = if (summary.withdrawalPendingTotal > 0L) {
            "\n\nLưu ý: còn ${TcbNotificationParser.formatCurrency(summary.withdrawalPendingTotal)} rút tiền chờ khớp do chưa có giao dịch mới. Nên đợi giao dịch tiếp theo về rồi hãy chốt mốc."
        } else {
            ""
        }

        AlertDialog.Builder(this)
            .setTitle("Xác nhận tổng kết xong?")
            .setMessage(
                "Khoảng thời gian: $fromText → $toText\n" +
                    "Chênh lệch: $netPrefix${TcbNotificationParser.formatCurrency(summary.net)}\n" +
                    "Tiền vào: +${TcbNotificationParser.formatCurrency(summary.totalIn)} • " +
                    "Tiền ra: -${TcbNotificationParser.formatCurrency(summary.totalOut)}$extraNote$pendingWarning\n\n" +
                    "Mốc cũ sẽ được cập nhật thành $toText cho lần tổng kết tiếp theo."
            )
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xác nhận") { _, _ ->
                TcbPreferences.setLastSummaryCheckpointMillis(this, newCheckpoint)
                customFromMillis = null
                customToMillis = null
                if (currentPeriod != TcbFilterPeriod.CUSTOM) {
                    currentPeriod = TcbFilterPeriod.CUSTOM
                    periodOffset = 0
                    togglePeriod.setOptions(listOf("Tùy chỉnh", "Ngày", "Tháng", "Năm"), 0)
                }
                refreshData()
                Toast.makeText(this, "Đã lưu mốc tổng kết mới.", Toast.LENGTH_SHORT).show()
            }
            .show()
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
}
