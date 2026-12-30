package com.offlineai.app.ui.screens.monitor

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.i18n.shardyStrings
import com.offlineai.app.core.monitor.DeviceLiveStats
import com.offlineai.app.core.monitor.LiveSystemMonitorSampler
import com.offlineai.app.core.monitor.OfflineAiTelemetry
import com.offlineai.app.core.storage.ShardyUiLanguage
import com.offlineai.app.model.ModelManager
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.ShardySprings
import com.offlineai.app.ui.theme.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_SPARKLINE_SAMPLES = 90

/**
 * Live Device & Offline AI Monitor adapted directly from ZedSecure's LiveMonitorPage.kt
 * (Copyright (C) 2026 CluvexStudio, AGPL-3.0) with Shardy offline AI memory & speed telemetry.
 *
 * Lifecycle guarantee: polling runs ONLY inside [LaunchedEffect] while this screen is composed;
 * closing the screen cancels the coroutine immediately with ZERO background CPU work.
 */
@Composable
fun LiveMonitorScreen(
    sampler: LiveSystemMonitorSampler,
    modelManager: ModelManager,
    onBack: () -> Unit,
    previewStatsOverride: DeviceLiveStats? = null,
    previewTelemetryOverride: OfflineAiTelemetry? = null,
    previewCpuHistory: List<Float>? = null,
    previewMemHistory: List<Float>? = null,
    previewTempHistory: List<Float>? = null
) {
    val strings = shardyStrings()
    val liveTelemetry by sampler.aiTelemetry.collectAsState()
    val telemetry = previewTelemetryOverride ?: liveTelemetry.copy(
        activeAsrModelName = modelManager.activeTinyAsrDisplayName(),
        activeChatModelName = modelManager.activeChatTierLabelFa()
    )

    val initialStats = remember(previewStatsOverride) { previewStatsOverride ?: sampler.sampleNow() }
    var stats by remember { mutableStateOf(initialStats) }
    val cpuHistory = remember { mutableStateListOf<Float>().apply { previewCpuHistory?.let(::addAll) } }
    val memHistory = remember {
        mutableStateListOf<Float>().apply {
            previewMemHistory?.let(::addAll) ?: initialStats.appRamBytes?.let { add(it / 1_048_576f) }
        }
    }
    val tempHistory = remember { mutableStateListOf<Float>().apply { previewTempHistory?.let(::addAll) } }

    // Lifecycle-scoped 1-second sampler: stops completely the instant the user leaves this screen
    LaunchedEffect(previewStatsOverride) {
        if (previewStatsOverride != null) return@LaunchedEffect
        withContext(Dispatchers.Default) { sampler.sampleNow() } // prime CPU baseline
        while (true) {
            val s = withContext(Dispatchers.Default) { sampler.sampleNow() }
            stats = s
            s.cpuPercent?.let { cpuHistory.pushCapped(it) }
            s.appRamBytes?.let { memHistory.pushCapped(it / 1_048_576f) }
            s.batteryTempC?.let { tempHistory.pushCapped(it) }
            delay(1_000L)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = strings.monitorTitle,
            subtitle = strings.monitorSub,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Row 1: Heat & Thermal Headroom + Battery Arc Ring (exact ZedSecure 2-column grid)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeatMonitorCard(
                        stats = stats,
                        history = tempHistory,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    BatteryMonitorCard(
                        stats = stats,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }

            // Row 2: App CPU % + Live Sparkline
            item {
                CpuMonitorCard(stats = stats, history = cpuHistory)
            }

            // Row 3: App RAM (MB) + Live Sparkline + Separate Offline Model RAM readout
            item {
                MemoryMonitorCard(stats = stats, telemetry = telemetry, history = memHistory)
            }

            // Row 4: Shardy Offline AI Engine Status & Real Speed Telemetry
            item {
                OfflineEngineMonitorCard(stats = stats, telemetry = telemetry)
            }
        }
    }
}

private fun androidx.compose.runtime.snapshots.SnapshotStateList<Float>.pushCapped(v: Float) {
    add(v)
    while (size > MAX_SPARKLINE_SAMPLES) removeAt(0)
}

@Composable
private fun HeatMonitorCard(
    stats: DeviceLiveStats,
    history: List<Float>,
    modifier: Modifier = Modifier
) {
    val strings = shardyStrings()
    val ext = LocalExtendedColors.current
    val reduceMotion = rememberReduceMotion()
    val headroom = stats.thermalHeadroom
    val temp = stats.batteryTempC

    val tone = when {
        headroom != null -> when {
            headroom < 0.55f -> ext.statusSuccessText
            headroom < 0.85f -> ext.statusWarningText
            else -> ext.statusErrorText
        }
        temp == null -> MaterialTheme.colorScheme.primary
        temp < 38f -> ext.statusSuccessText
        temp < 43f -> ext.statusWarningText
        else -> ext.statusErrorText
    }
    val headroomPct = ((headroom ?: 0f) * 100f).coerceIn(0f, 100f)
    val animatedHeadroom by animateFloatAsState(
        targetValue = headroomPct,
        animationSpec = ShardySprings.effectsDefault(reduceMotion),
        label = "headroom"
    )
    val statusWord = when {
        headroom != null && headroom >= 0.85f -> strings.monitorHeatHot
        headroom != null && headroom >= 0.55f -> strings.monitorHeatWarm
        temp != null && temp >= 43f -> strings.monitorHeatHot
        temp != null && temp >= 38f -> strings.monitorHeatWarm
        else -> strings.monitorHeatNormal
    }

    MonitorSurfaceCard(modifier = modifier) {
        Text(
            text = strings.monitorHeat,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = statusWord,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = tone,
                maxLines = 1
            )
            if (headroom != null) {
                Text(
                    text = strings.formatDigits("${formatOneDecimal(animatedHeadroom)}%"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
        Text(
            text = strings.monitorHeadroomSub,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2
        )
        Spacer(Modifier.height(8.dp))
        MonitorScaleBar(value = headroom?.let { it * 100f }, from = 0f, to = 100f, colour = tone)

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.monitorBatteryTemp,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = if (temp == null) "—" else strings.formatDigits("${formatOneDecimal(temp)}°C"),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            MonitorSparkline(
                values = history,
                colour = tone,
                minimumTop = 45f,
                baseline = 20f,
                modifier = Modifier.weight(1.1f).height(38.dp)
            )
        }
    }
}

@Composable
private fun BatteryMonitorCard(
    stats: DeviceLiveStats,
    modifier: Modifier = Modifier
) {
    val strings = shardyStrings()
    val ext = LocalExtendedColors.current
    val reduceMotion = rememberReduceMotion()
    val percent = stats.batteryPercent
    val fraction by animateFloatAsState(
        targetValue = (percent ?: 0) / 100f,
        animationSpec = ShardySprings.effectsDefault(reduceMotion),
        label = "battery-ring"
    )
    val tone = when {
        stats.isCharging -> ext.statusSuccessText
        (percent ?: 100) <= 20 -> ext.statusErrorText
        else -> MaterialTheme.colorScheme.primary
    }

    MonitorSurfaceCard(modifier = modifier) {
        Text(
            text = strings.monitorBattery,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(102.dp), contentAlignment = Alignment.Center) {
                val track = MaterialTheme.colorScheme.surfaceContainerHighest
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 11.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = track,
                        startAngle = 130f,
                        sweepAngle = 280f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = tone,
                        startAngle = 130f,
                        sweepAngle = 280f * fraction.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (percent == null) "—" else strings.formatNumber(percent),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val ma = stats.currentMilliAmps
        val statusText = when {
            stats.isCharging && ma != null -> "${strings.monitorCharging} • ${strings.formatNumber(abs(ma))} mA"
            stats.isCharging -> strings.monitorCharging
            ma != null -> "${strings.monitorOnBattery} • ${strings.formatNumber(abs(ma))} mA"
            else -> strings.monitorOnBattery
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun CpuMonitorCard(
    stats: DeviceLiveStats,
    history: List<Float>
) {
    val strings = shardyStrings()
    val ext = LocalExtendedColors.current
    val reduceMotion = rememberReduceMotion()
    val pct = stats.cpuPercent
    val shown by animateFloatAsState(
        targetValue = pct ?: 0f,
        animationSpec = ShardySprings.effectsDefault(reduceMotion),
        label = "cpu"
    )
    val tone = ext.sections.monitor

    MonitorSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.monitorCpu,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (pct == null) "—" else strings.formatDigits("${formatOneDecimal(shown)}%"),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = tone
                )
                Text(
                    text = strings.monitorCpuSub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MonitorSparkline(
                values = history,
                colour = tone,
                minimumTop = 25f,
                fixedTop = false,
                modifier = Modifier.weight(1.25f).height(54.dp)
            )
        }
    }
}

@Composable
private fun MemoryMonitorCard(
    stats: DeviceLiveStats,
    telemetry: OfflineAiTelemetry,
    history: List<Float>
) {
    val strings = shardyStrings()
    val ext = LocalExtendedColors.current
    val reduceMotion = rememberReduceMotion()
    val appMb = (stats.appRamBytes ?: 0L) / 1_048_576f
    val modelMb = (telemetry.loadedModelRamBytes.takeIf { it > 0L } ?: stats.modelRamBytes) / 1_048_576f
    val shownMb by animateFloatAsState(
        targetValue = appMb,
        animationSpec = ShardySprings.effectsDefault(reduceMotion),
        label = "ram"
    )
    val tone = ext.sections.chat

    MonitorSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.monitorRam,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (stats.appRamBytes == null) "—" else strings.formatDigits("${shownMb.roundToInt()} MB"),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = tone
                )
            }
            MonitorSparkline(
                values = history,
                colour = tone,
                minimumTop = 250f,
                modifier = Modifier.weight(1.25f).height(54.dp)
            )
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = ext.cardBorder)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.monitorModelRam,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (modelMb <= 0.5f) {
                    strings.formatDigits("0 MB")
                } else {
                    strings.formatDigits("${modelMb.roundToInt()} MB")
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (modelMb > 0.5f) ext.sections.voice else ext.statusSuccessText
            )
        }
    }
}

@Composable
private fun OfflineEngineMonitorCard(
    stats: DeviceLiveStats,
    telemetry: OfflineAiTelemetry
) {
    val strings = shardyStrings()
    val ext = LocalExtendedColors.current
    val engineStatus = when (strings.language) {
        ShardyUiLanguage.FA -> telemetry.engineStatusFa
        ShardyUiLanguage.EN -> telemetry.engineStatusEn
        ShardyUiLanguage.AR -> telemetry.engineStatusAr
    }
    val chatSpeed = telemetry.lastChatTokensPerSec?.let {
        strings.formatDigits("${formatOneDecimal(it)} tok/s")
    } ?: "—"

    MonitorSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = strings.monitorOfflineEngine,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(10.dp))
        MonitorInfoRow(label = strings.monitorOfflineEngine, value = engineStatus, valueColor = ext.statusSuccessText)
        Spacer(Modifier.height(6.dp))
        MonitorInfoRow(label = strings.monitorActiveAsr, value = telemetry.activeAsrModelName, valueColor = ext.sections.voice)
        Spacer(Modifier.height(6.dp))
        MonitorInfoRow(label = strings.monitorActiveChat, value = telemetry.activeChatModelName, valueColor = ext.sections.chat)
        Spacer(Modifier.height(6.dp))
        MonitorInfoRow(label = strings.monitorLastAsrSpeed, value = strings.formatDigits(telemetry.lastAsrSpeedLabel))
        Spacer(Modifier.height(6.dp))
        MonitorInfoRow(label = strings.monitorLastChatSpeed, value = chatSpeed)
        stats.processUptimeMs?.let { uptime ->
            Spacer(Modifier.height(6.dp))
            MonitorInfoRow(label = "Uptime", value = strings.formatDigits(formatDuration(uptime)))
        }
    }
}

@Composable
private fun MonitorSurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalExtendedColors.current
    val shape = RoundedCornerShape(ext.cardCornerDp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.border(1.dp, ext.cardBorder, shape)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun MonitorInfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun MonitorSparkline(
    values: List<Float>,
    colour: Color,
    minimumTop: Float,
    baseline: Float = 0f,
    fixedTop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    Canvas(modifier = modifier) {
        val top = if (fixedTop) minimumTop else max(minimumTop, values.maxOrNull() ?: 0f)
        for (f in listOf(0.33f, 0.66f)) {
            drawLine(grid, Offset(0f, size.height * f), Offset(size.width, size.height * f), strokeWidth = 1f)
        }
        if (values.size < 2) return@Canvas
        val step = size.width / (values.size - 1).toFloat()
        fun yOf(v: Float): Float {
            val t = ((v - baseline) / (top - baseline).coerceAtLeast(1f)).coerceIn(0f, 1f)
            return size.height - t * size.height
        }
        val line = Path().apply {
            moveTo(0f, yOf(values.first()))
            values.forEachIndexed { idx, v -> if (idx > 0) lineTo(idx * step, yOf(v)) }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(colour.copy(alpha = 0.30f), colour.copy(alpha = 0.02f))))
        drawPath(line, colour, style = Stroke(width = 2.4f * density, cap = StrokeCap.Round))
        drawCircle(colour, radius = 3f * density, center = Offset(size.width, yOf(values.last())))
    }
}

@Composable
private fun MonitorScaleBar(value: Float?, from: Float, to: Float, colour: Color) {
    val reduceMotion = rememberReduceMotion()
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val pos by animateFloatAsState(
        targetValue = ((value ?: from) - from) / (to - from).coerceAtLeast(1f),
        animationSpec = ShardySprings.effectsDefault(reduceMotion),
        label = "scale-bar"
    )
    Box(modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(track)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (value == null) return@Canvas
            val w = size.width * pos.coerceIn(0f, 1f)
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(colour.copy(alpha = 0.35f), colour)),
                size = Size(max(w, 6f), size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
        }
    }
}

private fun formatOneDecimal(v: Float): String = String.format(Locale.US, "%.1f", v)

private fun formatDuration(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}
