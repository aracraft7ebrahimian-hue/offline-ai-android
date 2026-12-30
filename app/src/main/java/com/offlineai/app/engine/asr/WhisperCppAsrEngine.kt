package com.offlineai.app.engine.asr

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.engine.AiEngine
import com.offlineai.app.model.ModelManager
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.concurrent.Executors

/**
 * Heavy offline Persian speech-to-text engine powered by whisper.cpp (ggml q5_0).
 * Intended strictly for long audio/video files on 6 GB+ RAM devices; never used by floating overlay.
 */
class WhisperCppAsrEngine(
    private val context: Context,
    private val modelManager: ModelManager
) : AiEngine {

    override val engineId: String = "asr_heavy_whisper"

    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ShardyWhisperWorker").apply { priority = Thread.NORM_PRIORITY }
    }
    private val dispatcher = worker.asCoroutineDispatcher()

    @Volatile
    private var handle: Long = 0L

    override val isLoaded: Boolean
        get() = handle != 0L

    override suspend fun ensureLoaded() = withContext(dispatcher) {
        if (handle != 0L) return@withContext

        WhisperNative.requireAvailable()
        val modelFile = modelManager.heavyAsrFile()
            ?: throw IllegalStateException("بسته «صوت به متن سنگین» دانلود نشده است. از صفحه «مدل‌ها» آن را دریافت کنید.")

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am != null) {
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            val availMb = info.availMem / (1024L * 1024L)
            if (info.lowMemory || availMb < 950L) {
                throw IllegalStateException(
                    "حافظه رم آزاد گوشی برای مدل سنگین کافی نیست (حدود $availMb مگابایت آزاد). چند برنامه را ببندید یا مدل «سریع» یا «دقیق» را انتخاب کنید."
                )
            }
        }

        val h = WhisperNative.nativeLoadModel(modelFile.absolutePath)
        if (h == 0L) {
            throw IllegalStateException("فایل بسته «صوت به متن سنگین» سالم نیست یا رم کافی نبود. از صفحه مدل‌ها آن را بررسی کنید.")
        }
        handle = h
    }

    fun requestStop() {
        val h = handle
        if (h != 0L) WhisperNative.nativeRequestStop(h)
    }

    override suspend fun unload() = withContext(dispatcher) {
        val h = handle
        handle = 0L
        if (h != 0L) {
            runCatching { WhisperNative.nativeRequestStop(h) }
            runCatching { WhisperNative.nativeFree(h) }
        }
    }

    /**
     * Transcribes an audio file URI in bounded 30-second windows so long lectures/podcasts stay within RAM limits.
     */
    suspend fun transcribeAudioFile(
        uri: Uri,
        knownDurationSec: Float,
        onProgress: (progress: Float, decodedSec: Float) -> Unit,
        onSegment: (TranscriptSegment) -> Unit
    ): Pair<List<TranscriptSegment>, Float> {
        ensureLoaded()
        val windowSamples = AppConfig.AUDIO_SAMPLE_RATE * 30 // 30s windows
        val buffer = FloatArray(windowSamples)
        var filled = 0
        var windowOffsetSec = 0f
        val allSegments = ArrayList<TranscriptSegment>()
        val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)

        suspend fun flushWindow(len: Int, baseSec: Float) {
            if (len < AppConfig.AUDIO_SAMPLE_RATE / 4) return // <250ms tail
            val slice = if (len == buffer.size) buffer else buffer.copyOf(len)
            val jsonBytes = withContext(dispatcher) {
                val h = handle
                if (h == 0L) return@withContext null
                WhisperNative.nativeTranscribe(h, slice, len, threads, AppConfig.PERSIAN_LANG_CODE)
            } ?: return

            val arr = runCatching { JSONArray(String(jsonBytes, Charsets.UTF_8)) }.getOrNull() ?: return
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val txt = obj.optString("text").trim()
                if (txt.isEmpty()) continue
                val s0 = baseSec + obj.optDouble("startSec", 0.0).toFloat()
                val s1 = baseSec + obj.optDouble("endSec", (len.toFloat() / AppConfig.AUDIO_SAMPLE_RATE).toDouble()).toFloat()
                val seg = TranscriptSegment(
                    startSec = s0,
                    endSec = s1.coerceAtLeast(s0 + 0.1f),
                    text = txt,
                    words = emptyList()
                )
                allSegments.add(seg)
                onSegment(seg)
            }
        }

        val totalSec = AudioFileDecoder.decodeTo16kMonoStream(context, uri) { chunk, length, totalSamples ->
            currentCoroutineContext().ensureActive()
            var srcOff = 0
            while (srcOff < length) {
                val toCopy = minOf(length - srcOff, windowSamples - filled)
                System.arraycopy(chunk, srcOff, buffer, filled, toCopy)
                filled += toCopy
                srcOff += toCopy
                if (filled == windowSamples) {
                    flushWindow(filled, windowOffsetSec)
                    windowOffsetSec += windowSamples.toFloat() / AppConfig.AUDIO_SAMPLE_RATE
                    filled = 0
                    val denom = if (knownDurationSec > 0.5f) knownDurationSec else (totalSamples.toFloat() / AppConfig.AUDIO_SAMPLE_RATE).coerceAtLeast(1f)
                    onProgress((windowOffsetSec / denom).coerceIn(0f, 0.96f), windowOffsetSec)
                }
            }
        }

        if (filled > 0) {
            currentCoroutineContext().ensureActive()
            flushWindow(filled, windowOffsetSec)
        }
        onProgress(1f, totalSec)
        return allSegments to totalSec
    }
}
