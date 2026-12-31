package com.offlineai.app.floating

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.offlineai.app.R
import kotlin.math.min

/**
 * Pure circular Liquid Glass floating icon (Section 5, Section 7.5, and Floating Icon Square Fix).
 *
 * Guarantees:
 * - ZERO rectangular background, card, frame, or clipped square elevation shadow.
 * - Every pixel outside the exact anti-aliased circle has alpha == 0 on Light, Dark, and Colorful backdrops.
 * - Renders Liquid Glass translucent sphere + centered circular Shardy logo + top-half glossy specular
 *   highlight + circular vertical refractive rim tinted with the user's active Shardy Accent.
 * - Zero per-frame Shader/Path allocations (all rebuilt strictly on size/theme change).
 */
class LiquidGlassFloatingIconView(context: Context) : View(context) {

    private var accentStart: Int = Color.parseColor("#00D4FF")
    private var accentEnd: Int = Color.parseColor("#8B5CF6")
    private var isDarkSurface: Boolean = true
    private var crossWindowBlurActive: Boolean = false
    private var bubbleAlpha: Float = 0.96f
    private var ringState: RingState = RingState.IDLE
    private var pulsePhase: Float = 0f

    enum class RingState { IDLE, RECORDING, PROCESSING }

    private val clipPath = Path()
    private val circleRect = RectF()
    private val logoRect = RectF()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val accentTintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pulseRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private var cachedLogoBitmap: Bitmap? = null
    private var cachedSize: Int = 0

    init {
        setBackgroundColor(Color.TRANSPARENT)
        elevation = 0f
        setWillNotDraw(false)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        clipToOutline = true
    }

    fun configure(
        accentStartArgb: Int,
        accentEndArgb: Int,
        isDark: Boolean,
        useLiveBlurTint: Boolean,
        opacity: Float
    ) {
        accentStart = accentStartArgb
        accentEnd = accentEndArgb
        isDarkSurface = isDark
        crossWindowBlurActive = useLiveBlurTint
        bubbleAlpha = opacity.coerceIn(0.45f, 1.0f)
        rebuildShaders(width, height)
        invalidate()
    }

    fun setRingState(state: RingState, phase: Float = 0f) {
        ringState = state
        pulsePhase = phase
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShaders(w, h)
        prepareLogoBitmap(min(w, h))
    }

    private fun prepareLogoBitmap(sizePx: Int) {
        if (sizePx <= 4 || sizePx == cachedSize) return
        cachedSize = sizePx
        val d: Drawable = ContextCompat.getDrawable(context, R.drawable.shardy_logo_circle) ?: return
        val insetSize = (sizePx * 0.78f).toInt().coerceAtLeast(8)
        val bmp = Bitmap.createBitmap(insetSize, insetSize, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, insetSize, insetSize)
        d.draw(c)
        cachedLogoBitmap?.recycle()
        cachedLogoBitmap = bmp
    }

    private fun rebuildShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val d = min(w, h).toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val radius = d / 2f - 0.5f

        clipPath.reset()
        clipPath.addCircle(cx, cy, radius, Path.Direction.CW)
        circleRect.set(cx - radius, cy - radius, cx + radius, cy + radius)

        val logoR = radius * 0.78f
        logoRect.set(cx - logoR, cy - logoR, cx + logoR, cy + logoR)

        val density = resources.displayMetrics.density
        rimPaint.strokeWidth = 1.35f * density
        pulseRingPaint.strokeWidth = 2.2f * density

        val aScale = bubbleAlpha
        fillPaint.shader = if (crossWindowBlurActive) {
            if (isDarkSurface) {
                LinearGradient(
                    0f, cy - radius, 0f, cy + radius,
                    intArrayOf(
                        argb(0.24f * aScale, 14, 18, 28),
                        argb(0.32f * aScale, 10, 14, 24)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    0f, cy - radius, 0f, cy + radius,
                    intArrayOf(
                        argb(0.28f * aScale, 255, 255, 255),
                        argb(0.18f * aScale, 255, 255, 255)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        } else {
            // Section 7.6 Lightweight Translucent Glass Fallback (still clearly glass, NEVER opaque flat square!)
            if (isDarkSurface) {
                LinearGradient(
                    0f, cy - radius, 0f, cy + radius,
                    intArrayOf(
                        argb(0.72f * aScale, 28, 28, 34),
                        argb(0.58f * aScale, 28, 28, 34)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    0f, cy - radius, 0f, cy + radius,
                    intArrayOf(
                        argb(0.64f * aScale, 255, 255, 255),
                        argb(0.42f * aScale, 255, 255, 255)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        }

        accentTintPaint.color = withAlpha(accentStart, (0.09f * aScale * 255).toInt())

        // Layer 5: Top-half-only glossy specular highlight
        specularPaint.shader = LinearGradient(
            0f, cy - radius, 0f, cy,
            intArrayOf(
                argb(0.30f * aScale, 255, 255, 255),
                Color.TRANSPARENT
            ),
            null,
            Shader.TileMode.CLAMP
        )

        // Layer 4: Vertical circular refractive rim (top bright 0.70 -> mid 0.20 -> bottom accent/white 0.24)
        rimPaint.shader = LinearGradient(
            0f, cy - radius, 0f, cy + radius,
            intArrayOf(
                argb(0.72f * aScale, 255, 255, 255),
                withAlpha(accentStart, (0.34f * aScale * 255).toInt()),
                argb(0.20f * aScale, 255, 255, 255)
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        val save = canvas.save()
        // Strict circular clip: EVERY pixel outside the circle is guaranteed alpha == 0!
        canvas.clipPath(clipPath)

        // 1. Translucent Liquid Glass disc + subtle accent tint
        canvas.drawPath(clipPath, fillPaint)
        canvas.drawPath(clipPath, accentTintPaint)

        // 2. Crisp centered Shardy emblem inside circular glass
        cachedLogoBitmap?.let { bmp ->
            bitmapPaint.alpha = (bubbleAlpha * 255).toInt().coerceIn(80, 255)
            canvas.drawBitmap(bmp, null, logoRect, bitmapPaint)
        }

        // 3. Layer 5: Top-half glossy specular sheen
        canvas.drawRect(
            circleRect.left,
            circleRect.top,
            circleRect.right,
            circleRect.centerY(),
            specularPaint
        )

        // 4. Layer 4: Circular vertical refractive rim
        val inset = rimPaint.strokeWidth / 2f
        canvas.drawCircle(
            circleRect.centerX(),
            circleRect.centerY(),
            (circleRect.width() / 2f - inset).coerceAtLeast(1f),
            rimPaint
        )

        // 5. Distinct Recording / Processing state ring strictly inside circular boundary
        if (ringState != RingState.IDLE) {
            val ringColor = if (ringState == RingState.RECORDING) accentStart else accentEnd
            val alpha = ((0.55f + 0.45f * pulsePhase) * 255).toInt().coerceIn(80, 255)
            pulseRingPaint.color = withAlpha(ringColor, alpha)
            val pInset = pulseRingPaint.strokeWidth / 2f + 1f
            canvas.drawCircle(
                circleRect.centerX(),
                circleRect.centerY(),
                (circleRect.width() / 2f - pInset).coerceAtLeast(1f),
                pulseRingPaint
            )
        }

        canvas.restoreToCount(save)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cachedLogoBitmap?.recycle()
        cachedLogoBitmap = null
        cachedSize = 0
    }

    private fun argb(alpha: Float, r: Int, g: Int, b: Int): Int =
        Color.argb((alpha.coerceIn(0f, 1f) * 255f).toInt(), r, g, b)

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}

/**
 * Single ultra-slim Wispr Flow Liquid Glass Recording Capsule (46–48dp tall, Section 5 & 7.5).
 * Replaces the old two-stacked dark opaque bars with ONE delicate refractive glass pill:
 * - Zero rectangular shadow bleeding through glass (elevation = 0f).
 * - Exact vertical translucent glass tint + 6% accent tint + top-half specular highlight +
 *   vertical refractive rim (top bright 0.68 -> side 0.16 -> bottom 0.14).
 */
class LiquidGlassPillContainer(context: Context) : LinearLayout(context) {

    private var accentColor: Int = Color.parseColor("#00D4FF")
    private var isDarkSurface: Boolean = true
    private var crossWindowBlurActive: Boolean = false

    private val pillRect = RectF()
    private val pillPath = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    init {
        orientation = HORIZONTAL
        setBackgroundColor(Color.TRANSPARENT)
        elevation = 0f
        setWillNotDraw(false)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val r = view.height / 2f
                outline.setRoundRect(0, 0, view.width, view.height, r)
            }
        }
        clipToOutline = true
    }

    fun configureGlass(accentArgb: Int, isDark: Boolean, useLiveBlurTint: Boolean) {
        accentColor = accentArgb
        isDarkSurface = isDark
        crossWindowBlurActive = useLiveBlurTint
        rebuildShaders(width, height)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShaders(w, h)
    }

    private fun rebuildShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val r = h / 2f
        val density = resources.displayMetrics.density
        rimPaint.strokeWidth = 1.3f * density

        pillRect.set(0f, 0f, w.toFloat(), h.toFloat())
        pillPath.reset()
        pillPath.addRoundRect(pillRect, r, r, Path.Direction.CW)

        fillPaint.shader = if (crossWindowBlurActive) {
            if (isDarkSurface) {
                LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(
                        Color.argb(68, 12, 16, 26),
                        Color.argb(82, 8, 12, 22)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(
                        Color.argb(72, 255, 255, 255),
                        Color.argb(46, 255, 255, 255)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        } else {
            // Section 7.6 Lightweight Translucent Glass Fallback
            if (isDarkSurface) {
                LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(
                        Color.argb(184, 28, 28, 34),
                        Color.argb(152, 28, 28, 34)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(
                        Color.argb(166, 255, 255, 255),
                        Color.argb(112, 255, 255, 255)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        }

        accentPaint.color = Color.argb(16, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))

        // Layer 5: Top-half-only glossy specular highlight
        specularPaint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.50f,
            intArrayOf(
                Color.argb(if (isDarkSurface) 62 else 74, 255, 255, 255),
                Color.TRANSPARENT
            ),
            null,
            Shader.TileMode.CLAMP
        )

        // Layer 4: Vertical refractive rim (top 0.68 -> side 0.16 -> bottom 0.14)
        rimPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.argb(174, 255, 255, 255),
                Color.argb(42, 255, 255, 255),
                Color.argb(36, 255, 255, 255)
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        val save = canvas.save()
        canvas.clipPath(pillPath)

        canvas.drawPath(pillPath, fillPaint)
        canvas.drawPath(pillPath, accentPaint)
        canvas.drawRect(0f, 0f, width.toFloat(), height * 0.50f, specularPaint)

        val inset = rimPaint.strokeWidth / 2f
        val r = (height / 2f - inset).coerceAtLeast(1f)
        canvas.drawRoundRect(
            inset, inset, width - inset, height - inset,
            r, r, rimPaint
        )
        canvas.restoreToCount(save)
    }
}
