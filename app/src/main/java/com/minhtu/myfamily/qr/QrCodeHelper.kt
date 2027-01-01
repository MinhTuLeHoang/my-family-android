package com.minhtu.myfamily.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.core.graphics.ColorUtils
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.minhtu.myfamily.theme.AppTheme
import java.util.EnumMap

/**
 * Offline QR decoder and theme-synced QR renderer powered by ZXing core.
 */
object QrCodeHelper {

    data class QrColorPair(
        val fgColor: Int,
        val bgColor: Int
    )

    /**
     * Computes high-contrast foreground/background colors synced to the active theme
     * so rendered QR codes blend naturally without a jarring white box while remaining
     * instantly scannable by every banking app camera.
     */
    fun computeThemeQrColors(theme: AppTheme): QrColorPair {
        val bg = theme.surfaceSoftColor
        var fg = ColorUtils.blendARGB(theme.primaryColor, Color.BLACK, 0.35f)
        var step = 0
        while (ColorUtils.calculateContrast(fg, bg) < 7.5 && step < 10) {
            fg = ColorUtils.blendARGB(fg, Color.BLACK, 0.18f)
            step++
        }
        return QrColorPair(fgColor = fg, bgColor = bg)
    }

    fun decodeQrFromUri(context: Context, uri: Uri): String? {
        val bitmap = loadScaledBitmap(context, uri, maxDimension = 1600) ?: return null
        return try {
            decodeQrFromBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        // 1. Try full image
        decodeSingle(bitmap)?.let { return it }

        // 2. Try center-cropped 75% (helps when bank app screenshots have decorative frames)
        if (bitmap.width >= 200 && bitmap.height >= 200) {
            val cropW = (bitmap.width * 0.78f).toInt()
            val cropH = (bitmap.height * 0.78f).toInt()
            val x = (bitmap.width - cropW) / 2
            val y = (bitmap.height - cropH) / 2
            val cropped = Bitmap.createBitmap(bitmap, x, y, cropW, cropH)
            try {
                decodeSingle(cropped)?.let { return it }
            } finally {
                if (cropped !== bitmap) cropped.recycle()
            }
        }

        // 3. Try slightly smaller downscale (helps smooth out noisy moire patterns)
        if (bitmap.width > 900 || bitmap.height > 900) {
            val scale = 800f / maxOf(bitmap.width, bitmap.height)
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
            try {
                decodeSingle(scaled)?.let { return it }
            } finally {
                if (scaled !== bitmap) scaled.recycle()
            }
        }

        return null
    }

    private fun decodeSingle(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)

        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.TRY_HARDER, true)
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
        }

        val candidates: List<BinaryBitmap> = listOf(
            BinaryBitmap(HybridBinarizer(source)),
            BinaryBitmap(GlobalHistogramBinarizer(source)),
            BinaryBitmap(HybridBinarizer(source.invert() as LuminanceSource)),
            BinaryBitmap(GlobalHistogramBinarizer(source.invert() as LuminanceSource))
        )

        val reader = MultiFormatReader()
        for (candidate in candidates) {
            try {
                val result = reader.decode(candidate, hints)
                val text = result.text?.trim()
                if (!text.isNullOrEmpty()) return text
            } catch (_: Exception) {
                // Try next binarizer strategy
            } finally {
                reader.reset()
            }
        }
        return null
    }

    fun renderQrBitmap(
        payload: String,
        sizePx: Int,
        fgColor: Int,
        bgColor: Int,
        marginModules: Int = 2,
        config: Bitmap.Config = Bitmap.Config.ARGB_8888
    ): Bitmap {
        val hints = EnumMap<com.google.zxing.EncodeHintType, Any>(com.google.zxing.EncodeHintType::class.java).apply {
            put(com.google.zxing.EncodeHintType.CHARACTER_SET, "UTF-8")
            put(com.google.zxing.EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
            put(com.google.zxing.EncodeHintType.MARGIN, marginModules)
        }
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix.get(x, y)) fgColor else bgColor
            }
        }
        return Bitmap.createBitmap(width, height, config).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    private fun loadScaledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val outW = boundsOpts.outWidth
        val outH = boundsOpts.outHeight
        if (outW <= 0 || outH <= 0) return null

        var sampleSize = 1
        while (maxOf(outW / sampleSize, outH / sampleSize) > maxDimension) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }
}
