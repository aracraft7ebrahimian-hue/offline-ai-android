package com.offlineai.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive Spring Motion System (DESIGN.md):
 * - Springs everywhere, zero hardcoded tween() durations.
 * - Spatial springs (bouncy) for position, size, scale, shape.
 * - Effects springs (critically damped, dampingRatio = 1.0f) for color and opacity.
 * - Respects Android's "Remove animations" (ANIMATOR_DURATION_SCALE == 0f).
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale <= 0f
        }.getOrDefault(false)
    }
}

object ShardySprings {
    // Spatial (bouncy) — for position, size, scale, and shape morphing
    fun <T> spatialFast(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.68f, stiffness = 750f)

    fun <T> spatialDefault(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 380f)

    fun <T> spatialSlow(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 200f)

    // Effects (critically damped — never bouncy on alpha/color!)
    fun <T> effectsFast(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 900f)

    fun <T> effectsDefault(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)

    fun <T> effectsSlow(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 220f)
}

/**
 * Immediate (<100ms) spring press scale + tactile haptic feedback on clickable elements.
 */
fun Modifier.expressiveClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    onClick: () -> Unit
): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = ShardySprings.spatialFast(reduceMotion),
        label = "expressive_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.foundation.LocalIndication.current,
            enabled = enabled
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/**
 * Material 3 Expressive shape-morphing loading indicator (DESIGN.md: never circular spinner).
 * Smoothly morphs between organic 4-lobe clover, squircle, and 6-petal scallop using spatial springs.
 * Falls back to a calm static organic shape when "Remove animations" is enabled.
 */
@Composable
fun ShardyMorphLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val reduceMotion = rememberReduceMotion()
    var targetPhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            targetPhase = 0.5f
            return@LaunchedEffect
        }
        var step = 0
        while (true) {
            step = (step + 1) % 3
            targetPhase = step.toFloat()
            delay(520L)
        }
    }

    val morphPhase by animateFloatAsState(
        targetValue = targetPhase,
        animationSpec = ShardySprings.spatialDefault(reduceMotion),
        label = "morph_phase"
    )
    val rotationDeg by animateFloatAsState(
        targetValue = if (reduceMotion) 0f else targetPhase * 60f,
        animationSpec = ShardySprings.spatialSlow(reduceMotion),
        label = "morph_rot"
    )

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val baseR = minOf(cx, cy) * 0.78f
        val lobes = when {
            morphPhase < 0.8f -> 4f
            morphPhase < 1.8f -> 5f
            else -> 6f
        }
        val amp = 0.14f + 0.08f * kotlin.math.abs(sin(morphPhase * PI.toFloat()))
        val path = Path()
        val steps = 48
        for (i in 0..steps) {
            val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
            val r = baseR * (1f + amp * cos(lobes * theta))
            val x = cx + r * cos(theta)
            val y = cy + r * sin(theta)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        rotate(degrees = rotationDeg) {
            drawPath(path = path, color = color)
        }
    }
}

/**
 * Material 3 Expressive Rounded-Square FAB (DESIGN.md: rounded square, not circular; >=56dp touch target).
 */
@Composable
fun ShardyRoundedSquareFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    FloatingActionButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = modifier.size(56.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = containerColor,
        contentColor = contentColor,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
        content = content
    )
}
