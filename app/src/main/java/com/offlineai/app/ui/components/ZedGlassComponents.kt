package com.offlineai.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.core.i18n.shardyStrings
import com.offlineai.app.core.storage.ActionControlShape
import com.offlineai.app.core.storage.ShardyDesignStyle
import com.offlineai.app.ui.navigation.BottomTab
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.ShardySprings
import com.offlineai.app.ui.theme.rememberReduceMotion
import kotlin.math.roundToInt

/**
 * ZedSecure-inspired Liquid Glass specular rim modifier (CluvexStudio/ZedSecure, AGPL-3.0).
 * Renders translucent/frosted chrome with luminous top highlight and crisp bottom rim,
 * automatically reducing visual overhead on ≤ 4 GB RAM devices.
 */
@Composable
fun Modifier.shardyGlassChrome(
    shape: Shape = CircleShape,
    fillOverride: Color? = null,
    elevation: Dp = 10.dp
): Modifier {
    val ext = LocalExtendedColors.current
    val fill = fillOverride ?: ext.glassChrome
    val rimBrush = Brush.verticalGradient(
        colors = listOf(ext.glassRimHi, ext.glassBorder, ext.glassRimLo)
    )
    return this
        .then(if (!ext.isLowRamDevice) Modifier.shadow(elevation, shape, clip = false) else Modifier)
        .clip(shape)
        .background(fill, shape)
        .border(BorderStroke(1.dp, rimBrush), shape)
}

/**
 * Adaptive bottom navigation bar ported from ZedSecure's GlassTabBar + Bento/Pixel/Classic styles:
 * - Liquid Glass / Bento / Pixel: Floating glass pill bar + detached round Search button.
 * - Classic: Grounded traditional NavigationBar with inline Search button.
 */
@Composable
fun ShardyFloatingBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onSelectTab: (BottomTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val strings = shardyStrings()
    val haptic = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()

    if (ext.designStyle == ShardyDesignStyle.CLASSIC) {
        NavigationBar(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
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
                        selectedTextColor = MaterialTheme.colorScheme.primary,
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
                    unselectedIconColor = MaterialTheme.colorScheme.primary,
                    unselectedTextColor = MaterialTheme.colorScheme.primary
                )
            )
        }
        return
    }

    // Floating Glass / Bento / Pixel Bottom Bar + Detached Round Search Button (ZedSecure GlassTabBar)
    val barHeight = 62.dp
    val pillShape = when (ext.designStyle) {
        ShardyDesignStyle.BENTO -> RoundedCornerShape(ext.cardCornerDp)
        else -> CircleShape
    }
    val searchShape = when (ext.designStyle) {
        ShardyDesignStyle.BENTO -> RoundedCornerShape(20.dp)
        else -> CircleShape
    }
    val barFill = when (ext.designStyle) {
        ShardyDesignStyle.LIQUID_GLASS -> ext.glassChrome
        ShardyDesignStyle.BENTO -> MaterialTheme.colorScheme.surfaceContainerHigh
        ShardyDesignStyle.PIXEL -> MaterialTheme.colorScheme.surfaceContainer
        ShardyDesignStyle.CLASSIC -> MaterialTheme.colorScheme.surfaceContainerLow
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
        // Main Floating Pill with 5 Tabs
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(
                    if (ext.designStyle == ShardyDesignStyle.LIQUID_GLASS) {
                        Modifier.shardyGlassChrome(shape = pillShape, fillOverride = barFill, elevation = 12.dp)
                    } else {
                        Modifier
                            .shadow(6.dp, pillShape, clip = false)
                            .clip(pillShape)
                            .background(barFill, pillShape)
                            .border(1.dp, ext.cardBorder, pillShape)
                    }
                )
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
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer.copy(
                                alpha = if (ext.isDark) 0.55f * pillAlpha else 0.78f * pillAlpha
                            )
                        )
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
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else ext.textMuted,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else ext.textMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }

        // Detached Round Glass Search Button (exact ZedSecure GlassTabBar pattern)
        Box(
            modifier = Modifier
                .size(barHeight)
                .then(
                    if (ext.designStyle == ShardyDesignStyle.LIQUID_GLASS) {
                        Modifier.shardyGlassChrome(shape = searchShape, fillOverride = barFill, elevation = 12.dp)
                    } else {
                        Modifier
                            .shadow(6.dp, searchShape, clip = false)
                            .clip(searchShape)
                            .background(barFill, searchShape)
                            .border(1.dp, ext.cardBorder, searchShape)
                    }
                )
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
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Selectable primary action control honoring user's choice of Button / Switch / Slider
 * (ported from ZedSecure's ConnectButtonStyle / GlassConnect).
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
            val shape = RoundedCornerShape(18.dp)
            Row(
                modifier = modifier
                    .height(52.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                    .border(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), shape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTrigger()
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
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
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Switch(
                    checked = active,
                    onCheckedChange = { onTrigger() },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary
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
                        .background(ext.accentBrush.let { it })
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.align(Alignment.Center)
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
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
