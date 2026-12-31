package com.offlineai.app.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter as AndroidColorMatrixColorFilter
import android.graphics.Paint as AndroidPaint
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.core.i18n.shardyStrings
import com.offlineai.app.core.storage.ActionControlShape
import com.offlineai.app.core.storage.ShardyDesignStyle
import com.offlineai.app.ui.navigation.BottomTab
import com.offlineai.app.ui.theme.GlassStyle
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.ShardySprings
import com.offlineai.app.ui.theme.rememberReduceMotion
import kotlin.math.min
import kotlin.math.roundToInt

// =============================================================================
// 6-LAYER LIQUID GLASS ENGINE (Section 7 of DESIGN.md — Zero Fake Glass)
// 1. Live Clipped Backdrop Blur (RenderEffect.createBlurEffect on API 31+)
// 2. Edge Refraction Lens Warp (AGSL RuntimeShader on API 33+, 8..14dp band)
// 3. Translucent Tint + ColorMatrix Vibrancy (1.28..1.35x) + 2.5% Micro-Noise
// 4. Vertical Refractive Rim (1.25..1.4dp top-bright gradient)
// 5. Top-Half-Only Glossy Specular Highlight (0.24..0.28 -> 0)
// 6. Outer-Only Soft Ambient Shadow (ClipOp.Difference — NEVER bleeds inside!)
// Plus Section 7.6 Lightweight Translucent Fallback (API 26-30 / ≤ 4 GB RAM).
// =============================================================================

private const val AGSL_EDGE_REFRACTION_SHADER = """
uniform shader composable;
uniform float2 resolution;
uniform float cornerRadius;
uniform float bandWidth;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = resolution * 0.5;
    float2 p = fragCoord - halfSize;
    float r = min(cornerRadius, min(halfSize.x, halfSize.y));
    float dist = -sdRoundedBox(p, halfSize, r);
    if (dist > 0.0 && dist < bandWidth) {
        float t = 1.0 - (dist / bandWidth);
        float2 dir = normalize(p + float2(0.0001, 0.0001));
        float lens = t * t * bandWidth * 0.24;
        float2 warped = clamp(fragCoord - dir * lens, float2(0.5), resolution - float2(0.5));
        half4 cR = composable.eval(clamp(warped + dir * 0.6, float2(0.5), resolution - float2(0.5)));
        half4 cG = composable.eval(warped);
        half4 cB = composable.eval(clamp(warped - dir * 0.6, float2(0.5), resolution - float2(0.5)));
        return half4(cR.r, cG.g, cB.b, cG.a);
    }
    return composable.eval(fragCoord);
}
"""

/** Process-cached 64×64 subtle micro-noise texture to prevent gradient banding (0 per-frame allocation). */
private object GlassNoiseTexture {
    val brush: ShaderBrush by lazy {
        val size = 64
        val pixels = IntArray(size * size)
        var seed = 0x51A2D9C3
        for (i in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val v = (seed ushr 24) and 0xFF
            pixels[i] = android.graphics.Color.argb(255, v, v, v)
        }
        val bmp = android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
        ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
}

/**
 * Fast in-place 2-pass separable box blur on a 1/4-resolution ARGB_8888 bitmap.
 * Used ONLY when drawing onto a non-hardware-accelerated software Canvas (e.g., View.draw(softwareCanvas)
 * or headless screenshot capture); real Android 12+ displays use 100% GPU RenderEffect + AGSL.
 */
private fun boxBlurBitmapInPlace(bmp: android.graphics.Bitmap, radius: Int) {
    val w = bmp.width
    val h = bmp.height
    val r = radius.coerceIn(1, 12)
    if (w < 3 || h < 3) return
    val src = IntArray(w * h)
    val tmp = IntArray(w * h)
    bmp.getPixels(src, 0, w, 0, 0, w, h)
    val div = 2 * r + 1

    // Horizontal pass
    for (y in 0 until h) {
        val row = y * w
        var rSum = 0; var gSum = 0; var bSum = 0; var aSum = 0
        for (k in -r..r) {
            val p = src[row + k.coerceIn(0, w - 1)]
            aSum += (p ushr 24) and 0xFF
            rSum += (p ushr 16) and 0xFF
            gSum += (p ushr 8) and 0xFF
            bSum += p and 0xFF
        }
        for (x in 0 until w) {
            tmp[row + x] = ((aSum / div) shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val addP = src[row + (x + r + 1).coerceIn(0, w - 1)]
            val remP = src[row + (x - r).coerceIn(0, w - 1)]
            aSum += ((addP ushr 24) and 0xFF) - ((remP ushr 24) and 0xFF)
            rSum += ((addP ushr 16) and 0xFF) - ((remP ushr 16) and 0xFF)
            gSum += ((addP ushr 8) and 0xFF) - ((remP ushr 8) and 0xFF)
            bSum += (addP and 0xFF) - (remP and 0xFF)
        }
    }
    // Vertical pass
    for (x in 0 until w) {
        var rSum = 0; var gSum = 0; var bSum = 0; var aSum = 0
        for (k in -r..r) {
            val p = tmp[k.coerceIn(0, h - 1) * w + x]
            aSum += (p ushr 24) and 0xFF
            rSum += (p ushr 16) and 0xFF
            gSum += (p ushr 8) and 0xFF
            bSum += p and 0xFF
        }
        for (y in 0 until h) {
            src[y * w + x] = ((aSum / div) shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val addP = tmp[(y + r + 1).coerceIn(0, h - 1) * w + x]
            val remP = tmp[(y - r).coerceIn(0, h - 1) * w + x]
            aSum += ((addP ushr 24) and 0xFF) - ((remP ushr 24) and 0xFF)
            rSum += ((addP ushr 16) and 0xFF) - ((remP ushr 16) and 0xFF)
            gSum += ((addP ushr 8) and 0xFF) - ((remP ushr 8) and 0xFF)
            bSum += (addP and 0xFF) - (remP and 0xFF)
        }
    }
    bmp.setPixels(src, 0, w, 0, 0, w, h)
}

/**
 * Shared live backdrop state for LiquidGlassSurface elements (Floating Bottom Bar, Detached Search,
 * and Settings Miniature Preview). Captures the full-height content layer once per draw pass and
 * notifies lenses synchronously on scroll via NestedScrollConnection with zero recomposition.
 */
@Stable
class ShardyBackdropState(
    val graphicsLayer: GraphicsLayer
) {
    var sourceBoundsInRoot by mutableStateOf(Rect.Zero)
    var dirtyTick by mutableIntStateOf(0)
        private set

    @Volatile
    var hasRecordedHardware: Boolean = false

    @Volatile
    var softwareBlurredBitmap: android.graphics.Bitmap? = null
    internal val softwareScale: Float = 0.25f

    fun notifyBackdropDirty() {
        dirtyTick++
    }

    internal fun obtainSoftwareBitmap(fullWidthPx: Int, fullHeightPx: Int): android.graphics.Bitmap? {
        val sw = (fullWidthPx * softwareScale).roundToInt().coerceAtLeast(8)
        val sh = (fullHeightPx * softwareScale).roundToInt().coerceAtLeast(8)
        val cur = softwareBlurredBitmap
        if (cur != null && !cur.isRecycled && cur.width == sw && cur.height == sh) {
            return cur
        }
        return runCatching {
            android.graphics.Bitmap.createBitmap(sw, sh, android.graphics.Bitmap.Config.ARGB_8888).also {
                softwareBlurredBitmap = it
            }
        }.getOrNull()
    }
}

val LocalGlassBackdropState = staticCompositionLocalOf<ShardyBackdropState?> { null }

@Composable
fun rememberShardyBackdropState(): ShardyBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { ShardyBackdropState(layer) }
}

/**
 * Attaches to the full-height scrollable content layer behind floating Liquid Glass chrome.
 * - On GPU hardware-accelerated Android canvases: records into `state.graphicsLayer` once per frame
 *   for 60fps RenderEffect blur + AGSL edge refraction.
 * - On software canvases (e.g., View.draw(softwareCanvas) / headless tests): captures a reusable
 *   1/4-resolution bitmap + fast 2-pass separable blur so live backdrop blur works everywhere with zero crash.
 */
fun Modifier.shardyGlassBackdropSource(state: ShardyBackdropState): Modifier = composed {
    val nestedConnection = remember(state) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed != Offset.Zero) {
                    state.notifyBackdropDirty()
                }
                return Offset.Zero
            }
        }
    }
    this
        .nestedScroll(nestedConnection)
        .onGloballyPositioned { coords ->
            val bounds = coords.boundsInRoot()
            if (bounds != state.sourceBoundsInRoot) {
                state.sourceBoundsInRoot = bounds
                state.notifyBackdropDirty()
            }
        }
        .drawWithContent {
            val isHw = drawContext.canvas.nativeCanvas.isHardwareAccelerated
            if (size.width > 0f && size.height > 0f && isHw) {
                state.graphicsLayer.record {
                    this@drawWithContent.drawContent()
                }
                state.hasRecordedHardware = true
                drawLayer(state.graphicsLayer)
            } else {
                // Software canvas path: capture reusable 1/4-res blurred snapshot, then draw normally
                if (size.width > 4f && size.height > 4f) {
                    val bmp = state.obtainSoftwareBitmap(size.width.roundToInt(), size.height.roundToInt())
                    if (bmp != null) {
                        bmp.eraseColor(android.graphics.Color.TRANSPARENT)
                        val swCanvas = android.graphics.Canvas(bmp)
                        swCanvas.scale(state.softwareScale, state.softwareScale)
                        val origCanvas = drawContext.canvas
                        drawContext.canvas = androidx.compose.ui.graphics.Canvas(swCanvas)
                        try {
                            drawContent()
                        } finally {
                            drawContext.canvas = origCanvas
                        }
                        boxBlurBitmapInPlace(bmp, radius = 6)
                    }
                }
                drawContent()
            }
        }
}

private fun Outline.toClipPath(): Path = Path().apply {
    when (this@toClipPath) {
        is Outline.Rectangle -> addRect(rect)
        is Outline.Rounded -> addRoundRect(roundRect)
        is Outline.Generic -> addPath(path)
    }
}

/**
 * Unified 6-Layer Liquid Glass Surface (Section 7.2 & 7.6).
 * Shared by ShardyFloatingBottomBar, Detached Round Search Button, and Settings Live Preview.
 * - ZERO Modifier.blur on foreground icons/text.
 * - ZERO Modifier.shadow on translucent fills (outer ambient shadow strictly clipped outside via ClipOp.Difference).
 * - ZERO per-frame allocations (all paints, shaders, and brushes remembered).
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    style: GlassStyle = LocalExtendedColors.current.glassStyle,
    backdropState: ShardyBackdropState? = LocalGlassBackdropState.current,
    blurRadiusDp: Dp = style.blurRadiusBarDp,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    var myBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val widthPx = myBoundsInRoot.width
    val heightPx = myBoundsInRoot.height

    val blurPx = with(density) { blurRadiusDp.toPx().coerceAtLeast(1f) }
    val bandPx = with(density) { style.refractionBandDp.toPx().coerceAtLeast(4f) }
    val rimWidthPx = with(density) { style.rimWidthDp.toPx() }
    val shadowOffsetYPx = with(density) { style.outerShadowOffsetYDp.toPx() }
    val shadowBlurPx = with(density) { style.outerShadowBlurDp.toPx().coerceAtLeast(1f) }

    // Remembered outer-only shadow Paint (zero per-frame allocation)
    val shadowPaint = remember(style.outerShadowAlpha, shadowBlurPx) {
        AndroidPaint().apply {
            isAntiAlias = true
            color = Color.Black.copy(alpha = style.outerShadowAlpha).toArgb()
            maskFilter = BlurMaskFilter(shadowBlurPx, BlurMaskFilter.Blur.NORMAL)
        }
    }

    // Remembered vibrancy Paint for software-canvas blurred backdrop drawing
    val swVibrancyPaint = remember(style.saturationBoost) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG).apply {
            val cm = AndroidColorMatrix().apply { setSaturation(style.saturationBoost) }
            colorFilter = AndroidColorMatrixColorFilter(cm)
        }
    }

    // Remembered Compose RenderEffect: Backdrop Blur + ColorMatrix Saturation Boost + AGSL Edge Refraction (API 33+)
    val backdropRenderEffect = remember(
        style.useLiveBlur,
        style.useEdgeRefraction,
        style.saturationBoost,
        blurPx,
        bandPx,
        widthPx.roundToInt(),
        heightPx.roundToInt()
    ) {
        if (!style.useLiveBlur || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            null
        } else {
            runCatching {
                val blurEffect = AndroidRenderEffect.createBlurEffect(
                    blurPx,
                    blurPx,
                    AndroidShader.TileMode.CLAMP
                )
                val satMatrix = AndroidColorMatrix().apply { setSaturation(style.saturationBoost) }
                val vibrancyEffect = AndroidRenderEffect.createColorFilterEffect(
                    AndroidColorMatrixColorFilter(satMatrix)
                )
                val blurredVibrant = AndroidRenderEffect.createChainEffect(vibrancyEffect, blurEffect)

                val finalEffect = if (
                    style.useEdgeRefraction &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    widthPx >= 8f && heightPx >= 8f
                ) {
                    runCatching {
                        val shader = RuntimeShader(AGSL_EDGE_REFRACTION_SHADER).apply {
                            setFloatUniform("resolution", widthPx, heightPx)
                            setFloatUniform("cornerRadius", min(widthPx, heightPx) * 0.5f)
                            setFloatUniform("bandWidth", bandPx)
                        }
                        val lensEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "composable")
                        AndroidRenderEffect.createChainEffect(lensEffect, blurredVibrant)
                    }.getOrDefault(blurredVibrant)
                } else {
                    blurredVibrant
                }
                finalEffect.asComposeRenderEffect()
            }.getOrNull()
        }
    }

    val rimBrush = remember(style.rimTop, style.rimSide, style.rimBottom) {
        Brush.verticalGradient(
            0.0f to style.rimTop,
            0.46f to style.rimSide,
            1.0f to style.rimBottom
        )
    }

    val specularBrush = remember(style.specularTopAlpha) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = style.specularTopAlpha),
            0.50f to Color.Transparent,
            1.0f to Color.Transparent
        )
    }

    val fallbackBrush = remember(style.fallbackGradientTop, style.fallbackGradientBottom) {
        Brush.verticalGradient(
            listOf(style.fallbackGradientTop, style.fallbackGradientBottom)
        )
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                myBoundsInRoot = coords.boundsInRoot()
            },
        contentAlignment = contentAlignment
    ) {
        // LAYER 6 (Drawn BEHIND glass & strictly OUTSIDE glass silhouette via ClipOp.Difference!)
        Canvas(modifier = Modifier.matchParentSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val outline = shape.createOutline(size, layoutDirection, this)
            val clipShapePath = outline.toClipPath()
            clipPath(path = clipShapePath, clipOp = ClipOp.Difference) {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.save()
                    canvas.nativeCanvas.translate(0f, shadowOffsetYPx)
                    canvas.nativeCanvas.drawPath(clipShapePath.asAndroidPath(), shadowPaint)
                    canvas.nativeCanvas.restore()
                }
            }
        }

        // LAYERS 1 & 2: Live Clipped Backdrop Blur + Vibrancy Saturation + AGSL Edge Refraction
        // (or Section 7.6 Lightweight Translucent Gradient on API 26-30 / ≤ 4 GB RAM)
        if (style.useLiveBlur && backdropState != null && backdropRenderEffect != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        clip = true
                        this.shape = shape
                        this.renderEffect = backdropRenderEffect
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Read dirtyTick inside DrawScope for lockstep 60fps scroll redraws (0 recompositions)
                    @Suppress("UNUSED_VARIABLE")
                    val tick = backdropState.dirtyTick
                    val isHw = drawContext.canvas.nativeCanvas.isHardwareAccelerated
                    if (myBoundsInRoot != Rect.Zero) {
                        val dx = backdropState.sourceBoundsInRoot.left - myBoundsInRoot.left
                        val dy = backdropState.sourceBoundsInRoot.top - myBoundsInRoot.top
                        if (isHw && backdropState.hasRecordedHardware) {
                            translate(left = dx, top = dy) {
                                drawLayer(backdropState.graphicsLayer)
                            }
                        } else {
                            // Software canvas path: draw exact clipped region from 1/4-res blurred backdrop with vibrancy!
                            val swBmp = backdropState.softwareBlurredBitmap
                            if (swBmp != null && !swBmp.isRecycled) {
                                val invScale = 1f / backdropState.softwareScale
                                drawIntoCanvas { canvas ->
                                    val nc = canvas.nativeCanvas
                                    nc.save()
                                    nc.translate(dx, dy)
                                    nc.scale(invScale, invScale)
                                    nc.drawBitmap(swBmp, 0f, 0f, swVibrancyPaint)
                                    nc.restore()
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Section 7.6 Lightweight Fallback: translucent vertical gradient (NOT flat opaque paint!)
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
            ) {
                drawRect(brush = fallbackBrush)
            }
        }

        // LAYERS 3, 4 & 5: Tint + Accent Tint + 2.5% Micro-Noise + Top-Half Specular + Vertical Refractive Rim
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
        ) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val outline = shape.createOutline(size, layoutDirection, this)

            if (style.useLiveBlur) {
                // Layer 3a: Base translucent tint + dark top veil
                drawRect(color = style.tintBase)
                if (style.tintTopOverlay.alpha > 0f) {
                    drawRect(color = style.tintTopOverlay)
                }
            }
            // Layer 3b: Subtle 4..8% accent tint (applied in both live blur and fallback)
            drawRect(color = style.tintAccent)

            // Optional anti-banding 2.5% micro-noise
            if (style.noiseAlpha > 0f) {
                drawRect(brush = GlassNoiseTexture.brush, alpha = style.noiseAlpha)
            }

            // Layer 5: Top-half-only glossy specular highlight
            drawRect(brush = specularBrush)

            // Layer 4: Vertical refractive rim (top bright 0.62..0.72 -> side 0.15 -> bottom 0.10..0.22)
            drawOutline(
                outline = outline,
                brush = rimBrush,
                style = Stroke(width = rimWidthPx)
            )
        }

        // Foreground icons & text — rendered razor-sharp above all glass layers!
        content()
    }
}

/**
 * Adaptive bottom navigation bar matching all 4 final design references:
 * - Liquid Glass: Floating 6-layer Liquid Glass pill + homogeneous Detached Round Glass Search button.
 * - Bento: Soft floating rounded pill + detached Search button.
 * - Pixel: Razor-sharp 4dp floating bar with crisp border + detached sharp Cyan Search button.
 * - Classic: Grounded traditional NavigationBar with inline Search button.
 */
@Composable
fun ShardyFloatingBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onSelectTab: (BottomTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    backdropState: ShardyBackdropState? = LocalGlassBackdropState.current
) {
    val ext = LocalExtendedColors.current
    val strings = shardyStrings()
    val haptic = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val accent = MaterialTheme.colorScheme.primary

    if (ext.designStyle == ShardyDesignStyle.CLASSIC) {
        NavigationBar(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp
        ) {
            tabs.forEach { tab ->
                val isSelected = currentRoute == tab.routePattern
                NavigationBarItem(
                    selected = isSelected,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(tab)
                    },
                    icon = { Icon(imageVector = tab.icon, contentDescription = tab.localizedLabel(strings)) },
                    label = {
                        Text(
                            text = tab.localizedLabel(strings),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = accent,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = ext.textMuted,
                        unselectedTextColor = ext.textMuted
                    )
                )
            }
            NavigationBarItem(
                selected = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenSearch()
                },
                icon = { Icon(Icons.Outlined.Search, contentDescription = strings.navSearch) },
                label = {
                    Text(
                        text = strings.navSearch,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    unselectedIconColor = accent,
                    unselectedTextColor = accent
                )
            )
        }
        return
    }

    val barHeight = 62.dp
    val isGlassStyle = ext.designStyle == ShardyDesignStyle.LIQUID_GLASS
    val isPixel = ext.designStyle == ShardyDesignStyle.PIXEL
    val pillShape = when (ext.designStyle) {
        ShardyDesignStyle.BENTO -> RoundedCornerShape(ext.cardCornerDp)
        ShardyDesignStyle.PIXEL -> RoundedCornerShape(4.dp)
        else -> CircleShape
    }
    val searchShape = when (ext.designStyle) {
        ShardyDesignStyle.BENTO -> RoundedCornerShape(20.dp)
        ShardyDesignStyle.PIXEL -> RoundedCornerShape(4.dp)
        else -> CircleShape
    }

    val tabRowContent: @Composable BoxScope.() -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            tabs.forEach { tab ->
                val isSelected = currentRoute == tab.routePattern
                val label = tab.localizedLabel(strings)
                val pillAlpha by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = ShardySprings.effectsFast(reduceMotion),
                    label = "tab-pill"
                )
                val activeIndicatorColor = if (isGlassStyle) {
                    accent.copy(alpha = (if (ext.isDark) 0.26f else 0.18f) * pillAlpha)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(
                        alpha = (if (ext.isDark) 0.58f else 0.82f) * pillAlpha
                    )
                }
                val unselectedInk = if (isGlassStyle) {
                    if (ext.isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
                } else {
                    ext.textMuted
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(activeIndicatorColor)
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                            contentDescription = label
                        }
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(tab)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = if (isSelected) accent else unselectedInk,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) accent else unselectedInk,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 14.dp, end = 14.dp, bottom = 12.dp, top = 4.dp)
            .height(barHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isGlassStyle) {
            // 6-Layer Liquid Glass Floating Pill Bar
            LiquidGlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = pillShape,
                style = ext.glassStyle,
                backdropState = backdropState,
                blurRadiusDp = ext.glassStyle.blurRadiusBarDp,
                content = tabRowContent
            )

            // 100% Homogeneous Detached Round Glass Search Button (exact same LiquidGlassSurface!)
            LiquidGlassSurface(
                modifier = Modifier
                    .size(barHeight)
                    .semantics {
                        role = Role.Button
                        contentDescription = strings.navSearch
                    }
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenSearch()
                    },
                shape = searchShape,
                style = ext.glassStyle,
                backdropState = backdropState,
                blurRadiusDp = ext.glassStyle.blurRadiusBarDp
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = strings.navSearch,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        } else {
            // Bento (soft light/dark floating bar with live subtle glass) / Pixel (crisp sharp neon border)
            val barFill = when (ext.designStyle) {
                ShardyDesignStyle.BENTO -> if (ext.isDark) Color(0xEB151A28) else Color(0xEBFFFDF9)
                ShardyDesignStyle.PIXEL -> if (ext.isDark) Color(0xFF0E172E) else Color.White
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            val barBorderColor = if (isPixel) accent else ext.cardBorder
            val barBorderWidth = if (isPixel) 1.5.dp else 1.dp

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(barFill, pillShape)
                    .border(barBorderWidth, barBorderColor, pillShape),
                content = tabRowContent
            )

            Box(
                modifier = Modifier
                    .size(barHeight)
                    .clip(searchShape)
                    .background(
                        if (isPixel) accent else barFill,
                        searchShape
                    )
                    .border(barBorderWidth, barBorderColor, searchShape)
                    .semantics {
                        role = Role.Button
                        contentDescription = strings.navSearch
                    }
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenSearch()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = strings.navSearch,
                    tint = if (isPixel) MaterialTheme.colorScheme.onPrimary else accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/**
 * Selectable primary action control honoring user's choice of Button / Switch / Slider
 * (ported from ZedSecure's ConnectButtonStyle / GlassConnect).
 * Engineered for 360dp width + 1.3x large font: non-overlapping horizontal layout with
 * flexible text (`weight(1f)`), fixed-width Switch, and 10dp spacing — ZERO clipping or ellipsis!
 */
@Composable
fun ShardyAdaptivePrimaryControl(
    shapeMode: ActionControlShape,
    label: String,
    icon: ImageVector,
    active: Boolean,
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val haptic = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val layoutDir = LocalLayoutDirection.current
    val controlCorner = if (ext.designStyle == ShardyDesignStyle.PIXEL) 4.dp else 18.dp

    when (shapeMode) {
        ActionControlShape.BUTTON -> {
            GradientActionButton(
                text = label,
                icon = icon,
                onClick = onTrigger,
                modifier = modifier
            )
        }
        ActionControlShape.SWITCH -> {
            val shape = RoundedCornerShape(controlCorner)
            Row(
                modifier = modifier
                    .heightIn(min = 52.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f))
                    .border(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.50f), shape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTrigger()
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = active,
                    onCheckedChange = { onTrigger() },
                    modifier = Modifier.wrapContentWidth(),
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        }
        ActionControlShape.SLIDER -> {
            val thumbSize = 44.dp
            var dragFraction by remember { mutableFloatStateOf(0f) }
            val animatedFrac by animateFloatAsState(
                targetValue = dragFraction,
                animationSpec = ShardySprings.spatialFast(reduceMotion),
                label = "slide-trigger"
            )
            BoxWithConstraints(
                modifier = modifier
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTrigger()
                    }
                    .padding(4.dp)
            ) {
                val density = LocalDensity.current
                val maxTravelPx = with(density) { (maxWidth - thumbSize).toPx().coerceAtLeast(1f) }
                val fillW by animateDpAsState(
                    targetValue = thumbSize + (maxWidth - thumbSize) * animatedFrac,
                    animationSpec = ShardySprings.spatialFast(reduceMotion),
                    label = "slide-fill"
                )
                Box(
                    modifier = Modifier
                        .width(fillW)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(ext.accentBrush)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 48.dp)
                )
                Box(
                    modifier = Modifier
                        .offset {
                            val px = (animatedFrac * maxTravelPx).roundToInt()
                            IntOffset(if (layoutDir == LayoutDirection.Rtl) -px else px, 0)
                        }
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .pointerInput(maxTravelPx, layoutDir) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragFraction >= 0.55f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onTrigger()
                                    }
                                    dragFraction = 0f
                                },
                                onDragCancel = { dragFraction = 0f }
                            ) { _, dragAmount ->
                                val signedDelta = if (layoutDir == LayoutDirection.Rtl) -dragAmount else dragAmount
                                dragFraction = (dragFraction + signedDelta / maxTravelPx).coerceIn(0f, 1f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
