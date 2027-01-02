package com.minhtu.myfamily.qr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.minhtu.myfamily.R
import com.minhtu.myfamily.theme.ThemeManager
import com.minhtu.myfamily.ui.design.DesignSystem

/**
 * Transparent floating popup launched directly from the 4x2 home screen QR widget.
 * Displays the enlarged theme-synced QR right over the home screen wallpaper without
 * opening the main app, and dismisses back to the home screen on tap outside / close.
 */
class BankQrPopupActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_QR_ID = "extra_popup_qr_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val qrId = intent.getStringExtra(EXTRA_QR_ID)
        val db = BankQrDbHelper.getInstance(this)
        val allItems = db.getAll()
        val item = (if (!qrId.isNullOrBlank()) allItems.firstOrNull { it.id == qrId } else null)
            ?: allItems.firstOrNull { it.isDefault }
            ?: allItems.firstOrNull()

        if (item == null) {
            finish()
            return
        }

        val ctx = this@BankQrPopupActivity
        val activeTheme = ThemeManager.getActiveTheme(ctx)
        val qrColors = QrCodeHelper.computeThemeQrColors(activeTheme)

        val backdrop = FrameLayout(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { finish() }
        }

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val pad = DesignSystem.dp(ctx, 22f)
            setPadding(pad, pad, pad, DesignSystem.dp(ctx, 18f))
            isClickable = true
            isFocusable = true
            background = DesignSystem.roundedBox(
                context = ctx,
                fillColor = ContextCompat.getColor(ctx, R.color.surface_card),
                strokeColor = activeTheme.borderColor,
                strokeWidthDp = 1f,
                cornerRadiusDp = 28f
            )
            elevation = DesignSystem.dp(ctx, 10f).toFloat()
            val hMargin = DesignSystem.dp(ctx, 28f)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                leftMargin = hMargin
                rightMargin = hMargin
            }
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
                bottomMargin = DesignSystem.dp(ctx, 14f)
            }
        }
        headerRow.addView(TextView(ctx).apply {
            val size = DesignSystem.dp(ctx, 36f)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = DesignSystem.dp(ctx, 10f)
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
        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        val displayTitle = item.label.ifBlank { item.bankName.ifBlank { "Mã QR nhận tiền" } }
        titleCol.addView(TextView(ctx).apply {
            text = displayTitle
            textSize = 18.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
        })
        if (item.label.isNotBlank() && item.bankName.isNotBlank()) {
            titleCol.addView(TextView(ctx).apply {
                text = item.bankName
                textSize = 12f
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
            })
        }
        headerRow.addView(titleCol)
        card.addView(headerRow)

        val ivLarge = ImageView(ctx).apply {
            val size = DesignSystem.dp(ctx, 248f)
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
        card.addView(ivLarge)

        if (item.accountNumber.isNotBlank()) {
            card.addView(TextView(ctx).apply {
                text = item.accountNumber
                textSize = 17.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                setPadding(0, DesignSystem.dp(ctx, 14f), 0, 0)
            })
        }
        if (item.accountName.isNotBlank()) {
            card.addView(TextView(ctx).apply {
                text = item.accountName
                textSize = 13f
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
            setOnClickListener { finish() }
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
        card.addView(actionsRow)

        backdrop.addView(card)
        setContentView(backdrop)
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, android.R.anim.fade_out)
    }
}
