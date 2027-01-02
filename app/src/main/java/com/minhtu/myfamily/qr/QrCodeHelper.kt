package com.minhtu.myfamily.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.graphics.ColorUtils
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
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
import java.util.concurrent.TimeUnit

/**
 * Offline QR decoder (ML Kit primary + multi-pass ZXing fallback) and
 * theme-synced QR renderer powered by ZXing core.
 */
object QrCodeHelper {

    private const val TAG = "QrCodeHelper"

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

    /**
     * Must be called off the main thread.
     * Uses bundled Google ML Kit Barcode Scanning first (handles bank app logos, colored frames,
     * glossy glare, perspective tilt, and EXIF rotation), then falls back to multi-pass ZXing.
     */
    fun decodeQrFromUri(context: Context, uri: Uri): String? {
        val bitmap = loadDecodedBitmap(context, uri, maxDimension = 1600)
        if (bitmap == null) {
            Log.w(TAG, "Failed to load bitmap from uri: $uri")
            return null
        }
        return try {
            decodeWithMlKit(bitmap)
                ?: decodeQrFromBitmapZxing(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeWithMlKit(bitmap: Bitmap): String? {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        val scanner = BarcodeScanning.getClient(options)
        return try {
            val fullImage = InputImage.fromBitmap(bitmap, 0)
            val fullResults = Tasks.await(scanner.process(fullImage), 8, TimeUnit.SECONDS)
            fullResults.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf(String::isNotEmpty) }
                ?.let { return it }

            // Retry with a padded copy (helps when bank screenshots touch the QR quiet zone)
            val padded = addWhiteBorder(bitmap, 48)
            try {
                val paddedImage = InputImage.fromBitmap(padded, 0)
                val paddedResults = Tasks.await(scanner.process(paddedImage), 6, TimeUnit.SECONDS)
                paddedResults.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf(String::isNotEmpty) }
            } finally {
                if (padded !== bitmap) padded.recycle()
            }
        } catch (e: Exception) {
            Log.w(TAG, "ML Kit decode failed, falling back to ZXing", e)
            null
        } finally {
            runCatching { scanner.close() }
        }
    }

    fun decodeQrFromBitmapZxing(bitmap: Bitmap): String? {
        // 1. Full image (original + white border)
        decodeSingleZxing(bitmap)?.let { return it }
        val paddedFull = addWhiteBorder(bitmap, 32)
        try {
            decodeSingleZxing(paddedFull)?.let { return it }
        } finally {
            if (paddedFull !== bitmap) paddedFull.recycle()
        }

        // 2. Targeted crops matching common Vietnamese bank QR layouts
        val w = bitmap.width
        val h = bitmap.height
        if (w >= 200 && h >= 200) {
            val regions = listOf(
                // Center 78%
                floatArrayOf(0.11f, 0.11f, 0.89f, 0.89f),
                // Upper-center (e.g. VPBank screenshot)
                floatArrayOf(0.08f, 0.18f, 0.92f, 0.62f),
                // Lower-center (e.g. VIB card)
                floatArrayOf(0.15f, 0.34f, 0.85f, 0.86f),
                // Tight center 64%
                floatArrayOf(0.18f, 0.18f, 0.82f, 0.82f)
            )
            for (r in regions) {
                val left = (w * r[0]).toInt().coerceIn(0, w - 1)
                val top = (h * r[1]).toInt().coerceIn(0, h - 1)
                val right = (w * r[2]).toInt().coerceIn(left + 1, w)
                val bottom = (h * r[3]).toInt().coerceIn(top + 1, h)
                val cropped = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
                val padded = addWhiteBorder(cropped, 28)
                try {
                    decodeSingleZxing(padded)?.let { return it }
                } finally {
                    if (padded !== cropped) padded.recycle()
                    if (cropped !== bitmap) cropped.recycle()
                }
            }
        }

        return null
    }

    private fun decodeSingleZxing(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)

        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.TRY_HARDER, true)
            put(DecodeHintType.ALSO_INVERTED, true)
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

    private fun addWhiteBorder(source: Bitmap, borderPx: Int): Bitmap {
        val out = Bitmap.createBitmap(
            source.width + borderPx * 2,
            source.height + borderPx * 2,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, borderPx.toFloat(), borderPx.toFloat(), null)
        return out
    }

    fun renderQrBitmap(
        payload: String,
        sizePx: Int,
        fgColor: Int,
        bgColor: Int,
        marginModules: Int = 2,
        config: Bitmap.Config = Bitmap.Config.ARGB_8888,
        centerLogo: Bitmap? = null,
        plateColor: Int = Color.WHITE
    ): Bitmap {
        val errorCorrection = if (centerLogo != null) {
            ErrorCorrectionLevel.H
        } else {
            ErrorCorrectionLevel.M
        }
        val effectiveConfig = if (centerLogo != null || Color.alpha(bgColor) < 255) {
            Bitmap.Config.ARGB_8888
        } else {
            config
        }
        val hints = EnumMap<com.google.zxing.EncodeHintType, Any>(com.google.zxing.EncodeHintType::class.java).apply {
            put(com.google.zxing.EncodeHintType.CHARACTER_SET, "UTF-8")
            put(com.google.zxing.EncodeHintType.ERROR_CORRECTION, errorCorrection)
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
        val bitmap = Bitmap.createBitmap(width, height, effectiveConfig).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
        if (centerLogo != null) {
            val canvas = Canvas(bitmap)
            val plateSize = minOf(width, height) * 0.25f
            val left = (width - plateSize) / 2f
            val top = (height - plateSize) / 2f
            val plateRect = RectF(left, top, left + plateSize, top + plateSize)
            val cornerRadius = plateSize * 0.26f

            val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = plateColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(plateRect, cornerRadius, cornerRadius, platePaint)

            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.setAlphaComponent(fgColor, 40)
                style = Paint.Style.STROKE
                strokeWidth = (plateSize * 0.04f).coerceAtLeast(1.5f)
            }
            canvas.drawRoundRect(plateRect, cornerRadius, cornerRadius, strokePaint)

            val logoPad = plateSize * 0.11f
            val logoRect = RectF(
                plateRect.left + logoPad,
                plateRect.top + logoPad,
                plateRect.right - logoPad,
                plateRect.bottom - logoPad
            )
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(centerLogo, null, logoRect, logoPaint)
        }
        return bitmap
    }

    private fun loadDecodedBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val outW = info.size.width
                    val outH = info.size.height
                    val largest = maxOf(outW, outH)
                    if (largest > maxDimension) {
                        val scale = maxDimension.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (outW * scale).toInt().coerceAtLeast(1),
                            (outH * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "ImageDecoder failed, falling back to BitmapFactory", e)
            }
        }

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
