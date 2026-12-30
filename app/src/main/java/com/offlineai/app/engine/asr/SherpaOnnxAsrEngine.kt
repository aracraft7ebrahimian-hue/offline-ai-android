package com.offlineai.app.engine.asr

import android.content.Context
import android.net.Uri
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.engine.AiEngine
import com.offlineai.app.model.ModelManager
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Accurate offline Persian speech-to-text engine powered by sherpa-onnx (FastConformer NeMo RNN-T int8).
 * Used for audio files, interviews, and video subtitles; floating overlay stays on Fast model.
 */
class SherpaOnnxAsrEngine(
    private val context: Context,
    private val modelManager: ModelManager
) : AiEngine {

    override val engineId: String = "asr_accurate_sherpa"

    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ShardyAccurateAsrWorker").apply { priority = Thread.NORM_PRIORITY }
    }
    private val dispatcher = worker.asCoroutineDispatcher()

    @Volatile
    private var recognizer: OfflineRecognizer? = null

    override val isLoaded: Boolean
        get() = recognizer != null

    override suspend fun ensureLoaded() = withContext(dispatcher) {
        if (recognizer != null) return@withContext

        val files = modelManager.accurateAsrFiles()
            ?: throw IllegalStateException("بسته «صوت به متن دقیق» دانلود نشده است. لطفاً از صفحه «مدل‌ها» آن را دریافت کنید.")

        val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
        val config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(
                sampleRate = AppConfig.AUDIO_SAMPLE_RATE,
                featureDim = 80
            ),
            modelConfig = OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = files.encoder.absolutePath,
                    decoder = files.decoder.absolutePath,
                    joiner = files.joiner.absolutePath
                ),
                tokens = files.tokens.absolutePath,
                numThreads = threads,
                debug = false,
                provider = "cpu",
                modelType = "nemo_transducer"
            ),
            decodingMethod = "greedy_search"
        )

        recognizer = runCatching {
            OfflineRecognizer(assetManager = null, config = config)
        }.getOrElse {
            throw IllegalStateException("بارگذاری بسته «صوت به متن دقیق» ناموفق بود. لطفاً از صفحه مدل‌ها فایل را بررسی یا دوباره دانلود کنید.")
        }
    }

    override suspend fun unload() = withContext(dispatcher) {
        val r = recognizer
        recognizer = null
        runCatching { r?.release() }
        Unit
    }

    /**
     * Transcribes an audio file URI in bounded 22-second windows so long recordings stay safe on 4 GB RAM.
     */
    suspend fun transcribeAudioFile(
        uri: Uri,
        knownDurationSec: Float,
        onProgress: (progress: Float, decodedSec: Float) -> Unit,
        onSegment: (TranscriptSegment) -> Unit
    ): Pair<List<TranscriptSegment>, Float> {
        ensureLoaded()
        val windowSamples = AppConfig.AUDIO_SAMPLE_RATE * 22 // 22s full-context windows
        val buffer = FloatArray(windowSamples)
        var filled = 0
        var windowOffsetSec = 0f
        val allSegments = ArrayList<TranscriptSegment>()

        suspend fun flushWindow(len: Int, baseSec: Float) {
            if (len < AppConfig.AUDIO_SAMPLE_RATE / 4) return
            val slice = if (len == buffer.size) buffer else buffer.copyOf(len)
            val text = withContext(dispatcher) {
                val rec = recognizer ?: return@withContext ""
                val stream = rec.createStream()
                try {
                    stream.acceptWaveform(slice, AppConfig.AUDIO_SAMPLE_RATE)
                    rec.decode(stream)
                    rec.getResult(stream).text.trim()
                } finally {
                    stream.release()
                }
            }
            if (text.isNotEmpty()) {
                val dur = len.toFloat() / AppConfig.AUDIO_SAMPLE_RATE
                val seg = TranscriptSegment(
                    startSec = baseSec,
                    endSec = baseSec + dur,
                    text = text,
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
