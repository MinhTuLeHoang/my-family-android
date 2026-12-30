package com.minhtu.myfamily.storage

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.AppTheme
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem
import com.minhtu.myfamily.ui.navigation.AppNavigator

class StorageManagerActivity : AppCompatActivity() {

    private lateinit var activeTheme: AppTheme
    private lateinit var tvTotalUsage: TextView
    private lateinit var tvTotalBreakdown: TextView
    private lateinit var storageBarView: StorageBarView
    private lateinit var llLegendContainer: LinearLayout
    private lateinit var llFeatureGroupsContainer: LinearLayout
    private lateinit var btnRefreshStorage: ImageButton
    private lateinit var btnClearAllDeletable: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        activeTheme = ThemeManager.applyStyle(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_storage_manager)
        ThemeManager.applyWindowBackground(this, activeTheme)

        bindViews()
        setupListeners()
        refreshReport()
    }

    override fun onResume() {
        super.onResume()
        if (ThemeManager.getActiveTheme(this) != activeTheme) {
            recreate()
            return
        }
        refreshReport()
    }

    private fun bindViews() {
        tvTotalUsage = findViewById(R.id.tvTotalUsage)
        tvTotalBreakdown = findViewById(R.id.tvTotalBreakdown)
        storageBarView = findViewById(R.id.storageBarView)
        llLegendContainer = findViewById(R.id.llLegendContainer)
        llFeatureGroupsContainer = findViewById(R.id.llFeatureGroupsContainer)
        btnRefreshStorage = findViewById(R.id.btnRefreshStorage)
        btnClearAllDeletable = findViewById(R.id.btnClearAllDeletable)

        tvTotalUsage.setTextColor(activeTheme.primaryColor)
        btnRefreshStorage.background = DesignSystem.roundedBox(
            context = this,
            fillColor = activeTheme.surfaceSoftColor,
            strokeColor = activeTheme.borderColor,
            strokeWidthDp = 1f,
            cornerRadiusDp = 10f
        )
        btnRefreshStorage.imageTintList = ColorStateList.valueOf(activeTheme.primaryColor)
        btnClearAllDeletable.background = DesignSystem.roundedBox(
            context = this,
            fillColor = ContextCompat.getColor(this, R.color.tile_rose_bg),
            cornerRadiusDp = 10f
        )
        btnClearAllDeletable.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(this, R.color.status_error)
        )
    }

    private fun setupListeners() {
        AppNavigator.registerBackHandler(this)
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            AppNavigator.finishBack(this)
        }
        findViewById<ImageButton>(R.id.btnClose).setOnClickListener {
            AppNavigator.closeLayerToHome(this)
        }
        btnRefreshStorage.setOnClickListener {
            refreshReport()
            Toast.makeText(this, "Đã làm mới thống kê bộ nhớ.", Toast.LENGTH_SHORT).show()
        }
        btnClearAllDeletable.setOnClickListener {
            confirmClearAllDeletable()
        }
    }

    private fun refreshReport() {
        Thread {
            val report = StorageStatsHelper.analyzeByFeature(applicationContext)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                renderReport(report)
            }
        }.start()
    }

    private fun renderReport(report: DetailedStorageReport) {
        tvTotalUsage.text = "Tổng: ${StorageStatsHelper.formatSize(report.totalBytes)} (${report.totalItemCount} mục)"
        tvTotalBreakdown.text =
            "Có thể xóa: ${StorageStatsHelper.formatSize(report.totalDeletableBytes)}  •  " +
                "Được bảo vệ: ${StorageStatsHelper.formatSize(report.totalProtectedBytes)}"

        btnClearAllDeletable.isEnabled = report.totalDeletableBytes > 0L
        btnClearAllDeletable.alpha = if (report.totalDeletableBytes > 0L) 1f else 0.45f

        storageBarView.setSegments(
            report.groups.map { group ->
                StorageBarView.Segment(
                    bytes = group.totalBytes,
                    color = ContextCompat.getColor(this, group.colorRes)
                )
            }
        )

        renderLegend(report)
        renderFeatureGroups(report)
    }

    private fun renderLegend(report: DetailedStorageReport) {
        llLegendContainer.removeAllViews()
        report.groups.filter { it.totalBytes > 0L }.forEach { group ->
            val color = ContextCompat.getColor(this, group.colorRes)
            val pctText = StorageStatsHelper.formatPercent(group.totalBytes, report.totalBytes)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, DesignSystem.dp(this@StorageManagerActivity, 3f), 0, DesignSystem.dp(this@StorageManagerActivity, 3f))
            }
            row.addView(View(this).apply {
                val dotSize = DesignSystem.dp(this@StorageManagerActivity, 10f)
                layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                    marginEnd = DesignSystem.dp(this@StorageManagerActivity, 8f)
                }
                background = DesignSystem.roundedBox(this@StorageManagerActivity, fillColor = color, cornerRadiusDp = 99f)
            })
            row.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = group.name
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.text_secondary))
            })
            row.addView(TextView(this).apply {
                text = "${StorageStatsHelper.formatSize(group.totalBytes)} ($pctText)"
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.text_primary))
            })
            llLegendContainer.addView(row)
        }
    }

    private fun renderFeatureGroups(report: DetailedStorageReport) {
        llFeatureGroupsContainer.removeAllViews()
        report.groups.forEach { group ->
            val color = ContextCompat.getColor(this, group.colorRes)
            val pctText = StorageStatsHelper.formatPercent(group.totalBytes, report.totalBytes)

            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = DesignSystem.dp(this@StorageManagerActivity, 12f)
                }
                radius = DesignSystem.dp(this@StorageManagerActivity, 18f).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.surface_card))
                strokeColor = ContextCompat.getColor(this@StorageManagerActivity, R.color.border_subtle)
                strokeWidth = DesignSystem.dp(this@StorageManagerActivity, 1f)
            }

            val body = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val pad = DesignSystem.dp(this@StorageManagerActivity, 14f)
                setPadding(pad, pad, pad, pad)
            }

            // Header row: dot + feature name + size (%)
            val headerRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            headerRow.addView(View(this).apply {
                val dotSize = DesignSystem.dp(this@StorageManagerActivity, 11f)
                layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                    marginEnd = DesignSystem.dp(this@StorageManagerActivity, 8f)
                }
                background = DesignSystem.roundedBox(this@StorageManagerActivity, fillColor = color, cornerRadiusDp = 99f)
            })
            headerRow.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = "${group.name} (${StorageStatsHelper.formatSize(group.totalBytes)} • $pctText)"
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.text_primary))
            })
            body.addView(headerRow)

            // Badges row: Có thể xóa / Được bảo vệ + optional clear feature button
            val badgeRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = DesignSystem.dp(this@StorageManagerActivity, 8f)
                    bottomMargin = DesignSystem.dp(this@StorageManagerActivity, 10f)
                }
            }
            badgeRow.addView(createStatusBadge(
                text = "Có thể xóa: ${StorageStatsHelper.formatSize(group.deletableBytes)}",
                bgColor = ContextCompat.getColor(this, R.color.status_ok_soft),
                textColor = ContextCompat.getColor(this, R.color.status_ok)
            ))
            badgeRow.addView(createStatusBadge(
                text = "Bảo vệ: ${StorageStatsHelper.formatSize(group.protectedBytes)}",
                bgColor = ContextCompat.getColor(this, R.color.status_warn_soft),
                textColor = ContextCompat.getColor(this, R.color.status_warn)
            ).apply {
                (layoutParams as LinearLayout.LayoutParams).marginStart =
                    DesignSystem.dp(this@StorageManagerActivity, 6f)
            })
            if (group.deletableBytes > 0L) {
                val spacer = View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                }
                badgeRow.addView(spacer)
                badgeRow.addView(TextView(this).apply {
                    text = "Xóa nhóm"
                    textSize = 12f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.status_error))
                    val ph = DesignSystem.dp(this@StorageManagerActivity, 8f)
                    val pv = DesignSystem.dp(this@StorageManagerActivity, 4f)
                    setPadding(ph, pv, ph, pv)
                    background = DesignSystem.roundedBox(
                        context = this@StorageManagerActivity,
                        fillColor = ContextCompat.getColor(this@StorageManagerActivity, R.color.tile_rose_bg),
                        cornerRadiusDp = 8f
                    )
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { confirmDeleteGroup(group) }
                })
            }
            body.addView(badgeRow)

            // Individual sub-items
            group.items.forEachIndexed { idx, item ->
                val itemRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        if (idx > 0) topMargin = DesignSystem.dp(this@StorageManagerActivity, 8f)
                    }
                    val ph = DesignSystem.dp(this@StorageManagerActivity, 12f)
                    val pv = DesignSystem.dp(this@StorageManagerActivity, 10f)
                    setPadding(ph, pv, ph, pv)
                    background = DesignSystem.roundedBox(
                        context = this@StorageManagerActivity,
                        fillColor = activeTheme.surfaceSoftColor,
                        strokeColor = activeTheme.borderColor,
                        strokeWidthDp = 1f,
                        cornerRadiusDp = 12f
                    )
                }

                val textCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                textCol.addView(TextView(this).apply {
                    text = item.label
                    textSize = 13.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.text_primary))
                })
                textCol.addView(TextView(this).apply {
                    text = "${StorageStatsHelper.formatSize(item.bytes)} • ${item.detail}"
                    textSize = 11.5f
                    setTextColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.text_secondary))
                })
                itemRow.addView(textCol)

                if (item.deletable && item.bytes > 0L) {
                    val btnDelete = MaterialButton(this).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            DesignSystem.dp(this@StorageManagerActivity, 32f)
                        ).apply {
                            marginStart = DesignSystem.dp(this@StorageManagerActivity, 8f)
                        }
                        minimumHeight = 0
                        minHeight = 0
                        minWidth = 0
                        val ph = DesignSystem.dp(this@StorageManagerActivity, 12f)
                        setPadding(ph, 0, ph, 0)
                        text = "Xóa"
                        textSize = 12f
                        isAllCaps = false
                        cornerRadius = DesignSystem.dp(this@StorageManagerActivity, 9f)
                        backgroundTintList = ColorStateList.valueOf(
                            ContextCompat.getColor(this@StorageManagerActivity, R.color.tile_rose_bg)
                        )
                        setTextColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.status_error))
                        setOnClickListener { confirmDeleteItem(item) }
                    }
                    itemRow.addView(btnDelete)
                } else if (!item.deletable) {
                    itemRow.addView(TextView(this).apply {
                        text = "Bảo vệ"
                        textSize = 11.5f
                        setTextColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.status_warn))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            marginStart = DesignSystem.dp(this@StorageManagerActivity, 8f)
                        }
                    })
                } else {
                    itemRow.addView(TextView(this).apply {
                        text = "Trống"
                        textSize = 11.5f
                        setTextColor(ContextCompat.getColor(this@StorageManagerActivity, R.color.text_hint))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            marginStart = DesignSystem.dp(this@StorageManagerActivity, 8f)
                        }
                    })
                }

                body.addView(itemRow)
            }

            card.addView(body)
            llFeatureGroupsContainer.addView(card)
        }
    }

    private fun createStatusBadge(text: String, bgColor: Int, textColor: Int): TextView {
        return TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            this.text = text
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textColor)
            val ph = DesignSystem.dp(this@StorageManagerActivity, 8f)
            val pv = DesignSystem.dp(this@StorageManagerActivity, 3f)
            setPadding(ph, pv, ph, pv)
            background = DesignSystem.roundedBox(this@StorageManagerActivity, fillColor = bgColor, cornerRadiusDp = 8f)
        }
    }

    private fun confirmDeleteItem(item: StorageItemEntry) {
        AlertDialog.Builder(this)
            .setTitle("Xóa \"${item.label}\"?")
            .setMessage("Sẽ xóa ${StorageStatsHelper.formatSize(item.bytes)} dữ liệu. Hành động này không thể hoàn tác.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                Thread {
                    val ok = StorageStatsHelper.deleteItem(applicationContext, item.id)
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        Toast.makeText(
                            this,
                            if (ok) "Đã xóa \"${item.label}\"." else "Không thể xóa mục này.",
                            Toast.LENGTH_SHORT
                        ).show()
                        refreshReport()
                    }
                }.start()
            }
            .show()
    }

    private fun confirmDeleteGroup(group: FeatureStorageGroup) {
        AlertDialog.Builder(this)
            .setTitle("Xóa dữ liệu \"${group.name}\"?")
            .setMessage(
                "Sẽ xóa toàn bộ các mục có thể xóa (${StorageStatsHelper.formatSize(group.deletableBytes)}) của tính năng này. Hành động này không thể hoàn tác."
            )
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa nhóm") { _, _ ->
                Thread {
                    val ok = StorageStatsHelper.deleteFeature(applicationContext, group.id)
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        Toast.makeText(
                            this,
                            if (ok) "Đã dọn dẹp dữ liệu \"${group.name}\"." else "Một số mục chưa thể xóa.",
                            Toast.LENGTH_SHORT
                        ).show()
                        refreshReport()
                    }
                }.start()
            }
            .show()
    }

    private fun confirmClearAllDeletable() {
        AlertDialog.Builder(this)
            .setTitle("Dọn dẹp toàn bộ mục có thể xóa?")
            .setMessage("Tất cả dữ liệu có thể xóa của mọi tính năng sẽ bị xóa (các thiết lập được bảo vệ sẽ được giữ lại). Hành động này không thể hoàn tác.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Dọn dẹp") { _, _ ->
                Thread {
                    val cleared = StorageStatsHelper.clearAllDeletable(applicationContext)
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        Toast.makeText(
                            this,
                            if (cleared > 0) "Đã dọn dẹp $cleared mục dữ liệu." else "Không còn dữ liệu nào cần xóa.",
                            Toast.LENGTH_SHORT
                        ).show()
                        refreshReport()
                    }
                }.start()
            }
            .show()
    }
}
