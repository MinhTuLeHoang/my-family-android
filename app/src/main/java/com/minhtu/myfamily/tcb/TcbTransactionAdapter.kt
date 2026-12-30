package com.minhtu.myfamily.tcb

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.ui.design.DesignSystem

class TcbTransactionAdapter(
    private val theme: AppTheme,
    private val onLongClick: (TcbTransaction) -> Unit
) : RecyclerView.Adapter<TcbTransactionAdapter.TxViewHolder>() {

    private var items: List<TcbTransaction> = emptyList()

    fun submit(newItems: List<TcbTransaction>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TxViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_tcb_transaction, parent, false)
        return TxViewHolder(view)
    }

    override fun onBindViewHolder(holder: TxViewHolder, position: Int) {
        holder.bind(items[position], theme, onLongClick)
    }

    override fun getItemCount(): Int = items.size

    class TxViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvBadge: TextView = itemView.findViewById(R.id.tvDirectionBadge)
        private val tvContent: TextView = itemView.findViewById(R.id.tvTxContent)
        private val tvMeta: TextView = itemView.findViewById(R.id.tvTxMeta)
        private val tvAmount: TextView = itemView.findViewById(R.id.tvTxAmount)
        private val tvBalance: TextView = itemView.findViewById(R.id.tvTxBalance)

        fun bind(
            tx: TcbTransaction,
            theme: AppTheme,
            onLongClick: (TcbTransaction) -> Unit
        ) {
            val ctx = itemView.context
            DesignSystem.applyNestedCard(itemView, theme, cornerRadiusDp = 16f)

            val isIn = tx.direction == TcbDirection.IN
            val accentColor = ContextCompat.getColor(
                ctx,
                if (isIn) R.color.status_ok else R.color.status_error
            )
            val badgeBgColor = ContextCompat.getColor(
                ctx,
                if (isIn) R.color.status_ok_soft else R.color.tile_rose_bg
            )

            tvBadge.text = if (isIn) "+" else "-"
            tvBadge.setTextColor(accentColor)
            tvBadge.background = DesignSystem.roundedBox(ctx, fillColor = badgeBgColor, cornerRadiusDp = 12f)

            tvContent.text = tx.content.ifBlank {
                if (isIn) "Giao dịch nhận tiền" else "Giao dịch chi tiền"
            }

            val metaParts = mutableListOf(TcbNotificationParser.formatDateTime(tx.occurredAtMillis))
            if (tx.accountHint.isNotBlank()) {
                metaParts.add("TK ${tx.accountHint}")
            }
            tvMeta.text = metaParts.joinToString(" • ")

            tvAmount.text = TcbNotificationParser.formatSignedCurrency(tx.direction, tx.amount)
            tvAmount.setTextColor(accentColor)

            if (tx.balanceAfter != null) {
                tvBalance.visibility = View.VISIBLE
                tvBalance.text = "Số dư: ${TcbNotificationParser.formatCurrency(tx.balanceAfter)}"
            } else {
                tvBalance.visibility = View.GONE
            }

            itemView.setOnLongClickListener {
                onLongClick(tx)
                true
            }
        }
    }
}
