package com.minhtu.myfamily.calendar

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.ui.design.DesignSystem

data class CalendarDayCell(
    val solar: SolarDate,
    val lunar: LunarDate,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean,
    val isSunday: Boolean,
    val hasLunarEvent: Boolean,
    val hasSolarEvent: Boolean,
    val specialDay: SpecialDay? = null
)

class CalendarMonthAdapter(
    private val theme: AppTheme,
    private val onDayClick: (CalendarDayCell) -> Unit
) : RecyclerView.Adapter<CalendarMonthAdapter.DayViewHolder>() {

    private var cells: List<CalendarDayCell> = emptyList()

    fun submit(newCells: List<CalendarDayCell>) {
        cells = newCells
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_calendar_day, parent, false)
        return DayViewHolder(view)
    }

    override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
        holder.bind(cells[position], theme, onDayClick)
    }

    override fun getItemCount(): Int = cells.size

    class DayViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val container: LinearLayout = itemView.findViewById(R.id.llDayContainer)
        private val tvSolarDay: TextView = itemView.findViewById(R.id.tvSolarDay)
        private val tvLunarDay: TextView = itemView.findViewById(R.id.tvLunarDay)
        private val llEventDots: LinearLayout = itemView.findViewById(R.id.llEventDots)
        private val ivSpecialDecor: android.widget.ImageView = itemView.findViewById(R.id.ivSpecialDecor)

        fun bind(
            cell: CalendarDayCell,
            theme: AppTheme,
            onDayClick: (CalendarDayCell) -> Unit
        ) {
            val ctx = itemView.context
            tvSolarDay.text = cell.solar.day.toString()
            tvLunarDay.text = cell.lunar.formatCellLabel()

            val primaryText = ContextCompat.getColor(ctx, R.color.text_primary)
            val secondaryText = ContextCompat.getColor(ctx, R.color.text_secondary)
            val hintText = ContextCompat.getColor(ctx, R.color.text_hint)
            val errorText = ContextCompat.getColor(ctx, R.color.status_error)
            val lunarAccent = ContextCompat.getColor(ctx, R.color.tile_amber_fg)
            val special = cell.specialDay

            if (special != null) {
                ivSpecialDecor.setImageResource(special.iconRes)
                ivSpecialDecor.contentDescription = special.title
                ivSpecialDecor.alpha = if (cell.isCurrentMonth || cell.isSelected) 1f else 0.45f
                ivSpecialDecor.visibility = View.VISIBLE
            } else {
                ivSpecialDecor.visibility = View.GONE
            }

            when {
                cell.isSelected -> {
                    container.background = DesignSystem.roundedBox(
                        context = ctx,
                        fillColor = special?.accentColor ?: theme.primaryColor,
                        cornerRadiusDp = 12f
                    )
                    tvSolarDay.setTextColor(Color.WHITE)
                    tvLunarDay.setTextColor(Color.argb(230, 255, 255, 255))
                }

                cell.isToday -> {
                    container.background = DesignSystem.roundedBox(
                        context = ctx,
                        fillColor = special?.softBgColor ?: theme.primarySoftColor,
                        strokeColor = special?.accentColor ?: theme.primaryColor,
                        strokeWidthDp = 1.5f,
                        cornerRadiusDp = 12f
                    )
                    tvSolarDay.setTextColor(special?.accentColor ?: theme.primaryColor)
                    tvLunarDay.setTextColor(
                        if (cell.lunar.day == 1 || cell.lunar.day == 15) {
                            special?.accentColor ?: theme.primaryColor
                        } else {
                            secondaryText
                        }
                    )
                }

                special != null && cell.isCurrentMonth -> {
                    container.background = DesignSystem.roundedBox(
                        context = ctx,
                        fillColor = special.softBgColor,
                        strokeColor = special.borderColor,
                        strokeWidthDp = 1f,
                        cornerRadiusDp = 12f
                    )
                    tvSolarDay.setTextColor(special.accentColor)
                    tvLunarDay.setTextColor(
                        if (cell.lunar.day == 1 || cell.lunar.day == 15) special.accentColor else secondaryText
                    )
                }

                else -> {
                    container.background = null
                    if (cell.isCurrentMonth) {
                        tvSolarDay.setTextColor(if (cell.isSunday) errorText else primaryText)
                        tvLunarDay.setTextColor(
                            if (cell.lunar.day == 1 || cell.lunar.day == 15) lunarAccent else secondaryText
                        )
                    } else {
                        tvSolarDay.setTextColor(hintText)
                        tvLunarDay.setTextColor(hintText)
                    }
                }
            }

            llEventDots.removeAllViews()
            if (cell.hasLunarEvent) {
                llEventDots.addView(
                    makeDot(
                        ctx,
                        if (cell.isSelected) Color.WHITE else lunarAccent
                    )
                )
            }
            if (cell.hasSolarEvent) {
                llEventDots.addView(
                    makeDot(
                        ctx,
                        if (cell.isSelected) Color.argb(220, 255, 255, 255) else theme.primaryColor
                    )
                )
            }

            container.setOnClickListener { onDayClick(cell) }
        }

        private fun makeDot(context: android.content.Context, color: Int): View {
            val size = DesignSystem.dp(context, 5f)
            val margin = DesignSystem.dp(context, 1.5f)
            return View(context).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = margin
                    marginEnd = margin
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                }
            }
        }
    }
}
