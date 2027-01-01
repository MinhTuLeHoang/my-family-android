package com.minhtu.myfamily.calendar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight, non-blocking festive particle overlay shown only when today is a [SpecialDay].
 * Draws soft snow (Noel), yellow apricot petals (Tết Ta), fireworks sparkles (Tết Tây/Giao thừa),
 * hearts (Valentine/8-3/20-10/Mother's Day/Family Day), lantern glow (Trung Thu/Vu Lan),
 * pumpkins/autumn dots (Halloween), or confetti (20/11, 1/6, national holidays).
 */
class FestiveParticleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private class Particle(
        var x: Float,
        var y: Float,
        var size: Float,
        var speedY: Float,
        var swayAmp: Float,
        var swayPhase: Float,
        var color: Int,
        var alpha: Int,
        var rotation: Float,
        var rotSpeed: Float
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val heartPath = Path()
    private val particles = mutableListOf<Particle>()
    private var style: FestiveParticleStyle? = null
    private var running = false
    private var lastTimeMs = 0L

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun start(particleStyle: FestiveParticleStyle) {
        style = particleStyle
        particles.clear()
        running = true
        visibility = VISIBLE
        lastTimeMs = System.currentTimeMillis()
        if (width > 0 && height > 0) {
            seedParticles(width, height, particleStyle)
        }
        postInvalidateOnAnimation()
    }

    fun stop() {
        running = false
        style = null
        particles.clear()
        visibility = GONE
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val currentStyle = style
        if (running && currentStyle != null && w > 0 && h > 0 && particles.isEmpty()) {
            seedParticles(w, h, currentStyle)
        }
    }

    override fun onDetachedFromWindow() {
        running = false
        super.onDetachedFromWindow()
    }

    private fun seedParticles(w: Int, h: Int, s: FestiveParticleStyle) {
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val palette = when (s) {
            FestiveParticleStyle.SNOW -> intArrayOf(
                Color.parseColor("#FFFFFF"),
                Color.parseColor("#E3F2FD"),
                Color.parseColor("#FFCDD2")
            )
            FestiveParticleStyle.FIREWORKS -> intArrayOf(
                Color.parseColor("#FFB300"),
                Color.parseColor("#FF7043"),
                Color.parseColor("#E53935"),
                Color.parseColor("#FFD54F")
            )
            FestiveParticleStyle.BLOSSOM -> intArrayOf(
                Color.parseColor("#FFC107"),
                Color.parseColor("#FFD54F"),
                Color.parseColor("#FF8F00"),
                Color.parseColor("#E53935")
            )
            FestiveParticleStyle.HEARTS -> intArrayOf(
                Color.parseColor("#EC407A"),
                Color.parseColor("#F48FB1"),
                Color.parseColor("#E91E63"),
                Color.parseColor("#FF80AB")
            )
            FestiveParticleStyle.LANTERN_GLOW -> intArrayOf(
                Color.parseColor("#FFB300"),
                Color.parseColor("#FFE082"),
                Color.parseColor("#FF7043")
            )
            FestiveParticleStyle.PUMPKIN -> intArrayOf(
                Color.parseColor("#FB8C00"),
                Color.parseColor("#FFA726"),
                Color.parseColor("#8D6E63")
            )
            FestiveParticleStyle.CONFETTI -> intArrayOf(
                Color.parseColor("#E53935"),
                Color.parseColor("#FFB300"),
                Color.parseColor("#1E88E5"),
                Color.parseColor("#43A047")
            )
        }

        val count = 20
        val rand = Random(System.currentTimeMillis())
        for (i in 0 until count) {
            particles.add(
                Particle(
                    x = rand.nextFloat() * w,
                    y = rand.nextFloat() * h,
                    size = (3.5f + rand.nextFloat() * 4.5f) * density,
                    speedY = (20f + rand.nextFloat() * 34f) * density,
                    swayAmp = (10f + rand.nextFloat() * 18f) * density,
                    swayPhase = rand.nextFloat() * 6.28f,
                    color = palette[i % palette.size],
                    alpha = 110 + rand.nextInt(100),
                    rotation = rand.nextFloat() * 360f,
                    rotSpeed = (rand.nextFloat() - 0.5f) * 90f
                )
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val currentStyle = style ?: return
        if (!running || width <= 0 || height <= 0) return

        val now = System.currentTimeMillis()
        val dt = ((now - lastTimeMs).coerceIn(0L, 64L)) / 1000f
        lastTimeMs = now

        val w = width.toFloat()
        val h = height.toFloat()

        for (p in particles) {
            p.y += p.speedY * dt
            p.swayPhase += dt * 1.8f
            p.rotation += p.rotSpeed * dt
            if (p.y - p.size > h) {
                p.y = -p.size
                p.x = Random.nextFloat() * w
            }

            val drawX = p.x + sin(p.swayPhase) * p.swayAmp
            paint.color = p.color
            paint.alpha = p.alpha

            canvas.save()
            canvas.translate(drawX, p.y)
            canvas.rotate(p.rotation)

            when (currentStyle) {
                FestiveParticleStyle.SNOW,
                FestiveParticleStyle.LANTERN_GLOW -> {
                    canvas.drawCircle(0f, 0f, p.size * 0.55f, paint)
                }

                FestiveParticleStyle.BLOSSOM,
                FestiveParticleStyle.PUMPKIN -> {
                    canvas.drawOval(-p.size * 0.65f, -p.size * 0.42f, p.size * 0.65f, p.size * 0.42f, paint)
                }

                FestiveParticleStyle.CONFETTI -> {
                    canvas.drawRect(-p.size * 0.6f, -p.size * 0.3f, p.size * 0.6f, p.size * 0.3f, paint)
                }

                FestiveParticleStyle.FIREWORKS -> {
                    val r = p.size * 0.7f
                    paint.strokeWidth = p.size * 0.28f
                    canvas.drawLine(-r, 0f, r, 0f, paint)
                    canvas.drawLine(0f, -r, 0f, r, paint)
                }

                FestiveParticleStyle.HEARTS -> {
                    val s = p.size * 0.55f
                    heartPath.reset()
                    heartPath.moveTo(0f, s)
                    heartPath.cubicTo(-s * 1.5f, 0f, -s * 1.2f, -s * 1.3f, 0f, -s * 0.4f)
                    heartPath.cubicTo(s * 1.2f, -s * 1.3f, s * 1.5f, 0f, 0f, s)
                    canvas.drawPath(heartPath, paint)
                }
            }
            canvas.restore()
        }

        if (running) {
            postInvalidateOnAnimation()
        }
    }
}
