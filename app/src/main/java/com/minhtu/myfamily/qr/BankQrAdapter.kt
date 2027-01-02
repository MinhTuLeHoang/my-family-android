package com.minhtu.myfamily.qr

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.ui.design.DesignSystem
import java.util.Collections

class BankQrAdapter(
    private val theme: AppTheme,
    private val onTapQr: (BankQrItem) -> Unit,
    private val onSetDefault: (BankQrItem) -> Unit,
    private val onEdit: (BankQrItem) -> Unit,
    private val onDelete: (BankQrItem) -> Unit
) : RecyclerView.Adapter<BankQrAdapter.QrViewHolder>() {

    private val items: MutableList<BankQrItem> = mutableListOf()
    private val qrColors = QrCodeHelper.computeThemeQrColors(theme)

    fun submit(newItems: List<BankQrItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun swapItems(fromPosition: Int, toPosition: Int): Boolean {
        if (fromPosition !in items.indices || toPosition !in items.indices) return false
        if (fromPosition == toPosition) return false
        if (fromPosition < toPosition) {
            for (i in fromPosition until toPosition) {
                Collections.swap(items, i, i + 1)
            }
        } else {
            for (i in fromPosition downTo toPosition + 1) {
                Collections.swap(items, i, i - 1)
            }
        }
        notifyItemMoved(fromPosition, toPosition)
        return true
    }

    fun getCurrentOrderIds(): List<String> = items.map { it.id }

    fun canReorder(): Boolean = items.size > 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QrViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_bank_qr, parent, false)
        return QrViewHolder(view)
    }

    override fun onBindViewHolder(holder: QrViewHolder, position: Int) {
        holder.bind(
            item = items[position],
            showDragHint = items.size > 1,
            theme = theme,
            qrColors = qrColors,
            onTapQr = onTapQr,
            onSetDefault = onSetDefault,
            onEdit = onEdit,
            onDelete = onDelete
        )
    }

    override fun getItemCount(): Int = items.size

    class QrViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val card: MaterialCardView = itemView.findViewById(R.id.cardQrItem)
        private val ivQrThumb: ImageView = itemView.findViewById(R.id.ivQrThumb)
        private val ivBankLogo: ImageView = itemView.findViewById(R.id.ivBankLogo)
        private val tvBankName: TextView = itemView.findViewById(R.id.tvBankName)
        private val tvDefaultBadge: TextView = itemView.findViewById(R.id.tvDefaultBadge)
        private val tvAccountNumber: TextView = itemView.findViewById(R.id.tvAccountNumber)
        private val tvAccountSubtitle: TextView = itemView.findViewById(R.id.tvAccountSubtitle)
        private val llDragHint: View = itemView.findViewById(R.id.llDragHint)
        private val ivDragHandle: ImageView = itemView.findViewById(R.id.ivDragHandle)
        private val btnSetDefault: MaterialButton = itemView.findViewById(R.id.btnSetDefault)
        private val btnEdit: MaterialButton = itemView.findViewById(R.id.btnEdit)
        private val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)

        fun bind(
            item: BankQrItem,
            showDragHint: Boolean,
            theme: AppTheme,
            qrColors: QrCodeHelper.QrColorPair,
            onTapQr: (BankQrItem) -> Unit,
            onSetDefault: (BankQrItem) -> Unit,
            onEdit: (BankQrItem) -> Unit,
            onDelete: (BankQrItem) -> Unit
        ) {
            val ctx = itemView.context
            // Ensure recycled cards reset drag animation state
            itemView.scaleX = 1f
            itemView.scaleY = 1f
            itemView.alpha = 1f
            card.cardElevation = 0f
            card.strokeWidth = DesignSystem.dp(ctx, 1f)
            card.strokeColor = theme.borderColor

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

            // 1:1 bank/e-wallet logo (overrides to ZaloPay/MoMo when label matches)
            BankLogoResolver.applyLogoToImageView(
                imageView = ivBankLogo,
                item = item,
                fallbackColor = theme.primaryColor,
                sizePx = DesignSystem.dp(ctx, 34f).coerceAtLeast(96)
            )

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

            llDragHint.visibility = if (showDragHint) View.VISIBLE else View.GONE
            ivDragHandle.setColorFilter(theme.primaryColor)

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
            btnEdit.setOnClickListener { onEdit(item) }
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }
}
