package com.minhtu.myfamily.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.minhtu.myfamily.R
import com.minhtu.myfamily.model.FeatureItem

class FeatureAdapter(
    private val onItemClick: (FeatureItem) -> Unit
) : RecyclerView.Adapter<FeatureAdapter.FeatureViewHolder>() {

    companion object {
        const val VIEW_TYPE_GRID = 0
        const val VIEW_TYPE_LIST = 1
    }

    private var items: List<FeatureItem> = emptyList()
    var isListMode: Boolean = false
        private set

    fun submit(newItems: List<FeatureItem>, listMode: Boolean) {
        items = newItems
        isListMode = listMode
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return if (isListMode) VIEW_TYPE_LIST else VIEW_TYPE_GRID
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FeatureViewHolder {
        val layoutRes = if (viewType == VIEW_TYPE_LIST) {
            R.layout.item_feature_list
        } else {
            R.layout.item_feature_grid
        }
        val view = LayoutInflater.from(parent.context).inflate(layoutRes, parent, false)
        if (viewType == VIEW_TYPE_GRID && com.minhtu.myfamily.ui.design.DesignSystem.isLargeFont(parent.context)) {
            val card = view.findViewById<View>(R.id.cardTile)
            val lp = card.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
            if (lp != null) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                lp.dimensionRatio = null
                card.layoutParams = lp
            }
            card.minimumHeight = com.minhtu.myfamily.ui.design.DesignSystem.dp(parent.context, 150f)
            view.findViewById<TextView>(R.id.tvTitle).maxLines = 2
            view.findViewById<TextView>(R.id.tvSubtitle).maxLines = 2
        }
        return FeatureViewHolder(view)
    }

    override fun onBindViewHolder(holder: FeatureViewHolder, position: Int) {
        holder.bind(items[position], onItemClick)
    }

    override fun getItemCount(): Int = items.size

    class FeatureViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val iconContainer: FrameLayout = itemView.findViewById(R.id.iconContainer)
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivIcon)
        private val tvTitle: TextView = itemView.findViewById(R.id.tvTitle)
        private val tvSubtitle: TextView = itemView.findViewById(R.id.tvSubtitle)
        private val clickableCard: View =
            itemView.findViewById(R.id.cardTile) ?: itemView.findViewById(R.id.cardRow)

        fun bind(item: FeatureItem, onClick: (FeatureItem) -> Unit) {
            val context = itemView.context
            tvTitle.text = item.title
            tvSubtitle.text = item.subtitle
            ivIcon.setImageResource(item.iconRes)

            val bgColor = ContextCompat.getColor(context, item.iconBgColorRes)
            val tintColor = ContextCompat.getColor(context, item.iconTintColorRes)
            iconContainer.backgroundTintList = ColorStateList.valueOf(bgColor)
            ivIcon.imageTintList = ColorStateList.valueOf(tintColor)

            clickableCard.setOnClickListener { onClick(item) }
        }
    }
}
