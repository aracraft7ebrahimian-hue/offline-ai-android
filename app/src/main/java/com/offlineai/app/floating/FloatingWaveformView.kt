package com.offlineai.app.floating

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * Ultra-lightweight custom Android View for live audio waveform inside the Wispr Flow
 * Liquid Glass recording pill (symmetric tapered envelope fading smoothly toward both edges).
 */
class FloatingWaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val barCount = 19
    private val amplitudes = FloatArray(barCount) { 0.18f }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val barRect = RectF()
    private var accentStart: Int = Color.parseColor("#00E5C4")
    private var accentEnd: Int = Color.parseColor("#38BDF8")

    fun setAccentColors(startColor: Int, endColor: Int) {
        accentStart = startColor
        accentEnd = endColor
        rebuildShader(width)
        postInvalidate()
    }

    private fun rebuildShader(w: Int) {
        if (w > 0) {
            paint.shader = LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(accentEnd, accentStart, accentEnd),
                null,
                Shader.TileMode.CLAMP
            )
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShader(w)
    }

    fun pushAmplitude(amp: Float) {
        val clamped = amp.coerceIn(0.10f, 1.0f)
        for (i in 0 until barCount - 1) {
            amplitudes[i] = amplitudes[i + 1]
        }
        amplitudes[barCount - 1] = clamped
        postInvalidateOnAnimation()
    }

    fun reset() {
        amplitudes.fill(0.18f)
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val step = w / barCount
        val barWidth = max(3f, step * 0.44f)
        val radius = barWidth / 2f
        val centerY = h / 2f

        for (i in 0 until barCount) {
            // Smooth bell envelope so center bars peak while outer bars taper off like Ref 4
            val t = (i + 0.5f) / barCount.toFloat()
            val env = sin(PI * t).toFloat().coerceIn(0.22f, 1.0f)
            val barH = max(barWidth, h * 0.90f * amplitudes[i] * env)
            val left = i * step + (step - barWidth) / 2f
            paint.alpha = (255 * (0.35f + 0.65f * env)).toInt().coerceIn(70, 255)
            barRect.set(left, centerY - barH / 2f, left + barWidth, centerY + barH / 2f)
            canvas.drawRoundRect(barRect, radius, radius, paint)
        }
        paint.alpha = 255
    }
}
