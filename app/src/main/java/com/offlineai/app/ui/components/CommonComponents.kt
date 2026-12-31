package com.offlineai.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import com.offlineai.app.ui.theme.BrandBlue
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandGradientHorizontal
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.ShardySprings
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning
import com.offlineai.app.ui.theme.expressiveClickable
import com.offlineai.app.ui.theme.rememberReduceMotion

@Composable
fun ModernCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Dp.Unspecified,
    highlightBorder: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    val extended = LocalExtendedColors.current
    val resolvedCorner = if (cornerRadius == Dp.Unspecified) extended.cardCornerDp else cornerRadius
    val shape = RoundedCornerShape(resolvedCorner)
    val border = if (highlightBorder) {
        BorderStroke(1.3.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, extended.cardBorder)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.expressiveClickable(onClick = onClick) else Modifier),
        shape = shape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = border
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

/**
 * Glassmorphic hero surface strictly for Hero Cards over dark Aurora backdrop (DESIGN.md),
 * automatically falling back to clean elevated container on Light themes.
 */
@Composable
fun ShardyGlassHeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable () -> Unit
) {
    val extended = LocalExtendedColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (extended.isDark) {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainer,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerLowest,
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
            )
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.25.dp,
                brush = if (extended.isDark) extended.accentBrush else Brush.horizontalGradient(
                    listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                ),
                shape = shape
            )
            .then(if (onClick != null) Modifier.expressiveClickable(onClick = onClick) else Modifier)
            .padding(contentPadding)
    ) {
        content()
    }
}

@Composable
fun GradientActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val extended = LocalExtendedColors.current
    val shape = RoundedCornerShape(if (extended.designStyle == com.offlineai.app.core.storage.ShardyDesignStyle.PIXEL) 4.dp else 18.dp)
    val bgBrush = if (enabled) {
        extended.accentBrush
    } else {
        Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
    }
    val fgColor = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(shape)
            .background(bgBrush)
            .expressiveClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = fgColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        tonalElevation = 0.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Standard, smooth RTL-safe Persian slider row without M3 1.3.0 discrete-step track artifacts.
 * Shows single-line title on start, framed Persian value badge on end, and crisp custom rounded track.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PersianSliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    snapStep: Float? = null
) {
    val extended = LocalExtendedColors.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                text = valueText,
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                contentColor = MaterialTheme.colorScheme.primary
            )
        }
        androidx.compose.material3.Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { raw ->
                val snapped = if (snapStep != null && snapStep > 0f) {
                    val steps = kotlin.math.round((raw - valueRange.start) / snapStep)
                    (valueRange.start + steps * snapStep).coerceIn(valueRange.start, valueRange.endInclusive)
                } else {
                    raw
                }
                onValueChange(snapped)
            },
            valueRange = valueRange,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )
            },
            track = { sliderState ->
                val fraction = ((sliderState.value - valueRange.start) /
                    (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(extended.surfaceHighlight)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(extended.accentBrush)
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun ComingSoonPill(modifier: Modifier = Modifier) {
    StatusPill(
        text = "به‌زودی",
        containerColor = BrandViolet.copy(alpha = 0.18f),
        contentColor = BrandViolet,
        modifier = modifier
    )
}

@Composable
fun PrivacyBanner(modifier: Modifier = Modifier) {
    val extended = LocalExtendedColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        BrandTurquoise.copy(alpha = if (extended.isDark) 0.12f else 0.14f),
                        BrandViolet.copy(alpha = if (extended.isDark) 0.12f else 0.10f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = BrandCyan.copy(alpha = 0.28f),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(BrandTurquoise.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = null,
                tint = BrandTurquoise,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "۱۰۰٪ آفلاین روی گوشی شما — هیچ صدا، متن یا آماری از دستگاه خارج نمی‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun PersianScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(LocalExtendedColors.current.surfaceElevated)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "بازگشت",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
        actions()
    }
}

/**
 * Smooth reactive waveform visualizer for live voice recording.
 */
@Composable
fun LiveWaveformVisualizer(
    amplitudes: List<Float>,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberReduceMotion()
    val barCount = 32
    val safeSamples = if (amplitudes.isEmpty()) List(barCount) { 0.08f } else {
        if (amplitudes.size >= barCount) amplitudes.takeLast(barCount)
        else List(barCount - amplitudes.size) { 0.06f } + amplitudes
    }

    val animatedAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.45f,
        animationSpec = ShardySprings.effectsFast(reduceMotion),
        label = "waveform_alpha"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
    ) {
        val effectiveCount = if (size.width < 120.dp.toPx()) 12 else barCount
        val activeSamples = safeSamples.takeLast(effectiveCount)
        val gap = if (effectiveCount <= 12) 3.dp.toPx() else 5.dp.toPx()
        val barWidth = ((size.width - gap * (effectiveCount - 1)) / effectiveCount).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f
        val maxBarHeight = size.height * 0.92f
        val minBarHeight = 4.dp.toPx()

        val brush = Brush.horizontalGradient(
            listOf(
                BrandTurquoise.copy(alpha = animatedAlpha),
                BrandCyan.copy(alpha = animatedAlpha),
                BrandViolet.copy(alpha = animatedAlpha)
            )
        )

        activeSamples.forEachIndexed { idx, amp ->
            val clamped = amp.coerceIn(0.04f, 1f)
            val barH = (minBarHeight + (maxBarHeight - minBarHeight) * clamped)
            val x = idx * (barWidth + gap)
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Inline prompt displayed whenever Persian TinyASR + Silero VAD models are not yet ready on disk.
 * Allows direct download (with live progress & pause/resume) right on first run.
 */
@Composable
fun AsrModelsSetupCard(
    statuses: Map<String, ModelStatus>,
    isOnline: Boolean,
    onDownloadAll: () -> Unit,
    onPauseAll: () -> Unit,
    onOpenModels: () -> Unit,
    modifier: Modifier = Modifier
) {
    val asrStatus = statuses[PersianAsrModelModule.id] ?: ModelStatus.NotDownloaded
    val vadStatus = statuses[SileroVadModelModule.id] ?: ModelStatus.NotDownloaded

    val isDownloading = asrStatus is ModelStatus.Downloading || vadStatus is ModelStatus.Downloading ||
        asrStatus is ModelStatus.Extracting || vadStatus is ModelStatus.Extracting
    val hasError = asrStatus is ModelStatus.Error || vadStatus is ModelStatus.Error
    val isPaused = !isDownloading && (asrStatus is ModelStatus.Paused || vadStatus is ModelStatus.Paused)

    val totalBytes = PersianAsrModelModule.downloadSizeBytes
    fun downloadedOf(st: ModelStatus, full: Long): Long = when (st) {
        is ModelStatus.Ready -> full
        is ModelStatus.Downloading -> st.downloadedBytes
        is ModelStatus.Paused -> st.downloadedBytes
        is ModelStatus.Extracting -> full
        is ModelStatus.Error -> st.downloadedBytes
        else -> 0L
    }
    val downloadedNow = downloadedOf(asrStatus, PersianAsrModelModule.downloadSizeBytes)
    val progress = (downloadedNow.toFloat() / totalBytes.coerceAtLeast(1L)).coerceIn(0f, 1f)

    val errorText = (asrStatus as? ModelStatus.Error)?.messageFa
        ?: (vadStatus as? ModelStatus.Error)?.messageFa

    ModernCard(
        modifier = modifier,
        highlightBorder = true
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BrandCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (!isOnline && !isDownloading) Icons.Outlined.WifiOff else Icons.Outlined.CloudDownload,
                        contentDescription = null,
                        tint = if (!isOnline && !isDownloading) StatusWarning else BrandCyan
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isDownloading -> "در حال دریافت مدل‌های گفتار فارسی..."
                            isPaused -> "دانلود مدل‌های گفتار متوقف شده است"
                            else -> "نیاز به دانلود اولیه مدل گفتار فارسی"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "بسته تبدیل صدای فارسی به متن شاردی (مجموعاً ${PersianFormat.bytes(totalBytes)}) — فقط یک‌بار دانلود می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isDownloading || isPaused || downloadedNow > 0L) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = LocalExtendedColors.current.surfaceHighlight
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val stateLabel = when {
                            asrStatus is ModelStatus.Extracting || vadStatus is ModelStatus.Extracting ->
                                "در حال استخراج و آماده‌سازی..."
                            isPaused -> "متوقف‌شده — ادامه از همین‌جا"
                            else -> "${PersianFormat.bytes(downloadedNow)} از ${PersianFormat.bytes(totalBytes)}"
                        }
                        Text(
                            text = stateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = PersianFormat.percent(progress),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (hasError && errorText != null) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalExtendedColors.current.statusErrorText
                )
            } else if (!isOnline && !isDownloading) {
                Text(
                    text = "اینترنت متصل نیست. فقط برای دانلود مدل به اینترنت نیاز است؛ پس از دانلود همه‌چیز بدون اینترنت کار می‌کند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalExtendedColors.current.statusWarningText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isDownloading) {
                    OutlinedButton(
                        onClick = onPauseAll,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("توقف موقت")
                    }
                } else {
                    GradientActionButton(
                        text = if (downloadedNow > 0L) "ادامه دانلود" else "دانلود مدل‌ها",
                        icon = Icons.Outlined.CloudDownload,
                        onClick = onDownloadAll,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = onOpenModels,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LocalExtendedColors.current.surfaceElevated,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("مدیریت مدل‌ها")
                }
            }
        }
    }
}

@Composable
fun ModelsReadyChip(modifier: Modifier = Modifier) {
    StatusPill(
        text = "مدل فارسی آماده (آفلاین)",
        containerColor = StatusSuccess.copy(alpha = 0.16f),
        contentColor = StatusSuccess,
        modifier = modifier
    )
}

/** Framed dialog/inline button (DESIGN.md: no loose text as buttons, touch target >= 48dp). */
@Composable
fun ShardyTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: androidx.compose.material3.ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    OutlinedButton(
        colors = colors,
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.7f else 0.25f)),
        contentPadding = contentPadding,
        content = content
    )
}
