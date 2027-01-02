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
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.CheckBox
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
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.minhtu.myfamily.R
import com.minhtu.myfamily.qr.widget.BankQrWidgetProvider
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem
import com.minhtu.myfamily.ui.design.DsInputField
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
                BankQrWidgetProvider.resetToDefaultAndRefreshAll(this)
                refreshList()
                Toast.makeText(
                    this,
                    "Đã đặt ${item.label.ifBlank { item.bankName.ifBlank { "mã QR" } }} làm mặc định.",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onEdit = { item -> showSaveQrDialog(existing = item, decodedPayload = item.payload) },
            onDelete = { item -> confirmDelete(item) }
        )
        rvBankQrs.layoutManager = LinearLayoutManager(this)
        rvBankQrs.adapter = adapter
        attachDragReorderHelper()
    }

    private fun attachDragReorderHelper() {
        val interpolator = DecelerateInterpolator()
        val dragCallback = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
            0
        ) {
            private var startOrder: List<String> = emptyList()

            override fun isLongPressDragEnabled(): Boolean = adapter.canReorder()

            override fun getMovementFlags(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ): Int {
                val dragFlags = if (adapter.canReorder()) {
                    ItemTouchHelper.UP or ItemTouchHelper.DOWN
                } else {
                    0
                }
                return makeMovementFlags(dragFlags, 0)
            }

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                return adapter.swapItems(viewHolder.adapterPosition, target.adapterPosition)
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder is BankQrAdapter.QrViewHolder) {
                    startOrder = adapter.getCurrentOrderIds()
                    val v = viewHolder.itemView
                    val ctx = v.context
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    v.animate()
                        .scaleX(1.03f)
                        .scaleY(1.03f)
                        .alpha(0.96f)
                        .setDuration(140)
                        .setInterpolator(interpolator)
                        .start()
                    viewHolder.card.cardElevation = DesignSystem.dp(ctx, 14f).toFloat()
                    viewHolder.card.strokeWidth = DesignSystem.dp(ctx, 2f)
                    viewHolder.card.strokeColor = activeTheme.primaryColor
                }
            }

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                if (viewHolder is BankQrAdapter.QrViewHolder) {
                    val v = viewHolder.itemView
                    val ctx = v.context
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(160)
                        .setInterpolator(interpolator)
                        .start()
                    viewHolder.card.cardElevation = 0f
                    viewHolder.card.strokeWidth = DesignSystem.dp(ctx, 1f)
                    viewHolder.card.strokeColor = activeTheme.borderColor
                }
                val newOrder = adapter.getCurrentOrderIds()
                if (startOrder.isNotEmpty() && newOrder != startOrder) {
                    db.saveOrder(newOrder)
                    BankQrWidgetProvider.refreshAll(this@BankQrListActivity)
                }
                startOrder = emptyList()
            }
        }
        ItemTouchHelper(dragCallback).attachToRecyclerView(rvBankQrs)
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

    private fun createRoundedSheetRoot(ctx: Context): LinearLayout {
        val topR = DesignSystem.dp(ctx, 28f).toFloat()
        val padH = DesignSystem.dp(ctx, 20f)
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, DesignSystem.dp(ctx, 12f), padH, DesignSystem.dp(ctx, 24f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(topR, topR, topR, topR, 0f, 0f, 0f, 0f)
                setColor(ContextCompat.getColor(ctx, R.color.surface_card))
            }
            addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    DesignSystem.dp(ctx, 40f),
                    DesignSystem.dp(ctx, 4f)
                ).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = DesignSystem.dp(ctx, 16f)
                }
                background = DesignSystem.roundedBox(ctx, activeTheme.borderColor, cornerRadiusDp = 99f)
            })
        }
    }

    private fun presentSheet(sheet: BottomSheetDialog, content: View) {
        sheet.setContentView(content)
        sheet.show()
        val bottomSheet = sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        bottomSheet?.setBackgroundColor(Color.TRANSPARENT)
        bottomSheet?.let {
            BottomSheetBehavior.from(it).state = BottomSheetBehavior.STATE_EXPANDED
            BottomSheetBehavior.from(it).skipCollapsed = true
        }
    }

    private fun showSaveQrDialog(existing: BankQrItem?, decodedPayload: String) {
        val ctx = this@BankQrListActivity
        val sheet = BottomSheetDialog(ctx)
        val parsed = if (existing == null && decodedPayload.isNotBlank()) {
            VietQrParser.parse(decodedPayload)
        } else {
            null
        }
        val qrColors = QrCodeHelper.computeThemeQrColors(activeTheme)
        val root = createRoundedSheetRoot(ctx)

        // Header
        root.addView(TextView(ctx).apply {
            text = if (existing == null) "Lưu mã QR mới" else "Sửa thông tin mã QR"
            textSize = 18.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
        })
        root.addView(TextView(ctx).apply {
            text = if (existing == null) {
                "Mã QR đã được giải mã và vẽ lại đồng bộ theo chủ đề."
            } else {
                "Cập nhật thông tin hiển thị trên danh sách và tiện ích 4×2."
            }
            textSize = 12.5f
            setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
            setPadding(0, DesignSystem.dp(ctx, 3f), 0, DesignSystem.dp(ctx, 14f))
        })

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isVerticalScrollBarEnabled = false
        }
        val form = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(form)
        root.addView(scroll)

        // Soft rounded QR preview card
        if (decodedPayload.isNotBlank()) {
            val previewWrap = LinearLayout(ctx).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = DesignSystem.dp(ctx, 14f)
                }
            }
            val ivPreview = ImageView(ctx).apply {
                val size = DesignSystem.dp(ctx, 144f)
                layoutParams = LinearLayout.LayoutParams(size, size)
                val p = DesignSystem.dp(ctx, 8f)
                setPadding(p, p, p, p)
                background = DesignSystem.roundedBox(
                    context = ctx,
                    fillColor = qrColors.bgColor,
                    strokeColor = activeTheme.borderColor,
                    strokeWidthDp = 1.2f,
                    cornerRadiusDp = 20f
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
            form.addView(previewWrap)
        }

        fun addLabeledInput(
            labelText: String,
            hintText: String,
            initial: String,
            inputTypeFlags: Int
        ): DsInputField {
            form.addView(TextView(ctx).apply {
                text = labelText
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                setPadding(DesignSystem.dp(ctx, 2f), 0, 0, DesignSystem.dp(ctx, 4f))
            })
            val input = DsInputField(ctx).apply {
                applyTheme(activeTheme)
                hint = hintText
                inputType = inputTypeFlags
                setText(initial)
                textSize = 14f
                setSingleLine(true)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = DesignSystem.dp(ctx, 10f)
                }
            }
            form.addView(input)
            return input
        }

        val etBankName = addLabeledInput(
            "Ngân hàng",
            "Ví dụ: Techcombank, Vietcombank",
            existing?.bankName ?: parsed?.bankInfo?.displayName.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        )
        val etAccountNumber = addLabeledInput(
            "Số tài khoản",
            "Nhập số tài khoản nhận tiền",
            existing?.accountNumber ?: parsed?.accountNumber.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        )
        val etAccountName = addLabeledInput(
            "Chủ tài khoản",
            "Không bắt buộc",
            existing?.accountName ?: parsed?.accountName.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        )
        val etLabel = addLabeledInput(
            "Nhãn gợi nhớ",
            "Ví dụ: Tiền hàng, Cá nhân",
            existing?.label.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        )
        val etPayload = if (decodedPayload.isBlank()) {
            addLabeledInput(
                "Nội dung QR",
                "Dán chuỗi VietQR",
                "",
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            )
        } else {
            null
        }

        val cbDefault = CheckBox(ctx).apply {
            text = "Đặt làm mã QR mặc định trên tiện ích"
            textSize = 13f
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
            isChecked = existing?.isDefault ?: (db.getAll().isEmpty())
            buttonTintList = ColorStateList.valueOf(activeTheme.primaryColor)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = DesignSystem.dp(ctx, 2f)
                bottomMargin = DesignSystem.dp(ctx, 4f)
            }
        }
        form.addView(cbDefault)

        // Pill action buttons row
        val actionsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = DesignSystem.dp(ctx, 12f)
            }
        }

        val btnCancel = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Hủy"
            isAllCaps = false
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                0,
                DesignSystem.dp(ctx, 46f),
                1f
            ).apply {
                marginEnd = DesignSystem.dp(ctx, 8f)
            }
            cornerRadius = DesignSystem.dp(ctx, 14f)
            DesignSystem.styleOutlinedButton(this, activeTheme)
            setOnClickListener { sheet.dismiss() }
        }

        val btnSave = MaterialButton(ctx).apply {
            text = "Lưu mã QR"
            isAllCaps = false
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
            elevation = 0f
            cornerRadius = DesignSystem.dp(ctx, 14f)
            layoutParams = LinearLayout.LayoutParams(
                0,
                DesignSystem.dp(ctx, 46f),
                1.4f
            )
            setOnClickListener {
                val finalPayload = (etPayload?.text?.toString() ?: decodedPayload).trim()
                if (finalPayload.isEmpty()) {
                    Toast.makeText(ctx, "Nội dung QR không được để trống.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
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
                if (item.isDefault) {
                    BankQrWidgetProvider.resetToDefaultAndRefreshAll(ctx)
                } else {
                    BankQrWidgetProvider.refreshAll(ctx)
                }
                refreshList()
                sheet.dismiss()
                Toast.makeText(
                    ctx,
                    if (existing == null) "Đã lưu mã QR $bankName." else "Đã cập nhật mã QR $bankName.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        actionsRow.addView(btnCancel)
        actionsRow.addView(btnSave)
        root.addView(actionsRow)

        presentSheet(sheet, root)
    }

    private fun showEnlargedQrDialog(item: BankQrItem) {
        val ctx = this@BankQrListActivity
        val sheet = BottomSheetDialog(ctx)
        val qrColors = QrCodeHelper.computeThemeQrColors(activeTheme)
        val root = createRoundedSheetRoot(ctx).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = DesignSystem.dp(ctx, 14f)
            }
        }
        headerRow.addView(ImageView(ctx).apply {
            val size = DesignSystem.dp(ctx, 36f)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = DesignSystem.dp(ctx, 10f)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Biểu tượng ngân hàng"
            BankLogoResolver.applyLogoToImageView(
                imageView = this,
                item = item,
                fallbackColor = activeTheme.primaryColor,
                sizePx = size.coerceAtLeast(96)
            )
        })
        headerRow.addView(TextView(ctx).apply {
            text = item.label.ifBlank { item.bankName.ifBlank { "Mã QR nhận tiền" } }
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
        })
        root.addView(headerRow)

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
                cornerRadiusDp = 22f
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
        root.addView(ivLarge)

        if (item.accountNumber.isNotBlank()) {
            root.addView(TextView(ctx).apply {
                text = item.accountNumber
                textSize = 17f
                gravity = Gravity.CENTER_HORIZONTAL
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                setPadding(0, DesignSystem.dp(ctx, 14f), 0, 0)
            })
        }
        if (item.accountName.isNotBlank()) {
            root.addView(TextView(ctx).apply {
                text = item.accountName
                textSize = 13f
                gravity = Gravity.CENTER_HORIZONTAL
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                setPadding(0, DesignSystem.dp(ctx, 2f), 0, 0)
            })
        }

        val actionsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = DesignSystem.dp(ctx, 18f)
            }
        }
        val btnClose = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Đóng"
            isAllCaps = false
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                0,
                DesignSystem.dp(ctx, 46f),
                1f
            ).apply {
                if (item.accountNumber.isNotBlank()) marginEnd = DesignSystem.dp(ctx, 8f)
            }
            cornerRadius = DesignSystem.dp(ctx, 14f)
            DesignSystem.styleOutlinedButton(this, activeTheme)
            setOnClickListener { sheet.dismiss() }
        }
        actionsRow.addView(btnClose)

        if (item.accountNumber.isNotBlank()) {
            val btnCopy = MaterialButton(ctx).apply {
                text = "Sao chép STK"
                isAllCaps = false
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                backgroundTintList = ColorStateList.valueOf(activeTheme.primaryColor)
                elevation = 0f
                cornerRadius = DesignSystem.dp(ctx, 14f)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    DesignSystem.dp(ctx, 46f),
                    1.3f
                )
                setOnClickListener {
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Số tài khoản", item.accountNumber))
                    Toast.makeText(ctx, "Đã sao chép số tài khoản.", Toast.LENGTH_SHORT).show()
                }
            }
            actionsRow.addView(btnCopy)
        }
        root.addView(actionsRow)

        presentSheet(sheet, root)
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
