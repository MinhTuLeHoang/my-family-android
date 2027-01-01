package com.minhtu.myfamily.qr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.minhtu.myfamily.R
import com.minhtu.myfamily.qr.widget.BankQrWidgetProvider
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem
import com.minhtu.myfamily.ui.design.DsTopBar
import com.minhtu.myfamily.ui.navigation.AppNavigator
import java.util.UUID

class BankQrListActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SHOW_QR_ID = "extra_show_qr_id"
    }

    private lateinit var activeTheme: AppTheme
    private lateinit var db: BankQrDbHelper
    private lateinit var adapter: BankQrAdapter

    private lateinit var topBar: DsTopBar
    private lateinit var btnAddQr: MaterialButton
    private lateinit var llEmptyState: View
    private lateinit var ivEmptyQr: ImageView
    private lateinit var rvBankQrs: RecyclerView

    private val pickQrImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeSelectedImage(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        activeTheme = ThemeManager.applyStyle(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bank_qr_list)
        ThemeManager.applyWindowBackground(this, activeTheme)

        db = BankQrDbHelper.getInstance(this)
        bindViews()
        setupListeners()
        refreshList()

        // If opened by tapping the 4x2 widget, enlarge that QR right away
        val showQrId = intent.getStringExtra(EXTRA_SHOW_QR_ID)
        if (!showQrId.isNullOrBlank()) {
            db.getById(showQrId)?.let { showEnlargedQrDialog(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        if (ThemeManager.getActiveTheme(this) != activeTheme) {
            recreate()
            return
        }
        refreshList()
    }

    private fun bindViews() {
        topBar = findViewById(R.id.topBar)
        btnAddQr = findViewById(R.id.btnAddQr)
        llEmptyState = findViewById(R.id.llEmptyState)
        ivEmptyQr = findViewById(R.id.ivEmptyQr)
        rvBankQrs = findViewById(R.id.rvBankQrs)

        btnAddQr.backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        btnAddQr.setTextColor(Color.WHITE)
        ivEmptyQr.imageTintList = ColorStateList.valueOf(activeTheme.primaryColor)

        adapter = BankQrAdapter(
            theme = activeTheme,
            onTapQr = { showEnlargedQrDialog(it) },
            onSetDefault = { item ->
                db.setDefault(item.id)
                BankQrWidgetProvider.refreshAll(this)
                refreshList()
                Toast.makeText(
                    this,
                    "Đã đặt ${item.bankName.ifBlank { "mã QR" }} làm mặc định.",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onEdit = { item -> showSaveQrDialog(existing = item, decodedPayload = item.payload) },
            onDelete = { item -> confirmDelete(item) }
        )
        rvBankQrs.layoutManager = LinearLayoutManager(this)
        rvBankQrs.adapter = adapter
    }

    private fun setupListeners() {
        AppNavigator.registerBackHandler(this)
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            AppNavigator.finishBack(this)
        }
        findViewById<ImageButton>(R.id.btnClose).setOnClickListener {
            AppNavigator.closeLayerToHome(this)
        }
        btnAddQr.setOnClickListener {
            pickQrImageLauncher.launch("image/*")
        }
    }

    private fun refreshList() {
        val items = db.getAll()
        topBar.badgeText = "${items.size} mã QR"
        adapter.submit(items)
        llEmptyState.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        rvBankQrs.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun decodeSelectedImage(uri: Uri) {
        Toast.makeText(this, "Đang giải mã QR…", Toast.LENGTH_SHORT).show()
        Thread {
            val decoded = runCatching { QrCodeHelper.decodeQrFromUri(this, uri) }.getOrNull()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (decoded.isNullOrBlank()) {
                    AlertDialog.Builder(this)
                        .setTitle("Không đọc được mã QR")
                        .setMessage("Ảnh chưa rõ hoặc bị cắt mất góc QR. Bạn muốn chọn ảnh khác hay dán trực tiếp chuỗi nội dung QR?")
                        .setNegativeButton("Đóng", null)
                        .setNeutralButton("Dán nội dung") { _, _ ->
                            showSaveQrDialog(existing = null, decodedPayload = "")
                        }
                        .setPositiveButton("Chọn ảnh khác") { _, _ ->
                            pickQrImageLauncher.launch("image/*")
                        }
                        .show()
                } else {
                    showSaveQrDialog(existing = null, decodedPayload = decoded)
                }
            }
        }.start()
    }

    private fun showSaveQrDialog(existing: BankQrItem?, decodedPayload: String) {
        val ctx = this@BankQrListActivity
        val parsed = if (existing == null && decodedPayload.isNotBlank()) {
            VietQrParser.parse(decodedPayload)
        } else {
            null
        }
        val qrColors = QrCodeHelper.computeThemeQrColors(activeTheme)
        val padH = DesignSystem.dp(ctx, 20f)

        val scroll = ScrollView(ctx)
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, DesignSystem.dp(ctx, 12f), padH, DesignSystem.dp(ctx, 8f))
        }
        scroll.addView(container)

        // Live preview of the re-rendered theme-synced QR
        if (decodedPayload.isNotBlank()) {
            val previewWrap = LinearLayout(ctx).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = DesignSystem.dp(ctx, 12f)
                }
            }
            val ivPreview = ImageView(ctx).apply {
                val size = DesignSystem.dp(ctx, 148f)
                layoutParams = LinearLayout.LayoutParams(size, size)
                val p = DesignSystem.dp(ctx, 6f)
                setPadding(p, p, p, p)
                background = DesignSystem.roundedBox(
                    context = ctx,
                    fillColor = qrColors.bgColor,
                    strokeColor = activeTheme.borderColor,
                    strokeWidthDp = 1f,
                    cornerRadiusDp = 16f
                )
            }
            runCatching {
                QrCodeHelper.renderQrBitmap(
                    payload = decodedPayload,
                    sizePx = 320,
                    fgColor = qrColors.fgColor,
                    bgColor = qrColors.bgColor,
                    marginModules = 2
                )
            }.onSuccess { ivPreview.setImageBitmap(it) }
            previewWrap.addView(ivPreview)
            container.addView(previewWrap)
        }

        fun createInput(hintText: String, initial: String): EditText {
            return EditText(ctx).apply {
                hint = hintText
                setText(initial)
                textSize = 14f
                setSingleLine(true)
                setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                setHintTextColor(ContextCompat.getColor(ctx, R.color.text_hint))
                val pad = DesignSystem.dp(ctx, 12f)
                setPadding(pad, pad, pad, pad)
                background = DesignSystem.roundedBox(
                    context = ctx,
                    fillColor = activeTheme.surfaceSoftColor,
                    strokeColor = activeTheme.borderColor,
                    strokeWidthDp = 1f,
                    cornerRadiusDp = 12f
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = DesignSystem.dp(ctx, 10f)
                }
            }
        }

        val etBankName = createInput(
            "Tên ngân hàng (ví dụ: Techcombank, Vietcombank)",
            existing?.bankName ?: parsed?.bankInfo?.displayName.orEmpty()
        )
        val etAccountNumber = createInput(
            "Số tài khoản",
            existing?.accountNumber ?: parsed?.accountNumber.orEmpty()
        )
        val etAccountName = createInput(
            "Tên chủ tài khoản (không bắt buộc)",
            existing?.accountName ?: parsed?.accountName.orEmpty()
        )
        val etLabel = createInput(
            "Nhãn gợi nhớ (ví dụ: Tiền hàng, Cá nhân)",
            existing?.label.orEmpty()
        )
        val etPayload = if (decodedPayload.isBlank()) {
            createInput("Nội dung QR (dán chuỗi VietQR)", "")
        } else {
            null
        }

        val cbDefault = CheckBox(ctx).apply {
            text = "Đặt làm mã QR mặc định trên widget"
            textSize = 13f
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
            isChecked = existing?.isDefault ?: (db.getAll().isEmpty())
            buttonTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        }

        container.addView(etBankName)
        container.addView(etAccountNumber)
        container.addView(etAccountName)
        container.addView(etLabel)
        if (etPayload != null) container.addView(etPayload)
        container.addView(cbDefault)

        AlertDialog.Builder(ctx)
            .setTitle(if (existing == null) "Lưu mã QR mới" else "Sửa thông tin mã QR")
            .setView(scroll)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val finalPayload = (etPayload?.text?.toString() ?: decodedPayload).trim()
                if (finalPayload.isEmpty()) {
                    Toast.makeText(ctx, "Nội dung QR không được để trống.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val info = VietQrParser.parse(finalPayload)
                val rawBankName = etBankName.text?.toString()?.trim().orEmpty()
                val bankName = rawBankName.ifBlank { info?.bankInfo?.displayName.orEmpty() }
                    .ifBlank { "Ngân hàng" }
                val bankBin = existing?.bankBin?.takeIf { it.isNotBlank() } ?: info?.bankBin.orEmpty()
                val bankInfo = VietnameseBankDirectory.findByBin(bankBin)
                    ?: VietnameseBankDirectory.banks.firstOrNull {
                        it.displayName.equals(bankName, ignoreCase = true) ||
                            it.shortCode.equals(bankName, ignoreCase = true)
                    }
                val bankCode = bankInfo?.shortCode ?: VietnameseBankDirectory.deriveShortCode(bankName)
                val brandColorHex = bankInfo?.brandColorHex ?: existing?.brandColorHex ?: "#485E82"

                val item = BankQrItem(
                    id = existing?.id ?: "qr_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}",
                    bankBin = bankBin,
                    bankName = bankName,
                    bankCode = bankCode,
                    brandColorHex = brandColorHex,
                    accountNumber = etAccountNumber.text?.toString()?.trim().orEmpty(),
                    accountName = etAccountName.text?.toString()?.trim().orEmpty(),
                    label = etLabel.text?.toString()?.trim().orEmpty(),
                    payload = finalPayload,
                    isDefault = cbDefault.isChecked,
                    sortOrder = existing?.sortOrder ?: db.getAll().size,
                    createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis()
                )
                db.upsert(item)
                BankQrWidgetProvider.refreshAll(ctx)
                refreshList()
                Toast.makeText(
                    ctx,
                    if (existing == null) "Đã lưu mã QR $bankName." else "Đã cập nhật mã QR $bankName.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .show()
    }

    private fun showEnlargedQrDialog(item: BankQrItem) {
        val ctx = this@BankQrListActivity
        val qrColors = QrCodeHelper.computeThemeQrColors(activeTheme)
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val pad = DesignSystem.dp(ctx, 20f)
            setPadding(pad, pad, pad, DesignSystem.dp(ctx, 12f))
        }

        val badgeColor = runCatching { Color.parseColor(item.brandColorHex) }
            .getOrDefault(activeTheme.primaryColor)
        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = DesignSystem.dp(ctx, 12f)
            }
        }
        headerRow.addView(TextView(ctx).apply {
            val size = DesignSystem.dp(ctx, 32f)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = DesignSystem.dp(ctx, 8f)
            }
            gravity = Gravity.CENTER
            text = item.bankCode.take(4).ifBlank { "QR" }
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(badgeColor)
            }
        })
        headerRow.addView(TextView(ctx).apply {
            text = item.bankName.ifBlank { item.label.ifBlank { "Mã QR nhận tiền" } }
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
        })
        container.addView(headerRow)

        val ivLarge = ImageView(ctx).apply {
            val size = DesignSystem.dp(ctx, 240f)
            layoutParams = LinearLayout.LayoutParams(size, size)
            val p = DesignSystem.dp(ctx, 10f)
            setPadding(p, p, p, p)
            background = DesignSystem.roundedBox(
                context = ctx,
                fillColor = qrColors.bgColor,
                strokeColor = activeTheme.borderColor,
                strokeWidthDp = 1.2f,
                cornerRadiusDp = 18f
            )
        }
        runCatching {
            QrCodeHelper.renderQrBitmap(
                payload = item.payload,
                sizePx = 560,
                fgColor = qrColors.fgColor,
                bgColor = qrColors.bgColor,
                marginModules = 2
            )
        }.onSuccess { ivLarge.setImageBitmap(it) }
        container.addView(ivLarge)

        if (item.accountNumber.isNotBlank()) {
            container.addView(TextView(ctx).apply {
                text = item.accountNumber
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                setPadding(0, DesignSystem.dp(ctx, 12f), 0, 0)
            })
        }
        if (item.accountName.isNotBlank()) {
            container.addView(TextView(ctx).apply {
                text = item.accountName
                textSize = 13f
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                setPadding(0, DesignSystem.dp(ctx, 2f), 0, 0)
            })
        }

        val builder = AlertDialog.Builder(ctx)
            .setView(container)
            .setNegativeButton("Đóng", null)
        if (item.accountNumber.isNotBlank()) {
            builder.setPositiveButton("Sao chép STK") { _, _ ->
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Số tài khoản", item.accountNumber))
                Toast.makeText(ctx, "Đã sao chép số tài khoản.", Toast.LENGTH_SHORT).show()
            }
        }
        builder.show()
    }

    private fun confirmDelete(item: BankQrItem) {
        AlertDialog.Builder(this)
            .setTitle("Xóa mã QR này?")
            .setMessage("${item.bankName}\n${item.accountNumber}")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                db.deleteById(item.id)
                BankQrWidgetProvider.refreshAll(this)
                refreshList()
                Toast.makeText(this, "Đã xóa mã QR.", Toast.LENGTH_SHORT).show()
            }
            .show()
    }
}
