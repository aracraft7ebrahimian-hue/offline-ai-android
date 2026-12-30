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
import kotlin.math.max

/**
 * Ultra-lightweight custom Android View for live audio waveform inside the floating voice bubble.
 */
class FloatingWaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val barCount = 12
    private val amplitudes = FloatArray(barCount) { 0.14f }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val barRect = RectF()
    private var accentStart: Int = Color.parseColor("#00E5C4")
    private var accentEnd: Int = Color.parseColor("#22D3EE")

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
                intArrayOf(accentStart, accentEnd, accentStart),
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
        val clamped = amp.coerceIn(0.08f, 1.0f)
        for (i in 0 until barCount - 1) {
            amplitudes[i] = amplitudes[i + 1]
        }
        amplitudes[barCount - 1] = clamped
        postInvalidateOnAnimation()
    }

    fun reset() {
        amplitudes.fill(0.14f)
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val step = w / barCount
        val barWidth = max(4f, step * 0.54f)
        val radius = barWidth / 2f
        val centerY = h / 2f

        for (i in 0 until barCount) {
            val barH = max(barWidth, h * 0.88f * amplitudes[i])
            val left = i * step + (step - barWidth) / 2f
            barRect.set(left, centerY - barH / 2f, left + barWidth, centerY + barH / 2f)
            canvas.drawRoundRect(barRect, radius, radius, paint)
        }
    }
}
