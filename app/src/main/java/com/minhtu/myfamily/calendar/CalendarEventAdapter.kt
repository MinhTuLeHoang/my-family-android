package com.minhtu.myfamily.calendar

import android.content.res.ColorStateList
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

data class CalendarEventRow(
    val event: CalendarEvent,
    val nextOccurrence: SolarDate?,
    val daysUntil: Int?
)

class CalendarEventAdapter(
    private val theme: AppTheme,
    private val onItemClick: (CalendarEvent) -> Unit
) : RecyclerView.Adapter<CalendarEventAdapter.EventViewHolder>() {

    private var items: List<CalendarEventRow> = emptyList()

    fun submit(newItems: List<CalendarEventRow>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EventViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_calendar_event, parent, false)
        if (DesignSystem.isLargeFont(parent.context)) {
            val ctx = parent.context
            val cardRoot = view.findViewById<LinearLayout>(R.id.llEventCardRoot)
            val topRow = view.findViewById<LinearLayout>(R.id.llEventTopRow)
            val badge = view.findViewById<TextView>(R.id.tvCountdownBadge)
            val dateBadge = view.findViewById<LinearLayout>(R.id.llDateBadge)
            val tvTitle = view.findViewById<TextView>(R.id.tvEventTitle)
            val tvMonth = view.findViewById<TextView>(R.id.tvBadgeMonth)

            // Move countdown badge onto its own line below the details so text never gets squeezed
            topRow.removeView(badge)
            badge.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = DesignSystem.dp(ctx, 10f)
                marginStart = 0
            }
            cardRoot.addView(badge)

            // Pin date badge to top and allow it to widen for "T4 ÂL" without awkward wrapping
            dateBadge.layoutParams = (dateBadge.layoutParams as LinearLayout.LayoutParams).apply {
                width = LinearLayout.LayoutParams.WRAP_CONTENT
                gravity = android.view.Gravity.TOP
            }
            dateBadge.minimumWidth = DesignSystem.dp(ctx, 54f)
            val padH = DesignSystem.dp(ctx, 8f)
            val padV = DesignSystem.dp(ctx, 6f)
            dateBadge.setPadding(padH, padV, padH, padV)
            tvMonth.maxLines = 1

            // Allow event title to wrap cleanly up to 2 lines
            tvTitle.maxLines = 2
        }
        return EventViewHolder(view)
    }

    override fun onBindViewHolder(holder: EventViewHolder, position: Int) {
        holder.bind(items[position], theme, onItemClick)
    }

    override fun getItemCount(): Int = items.size

    class EventViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val llDateBadge: LinearLayout = itemView.findViewById(R.id.llDateBadge)
        private val tvBadgeDay: TextView = itemView.findViewById(R.id.tvBadgeDay)
        private val tvBadgeMonth: TextView = itemView.findViewById(R.id.tvBadgeMonth)
        private val tvEventTitle: TextView = itemView.findViewById(R.id.tvEventTitle)
        private val tvEventDateInfo: TextView = itemView.findViewById(R.id.tvEventDateInfo)
        private val tvEventNextSolar: TextView = itemView.findViewById(R.id.tvEventNextSolar)
        private val tvEventReminder: TextView = itemView.findViewById(R.id.tvEventReminder)
        private val tvCountdownBadge: TextView = itemView.findViewById(R.id.tvCountdownBadge)

        fun bind(
            row: CalendarEventRow,
            theme: AppTheme,
            onItemClick: (CalendarEvent) -> Unit
        ) {
            val ctx = itemView.context
            val event = row.event
            val isLunar = event.calendarType == CalendarType.LUNAR

            val badgeBg = if (isLunar) {
                ContextCompat.getColor(ctx, R.color.tile_amber_bg)
            } else {
                theme.primarySoftColor
            }
            val badgeFg = if (isLunar) {
                ContextCompat.getColor(ctx, R.color.tile_amber_fg)
            } else {
                theme.primaryColor
            }

            llDateBadge.background = DesignSystem.roundedBox(
                context = ctx,
                fillColor = badgeBg,
                cornerRadiusDp = 14f
            )
            tvBadgeDay.text = event.day.toString()
            tvBadgeDay.setTextColor(badgeFg)
            tvBadgeMonth.text = if (isLunar) "T${event.month} ÂL" else "T${event.month} DL"
            tvBadgeMonth.setTextColor(badgeFg)

            tvEventTitle.text = event.title
            tvEventDateInfo.text = event.formatDateRule()

            if (row.nextOccurrence != null) {
                val lunarOfNext = VietnameseLunarCalendar.solarToLunar(
                    row.nextOccurrence.day,
                    row.nextOccurrence.month,
                    row.nextOccurrence.year
                )
                tvEventNextSolar.visibility = View.VISIBLE
                tvEventNextSolar.text = if (isLunar) {
                    "Lần tới: ${row.nextOccurrence.formatShort()} (dương lịch)"
                } else {
                    "Lần tới: ${row.nextOccurrence.formatShort()} • ${lunarOfNext.formatShort()} âm"
                }
            } else {
                tvEventNextSolar.visibility = View.VISIBLE
                tvEventNextSolar.text = "Sự kiện đã qua"
            }

            tvEventReminder.text = event.formatReminderSummary()

            when (val days = row.daysUntil) {
                null -> {
                    tvCountdownBadge.text = "Đã qua"
                    tvCountdownBadge.backgroundTintList = ColorStateList.valueOf(
                        ContextCompat.getColor(ctx, R.color.surface_skeleton)
                    )
                    tvCountdownBadge.setTextColor(
                        ContextCompat.getColor(ctx, R.color.text_secondary)
                    )
                }

                0 -> {
                    tvCountdownBadge.text = "Hôm nay"
                    tvCountdownBadge.backgroundTintList = ColorStateList.valueOf(theme.primaryColor)
                    tvCountdownBadge.setTextColor(ContextCompat.getColor(ctx, android.R.color.white))
                }

                1 -> {
                    tvCountdownBadge.text = "Ngày mai"
                    tvCountdownBadge.backgroundTintList = ColorStateList.valueOf(
                        ContextCompat.getColor(ctx, R.color.status_warn_soft)
                    )
                    tvCountdownBadge.setTextColor(
                        ContextCompat.getColor(ctx, R.color.status_warn)
                    )
                }

                in 2..7 -> {
                    tvCountdownBadge.text = "Còn $days ngày"
                    tvCountdownBadge.backgroundTintList = ColorStateList.valueOf(
                        ContextCompat.getColor(ctx, R.color.status_warn_soft)
                    )
                    tvCountdownBadge.setTextColor(
                        ContextCompat.getColor(ctx, R.color.status_warn)
                    )
                }

                else -> {
                    tvCountdownBadge.text = "Còn $days ngày"
                    tvCountdownBadge.backgroundTintList = ColorStateList.valueOf(theme.primarySoftColor)
                    tvCountdownBadge.setTextColor(theme.primaryColor)
                }
            }

            itemView.setOnClickListener { onItemClick(event) }
        }
    }
}
