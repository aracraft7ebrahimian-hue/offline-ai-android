package com.offlineai.app.core.monitor

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Live device & process telemetry adapted from ZedSecure (CluvexStudio/ZedSecure, AGPL-3.0)
 * combined with real Shardy offline AI engine memory & speed tracking.
 */
data class DeviceLiveStats(
    val cpuPercent: Float? = null,
    val coreCount: Int = 1,
    val appRamBytes: Long? = null,
    val modelRamBytes: Long = 0L,
    val batteryTempC: Float? = null,
    val batteryPercent: Int? = null,
    val isCharging: Boolean = false,
    val currentMilliAmps: Int? = null,
    val thermalStatus: Int? = null,
    val thermalHeadroom: Float? = null,
    val threadCount: Int? = null,
    val processUptimeMs: Long? = null
)

data class OfflineAiTelemetry(
    val engineStatusFa: String = "آماده (در حال استراحت)",
    val engineStatusEn: String = "Idle (Ready)",
    val engineStatusAr: String = "جاهز (في وضع السكون)",
    val activeAsrModelName: String = "فارسی سریع",
    val activeChatModelName: String = "چت سریع",
    val loadedModelRamBytes: Long = 0L,
    val lastAsrSpeedLabel: String = "—",
    val lastAsrRtf: Float? = null,
    val lastChatTokensPerSec: Float? = null
)

class LiveSystemMonitorSampler(private val context: Context) {

    private var lastCpuTicks: Long = -1L
    private var lastCpuAtMs: Long = 0L
    private var lastHeadroom: Float? = null
    private var lastHeadroomAtMs: Long = 0L

    private val _aiTelemetry = MutableStateFlow(OfflineAiTelemetry())
    val aiTelemetry: StateFlow<OfflineAiTelemetry> = _aiTelemetry.asStateFlow()

    fun updateEngineState(
        loadedModelRamBytes: Long = _aiTelemetry.value.loadedModelRamBytes,
        activeAsrModelName: String = _aiTelemetry.value.activeAsrModelName,
        activeChatModelName: String = _aiTelemetry.value.activeChatModelName,
        statusFa: String = _aiTelemetry.value.engineStatusFa,
        statusEn: String = _aiTelemetry.value.engineStatusEn,
        statusAr: String = _aiTelemetry.value.engineStatusAr
    ) {
        _aiTelemetry.value = _aiTelemetry.value.copy(
            loadedModelRamBytes = loadedModelRamBytes.coerceAtLeast(0L),
            activeAsrModelName = activeAsrModelName,
            activeChatModelName = activeChatModelName,
            engineStatusFa = statusFa,
            engineStatusEn = statusEn,
            engineStatusAr = statusAr
        )
    }

    fun recordAsrBenchmark(audioDurationSec: Float, decodeDurationSec: Float, modelLabel: String) {
        if (audioDurationSec <= 0.05f || decodeDurationSec <= 0.001f) return
        val rtf = decodeDurationSec / audioDurationSec
        val speedX = (audioDurationSec / decodeDurationSec).coerceIn(0.1f, 999f)
        val label = String.format(java.util.Locale.US, "%.1f× (%.2fs)", speedX, decodeDurationSec)
        _aiTelemetry.value = _aiTelemetry.value.copy(
            activeAsrModelName = modelLabel,
            lastAsrRtf = rtf,
            lastAsrSpeedLabel = label
        )
    }

    fun recordChatBenchmark(tokensPerSecond: Float, modelLabel: String) {
        if (tokensPerSecond <= 0f) return
        _aiTelemetry.value = _aiTelemetry.value.copy(
            activeChatModelName = modelLabel,
            lastChatTokensPerSec = tokensPerSecond
        )
    }

    /**
     * Single-shot sample invoked ONLY while LiveMonitorScreen is active & visible.
     * Zero background threads or polling when closed.
     */
    fun sampleNow(): DeviceLiveStats {
        val cpu = sampleCpu()
        val bat = sampleBattery()
        return DeviceLiveStats(
            cpuPercent = cpu?.first,
            coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            appRamBytes = sampleProcessRssBytes(),
            modelRamBytes = _aiTelemetry.value.loadedModelRamBytes,
            batteryTempC = bat.tempC,
            batteryPercent = bat.percent,
            isCharging = bat.charging,
            currentMilliAmps = sampleBatteryCurrentMa(),
            thermalStatus = sampleThermalStatus(),
            thermalHeadroom = sampleThermalHeadroom(),
            threadCount = runCatching { File("/proc/self/task").list()?.size }.getOrNull(),
            processUptimeMs = cpu?.second
        )
    }

    private fun sampleCpu(): Pair<Float?, Long?>? = runCatching {
        val stat = File("/proc/self/stat").readText()
        val fields = stat.substring(stat.lastIndexOf(')') + 2).split(' ')
        val ticks = fields[11].toLong() + fields[12].toLong()
        val startTicks = fields[19].toLong()
        val hz = runCatching { Os.sysconf(OsConstants._SC_CLK_TCK) }.getOrDefault(100L).coerceAtLeast(1L)
        val now = SystemClock.elapsedRealtime()
        val uptimeMs = (now - startTicks * 1000L / hz).coerceAtLeast(0L)
        val percent = if (lastCpuTicks >= 0L && now > lastCpuAtMs) {
            val seconds = (now - lastCpuAtMs) / 1000f
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            (((ticks - lastCpuTicks).toFloat() / hz / seconds * 100f) / cores).coerceIn(0f, 100f)
        } else {
            null
        }
        lastCpuTicks = ticks
        lastCpuAtMs = now
        percent to uptimeMs
    }.getOrNull()

    fun sampleProcessRssBytes(): Long? = runCatching {
        File("/proc/self/status").useLines { lines ->
            lines.firstOrNull { it.startsWith("VmRSS:") }
                ?.filter { it.isDigit() }
                ?.toLongOrNull()
                ?.times(1024L)
        }
    }.getOrNull() ?: (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory())

    private data class BatteryReading(val tempC: Float?, val percent: Int?, val charging: Boolean)

    private fun sampleBattery(): BatteryReading = runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return@runCatching BatteryReading(null, null, false)
        val tenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        BatteryReading(
            tempC = if (tenths == Int.MIN_VALUE) null else tenths / 10f,
            percent = if (level >= 0 && scale > 0) level * 100 / scale else null,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        )
    }.getOrElse { BatteryReading(null, null, false) }

    private fun sampleBatteryCurrentMa(): Int? = runCatching {
        val bm = context.getSystemService(BatteryManager::class.java) ?: return@runCatching null
        val raw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        if (raw == Int.MIN_VALUE || raw == 0) return@runCatching null
        val mag = if (raw < 0) -raw else raw
        if (mag >= 5_000) raw / 1000 else raw
    }.getOrNull()

    private fun sampleThermalStatus(): Int? = runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@runCatching null
        context.getSystemService(PowerManager::class.java)?.currentThermalStatus
    }.getOrNull()

    private fun sampleThermalHeadroom(): Float? = runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@runCatching null
        val now = SystemClock.elapsedRealtime()
        if (now - lastHeadroomAtMs < 3_000L) return@runCatching lastHeadroom
        lastHeadroomAtMs = now
        val pm = context.getSystemService(PowerManager::class.java) ?: return@runCatching null
        val v = pm.getThermalHeadroom(0)
        lastHeadroom = if (v.isNaN() || v.isInfinite()) null else v.coerceIn(0f, 2f)
        lastHeadroom
    }.getOrNull()
}
