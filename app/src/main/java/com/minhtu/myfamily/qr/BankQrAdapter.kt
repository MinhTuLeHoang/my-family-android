package com.minhtu.myfamily.qr

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.ui.design.DesignSystem

class BankQrAdapter(
    private val theme: AppTheme,
    private val onTapQr: (BankQrItem) -> Unit,
    private val onSetDefault: (BankQrItem) -> Unit,
    private val onMoveUp: (BankQrItem) -> Unit,
    private val onMoveDown: (BankQrItem) -> Unit,
    private val onEdit: (BankQrItem) -> Unit,
    private val onDelete: (BankQrItem) -> Unit
) : RecyclerView.Adapter<BankQrAdapter.QrViewHolder>() {

    private var items: List<BankQrItem> = emptyList()
    private val qrColors = QrCodeHelper.computeThemeQrColors(theme)

    fun submit(newItems: List<BankQrItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QrViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_bank_qr, parent, false)
        return QrViewHolder(view)
    }

    override fun onBindViewHolder(holder: QrViewHolder, position: Int) {
        holder.bind(
            item = items[position],
            canMoveUp = position > 0,
            canMoveDown = position < items.lastIndex,
            theme = theme,
            qrColors = qrColors,
            onTapQr = onTapQr,
            onSetDefault = onSetDefault,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
            onEdit = onEdit,
            onDelete = onDelete
        )
    }

    override fun getItemCount(): Int = items.size

    class QrViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val card: View = itemView.findViewById(R.id.cardQrItem)
        private val ivQrThumb: ImageView = itemView.findViewById(R.id.ivQrThumb)
        private val tvBankBadge: TextView = itemView.findViewById(R.id.tvBankBadge)
        private val tvBankName: TextView = itemView.findViewById(R.id.tvBankName)
        private val tvDefaultBadge: TextView = itemView.findViewById(R.id.tvDefaultBadge)
        private val tvAccountNumber: TextView = itemView.findViewById(R.id.tvAccountNumber)
        private val tvAccountSubtitle: TextView = itemView.findViewById(R.id.tvAccountSubtitle)
        private val btnMoveUp: ImageButton = itemView.findViewById(R.id.btnMoveUp)
        private val btnMoveDown: ImageButton = itemView.findViewById(R.id.btnMoveDown)
        private val btnSetDefault: MaterialButton = itemView.findViewById(R.id.btnSetDefault)
        private val btnEdit: MaterialButton = itemView.findViewById(R.id.btnEdit)
        private val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)

        fun bind(
            item: BankQrItem,
            canMoveUp: Boolean,
            canMoveDown: Boolean,
            theme: AppTheme,
            qrColors: QrCodeHelper.QrColorPair,
            onTapQr: (BankQrItem) -> Unit,
            onSetDefault: (BankQrItem) -> Unit,
            onMoveUp: (BankQrItem) -> Unit,
            onMoveDown: (BankQrItem) -> Unit,
            onEdit: (BankQrItem) -> Unit,
            onDelete: (BankQrItem) -> Unit
        ) {
            val ctx = itemView.context
            ivQrThumb.background = DesignSystem.roundedBox(
                context = ctx,
                fillColor = qrColors.bgColor,
                strokeColor = theme.borderColor,
                strokeWidthDp = 1f,
                cornerRadiusDp = 12f
            )
            runCatching {
                val sizePx = DesignSystem.dp(ctx, 84f).coerceAtLeast(180)
                QrCodeHelper.renderQrBitmap(
                    payload = item.payload,
                    sizePx = sizePx,
                    fgColor = qrColors.fgColor,
                    bgColor = qrColors.bgColor,
                    marginModules = 1
                )
            }.onSuccess { bmp ->
                ivQrThumb.setImageBitmap(bmp)
            }.onFailure {
                ivQrThumb.setImageResource(R.drawable.ic_qr_code)
            }

            val badgeColor = runCatching { Color.parseColor(item.brandColorHex) }
                .getOrDefault(theme.primaryColor)
            tvBankBadge.text = item.bankCode.take(4).ifBlank { "QR" }
            tvBankBadge.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(badgeColor)
            }

            // Label overrides bankName when provided
            val hasCustomLabel = item.label.isNotBlank()
            tvBankName.text = item.label.ifBlank { item.bankName.ifBlank { "Mã QR nhận tiền" } }

            if (item.isDefault) {
                tvDefaultBadge.visibility = View.VISIBLE
                tvDefaultBadge.background = DesignSystem.roundedBox(
                    context = ctx,
                    fillColor = theme.primaryColor,
                    cornerRadiusDp = 99f
                )
                btnSetDefault.visibility = View.GONE
            } else {
                tvDefaultBadge.visibility = View.GONE
                btnSetDefault.visibility = View.VISIBLE
                DesignSystem.styleTonalButton(btnSetDefault, theme)
            }

            btnMoveUp.imageTintList = ColorStateList.valueOf(theme.primaryColor)
            btnMoveDown.imageTintList = ColorStateList.valueOf(theme.primaryColor)
            btnMoveUp.isEnabled = canMoveUp
            btnMoveUp.alpha = if (canMoveUp) 1f else 0.25f
            btnMoveDown.isEnabled = canMoveDown
            btnMoveDown.alpha = if (canMoveDown) 1f else 0.25f
            btnMoveUp.visibility = if (canMoveUp || canMoveDown) View.VISIBLE else View.GONE
            btnMoveDown.visibility = if (canMoveUp || canMoveDown) View.VISIBLE else View.GONE

            DesignSystem.styleOutlinedButton(btnEdit, theme)

            tvAccountNumber.text = if (item.accountNumber.isNotBlank()) {
                item.accountNumber
            } else {
                item.bankName.ifBlank { "Không có số tài khoản" }
            }

            val subParts = mutableListOf<String>()
            if (hasCustomLabel && item.bankName.isNotBlank()) subParts.add(item.bankName)
            if (item.accountName.isNotBlank()) subParts.add(item.accountName)
            if (subParts.isNotEmpty()) {
                tvAccountSubtitle.visibility = View.VISIBLE
                tvAccountSubtitle.text = subParts.joinToString(" • ")
            } else {
                tvAccountSubtitle.visibility = View.GONE
            }

            card.setOnClickListener { onTapQr(item) }
            btnSetDefault.setOnClickListener { onSetDefault(item) }
            btnMoveUp.setOnClickListener { onMoveUp(item) }
            btnMoveDown.setOnClickListener { onMoveDown(item) }
            btnEdit.setOnClickListener { onEdit(item) }
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }
}
