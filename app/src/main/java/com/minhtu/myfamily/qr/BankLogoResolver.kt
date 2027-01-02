package com.minhtu.myfamily.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.minhtu.myfamily.R
import java.util.Locale

/**
 * Resolves 1:1 bank and e-wallet logos.
 * Hardcoded priority: if custom label (lowercased & trimmed) equals "zalopay" or "momo",
 * always show the corresponding e-wallet logo regardless of the underlying bank account.
 */
object BankLogoResolver {

    const val KEY_ZALOPAY = "zalopay"
    const val KEY_MOMO = "momo"

    fun resolveLogoKey(
        label: String?,
        bankBin: String? = null,
        bankCode: String? = null,
        bankName: String? = null
    ): String? {
        val normalizedLabel = label?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (normalizedLabel == KEY_ZALOPAY) return KEY_ZALOPAY
        if (normalizedLabel == KEY_MOMO) return KEY_MOMO

        val byBin = VietnameseBankDirectory.findByBin(bankBin)
        if (byBin != null) {
            return byBin.shortCode.lowercase(Locale.ROOT)
        }

        val cleanCode = bankCode?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (cleanCode.isNotEmpty() && logoResByKey.containsKey(cleanCode)) {
            return cleanCode
        }

        val cleanName = bankName?.trim().orEmpty()
        if (cleanName.isNotEmpty()) {
            val matched = VietnameseBankDirectory.banks.firstOrNull {
                it.displayName.equals(cleanName, ignoreCase = true) ||
                    it.shortCode.equals(cleanName, ignoreCase = true)
            }
            if (matched != null) {
                return matched.shortCode.lowercase(Locale.ROOT)
            }
        }
        return cleanCode.takeIf { it.isNotEmpty() }
    }

    private val logoResByKey: Map<String, Int> = mapOf(
        KEY_ZALOPAY to R.drawable.logo_wallet_zalopay,
        KEY_MOMO to R.drawable.logo_wallet_momo,
        "tcb" to R.drawable.logo_bank_tcb,
        "vcb" to R.drawable.logo_bank_vcb,
        "mb" to R.drawable.logo_bank_mb,
        "ctg" to R.drawable.logo_bank_ctg,
        "bidv" to R.drawable.logo_bank_bidv,
        "acb" to R.drawable.logo_bank_acb,
        "tpb" to R.drawable.logo_bank_tpb,
        "vpb" to R.drawable.logo_bank_vpb,
        "stb" to R.drawable.logo_bank_stb,
        "hdb" to R.drawable.logo_bank_hdb,
        "vib" to R.drawable.logo_bank_vib,
        "ocb" to R.drawable.logo_bank_ocb,
        "msb" to R.drawable.logo_bank_msb,
        "shb" to R.drawable.logo_bank_shb,
        "eib" to R.drawable.logo_bank_eib,
        "vba" to R.drawable.logo_bank_vba,
        "shbvn" to R.drawable.logo_bank_shbvn,
        "bvb" to R.drawable.logo_bank_bvb,
        "lpb" to R.drawable.logo_bank_lpb,
        "scb" to R.drawable.logo_bank_scb,
        "bvbank" to R.drawable.logo_bank_baoviet,
        "ojb" to R.drawable.logo_bank_ojb,
        "abb" to R.drawable.logo_bank_abb,
        "nab" to R.drawable.logo_bank_nab,
        "ncb" to R.drawable.logo_bank_ncb,
        "seab" to R.drawable.logo_bank_seab,
        "bab" to R.drawable.logo_bank_bab,
        "klb" to R.drawable.logo_bank_klb,
        "vab" to R.drawable.logo_bank_vab,
        "vietbank" to R.drawable.logo_bank_vietbank
    )

    @DrawableRes
    fun resolveLogoRes(item: BankQrItem): Int? {
        val key = resolveLogoKey(
            label = item.label,
            bankBin = item.bankBin,
            bankCode = item.bankCode,
            bankName = item.bankName
        ) ?: return null
        return logoResByKey[key]
    }

    fun applyLogoToImageView(
        imageView: ImageView,
        item: BankQrItem,
        fallbackColor: Int,
        sizePx: Int = 96
    ) {
        val resId = resolveLogoRes(item)
        if (resId != null) {
            imageView.setImageResource(resId)
        } else {
            val fallback = createFallbackSquareBitmap(
                shortCode = item.bankCode.take(4).ifBlank { "QR" },
                bgColor = runCatching { Color.parseColor(item.brandColorHex) }
                    .getOrDefault(fallbackColor),
                sizePx = sizePx
            )
            imageView.setImageBitmap(fallback)
        }
    }

    /**
     * Renders a crisp 1:1 square logo bitmap for RemoteViews widgets (optionally framed with
     * a rounded selection ring and dimmed alpha for inactive badges).
     */
    fun renderSquareLogoBitmap(
        context: Context,
        item: BankQrItem,
        sizePx: Int = 80,
        fallbackColor: Int,
        ringColor: Int? = null,
        ringWidthPx: Float = 5f,
        alpha: Int = 255
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val pad = if (ringColor != null) (ringWidthPx + 3f).toInt() else 2

        if (ringColor != null) {
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ringColor
                style = Paint.Style.STROKE
                strokeWidth = ringWidthPx
            }
            val inset = ringWidthPx / 2f
            val r = sizePx * 0.24f
            canvas.drawRoundRect(
                RectF(inset, inset, sizePx - inset, sizePx - inset),
                r,
                r,
                ringPaint
            )
        }

        val resId = resolveLogoRes(item)
        val drawable = resId?.let { ContextCompat.getDrawable(context, it)?.mutate() }
        if (drawable != null) {
            drawable.alpha = alpha
            drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
            drawable.draw(canvas)
        } else {
            val innerSize = (sizePx - pad * 2).coerceAtLeast(16)
            val fallback = createFallbackSquareBitmap(
                shortCode = item.bankCode.take(4).ifBlank { "QR" },
                bgColor = runCatching { Color.parseColor(item.brandColorHex) }
                    .getOrDefault(fallbackColor),
                sizePx = innerSize,
                alpha = alpha
            )
            canvas.drawBitmap(fallback, pad.toFloat(), pad.toFloat(), null)
        }
        return out
    }

    private fun createFallbackSquareBitmap(
        shortCode: String,
        bgColor: Int,
        sizePx: Int,
        alpha: Int = 255
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            this.alpha = alpha
        }
        val radius = sizePx * 0.2f
        canvas.drawRoundRect(
            RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()),
            radius,
            radius,
            bgPaint
        )
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.alpha = alpha
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = sizePx * when {
                shortCode.length >= 4 -> 0.26f
                shortCode.length == 3 -> 0.30f
                else -> 0.35f
            }
        }
        val yOffset = (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(shortCode, sizePx / 2f, sizePx / 2f - yOffset, textPaint)
        return bmp
    }
}
