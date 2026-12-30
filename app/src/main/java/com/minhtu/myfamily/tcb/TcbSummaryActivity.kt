package com.minhtu.myfamily.tcb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem
import com.minhtu.myfamily.ui.design.DsSegmentedToggle
import com.minhtu.myfamily.ui.navigation.AppNavigator

class TcbSummaryActivity : AppCompatActivity() {

    private lateinit var activeTheme: AppTheme
    private lateinit var db: TcbDbHelper
    private lateinit var adapter: TcbTransactionAdapter

    private lateinit var tvCountBadge: TextView
    private lateinit var cardPermission: View
    private lateinit var tvPermissionStatus: TextView
    private lateinit var btnGrantPermission: MaterialButton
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
        tvCountBadge = findViewById(R.id.tvCountBadge)
        cardPermission = findViewById(R.id.cardPermission)
        tvPermissionStatus = findViewById(R.id.tvPermissionStatus)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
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
        if (granted) {
            cardPermission.visibility = View.GONE
            tvEmptyHint.text = "Đang lắng nghe thông báo mới từ ứng dụng Techcombank. Khi có biến động số dư, giao dịch sẽ tự động hiện ở đây."
        } else {
            cardPermission.visibility = View.VISIBLE
            tvPermissionStatus.text = "Cần cấp quyền đọc thông báo để ứng dụng tự ghi nhận biến động số dư từ Techcombank."
            tvEmptyHint.text = "Hãy cấp quyền đọc thông báo ở khung phía trên để bắt đầu tự động tổng kết giao dịch."
        }
    }

    private fun refreshData() {
        val items = db.getByPeriod(currentPeriod)
        val summary = TcbNotificationParser.computeSummary(items)

        tvCountBadge.text = "${items.size} giao dịch"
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
