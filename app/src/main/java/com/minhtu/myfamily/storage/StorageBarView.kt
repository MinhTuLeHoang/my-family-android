package com.minhtu.myfamily.storage

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.minhtu.myfamily.R

/**
 * Horizontal stacked percentage bar showing storage usage per feature,
 * inspired by the storage breakdown bar in super-god-extension.
 */
class StorageBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class Segment(
        val bytes: Long,
        val color: Int
    )

    private var segments: List<Segment> = emptyList()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.surface_search)
    }
    private val segPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clipPath = Path()
    private val rect = RectF()

    fun setSegments(newSegments: List<Segment>) {
        segments = newSegments.filter { it.bytes > 0L }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val radius = h / 2f
        rect.set(0f, 0f, w, h)
        clipPath.reset()
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRect(rect, trackPaint)

        val total = segments.sumOf { it.bytes }
        if (total > 0L) {
            var left = 0f
            val minVisibleWidth = (4f * resources.displayMetrics.density).coerceAtMost(w / 6f)
            segments.forEachIndexed { idx, seg ->
                val rawWidth = (seg.bytes.toFloat() / total.toFloat()) * w
                val drawWidth = if (idx == segments.lastIndex) {
                    w - left
                } else {
                    rawWidth.coerceAtLeast(minVisibleWidth).coerceAtMost((w - left).coerceAtLeast(0f))
                }
                if (drawWidth > 0f) {
                    segPaint.color = seg.color
                    canvas.drawRect(left, 0f, left + drawWidth, h, segPaint)
                    left += drawWidth
                }
            }
        }
        canvas.restore()
    }
}
