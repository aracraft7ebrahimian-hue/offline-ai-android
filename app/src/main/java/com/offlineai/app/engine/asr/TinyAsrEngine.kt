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
import java.util.concurrent.Executors

/**
 * Thread-safe, low-RAM on-device Persian ASR engine powered by Telegram's TinyASR + Silero VAD.
 *
 * All native calls execute on a dedicated single worker thread pinned to big CPU cores so that:
 * 1. The UI thread is never blocked.
 * 2. Native TinyASR sessions and thread pool inherit big-core affinity (optimal speed on Android).
 * 3. Memory stays bounded (~100 MB RAM) even on long audio files via chunked sliding-window decoding.
 */
class TinyAsrEngine(
    private val context: Context,
    private val modelManager: ModelManager
) : AiEngine {

    override val engineId: String = "tinyasr_persian"

    private val nativeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "TinyAsrWorker").apply {
            priority = Thread.NORM_PRIORITY + 1
        }
    }
    private val nativeDispatcher = nativeExecutor.asCoroutineDispatcher()

    @Volatile
    private var modelsHandle: Long = 0L

    @Volatile
    private var loadedModelPath: String? = null

    @Volatile
    private var pinnedBigCores: Int = 0

    override val isLoaded: Boolean
        get() = modelsHandle != 0L

    private fun isLowEndDevice(): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am != null) {
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            val totalGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
            if (totalGb <= 4.2) return true
        }
        return Runtime.getRuntime().availableProcessors() <= 4
    }

    override suspend fun ensureLoaded() = withContext(nativeDispatcher) {
        val asrFile = modelManager.activeTinyAsrFile()
        val vadFile = modelManager.sileroVadFile()
        if (asrFile == null || vadFile == null || !asrFile.exists() || !vadFile.exists()) {
            throw IllegalStateException("مدل گفتار هنوز دانلود نشده است. ابتدا از بخش «مدل‌ها» دانلود کنید.")
        }

        if (modelsHandle != 0L && loadedModelPath == asrFile.absolutePath) return@withContext
        if (modelsHandle != 0L) {
            TinyAsrNative.nativeFreeModels(modelsHandle)
            modelsHandle = 0L
            loadedModelPath = null
        }

        TinyAsrNative.requireAvailable()

        pinnedBigCores = TinyAsrNative.nativePinToBigCores()
        val handle = TinyAsrNative.nativeLoadFile(asrFile.absolutePath, vadFile.absolutePath)
        val threads = when {
            pinnedBigCores in 1..4 -> pinnedBigCores
            pinnedBigCores > 4 -> 4
            else -> Runtime.getRuntime().availableProcessors().coerceIn(1, 2)
        }
        TinyAsrNative.nativeSetThreads(handle, threads)
        modelsHandle = handle
        loadedModelPath = asrFile.absolutePath
    }

    override suspend fun unload() = withContext(nativeDispatcher) {
        val handle = modelsHandle
        modelsHandle = 0L
        loadedModelPath = null
        if (handle != 0L) {
            TinyAsrNative.nativeFreeModels(handle)
        }
    }

    suspend fun openLiveSession(): LiveAsrSession = withContext(nativeDispatcher) {
        ensureLoaded()
        val lowCpu = isLowEndDevice()
        val beam = if (lowCpu) 2 else AppConfig.DEFAULT_BEAM_SIZE
        val sessionHandle = TinyAsrNative.nativeSessionNew(
            modelsHandle = modelsHandle,
            lang = modelManager.activeTinyAsrLangCode(),
            beam = beam,
            lowCpu = lowCpu
        )
        LiveAsrSession(sessionHandle, nativeDispatcher, nativeExecutor)
    }

    /**
     * Transcribes an audio file URI in bounded-RAM streaming chunks and reports progress & segments.
     */
    suspend fun transcribeAudioFile(
        uri: Uri,
        knownDurationSec: Float,
        onProgress: (progress: Float, decodedSec: Float) -> Unit,
        onSegment: (TranscriptSegment) -> Unit
    ): Pair<List<TranscriptSegment>, Float> {
        ensureLoaded()

        val fileHandle = withContext(nativeDispatcher) {
            TinyAsrNative.nativeFileNew(
                modelsHandle = modelsHandle,
                lang = modelManager.activeTinyAsrLangCode(),
                beam = AppConfig.DEFAULT_BEAM_SIZE
            )
        }

        val allSegments = ArrayList<TranscriptSegment>()
        try {
            val actualDurationSec = AudioFileDecoder.decodeTo16kMonoStream(
                context = context,
                uri = uri
            ) { chunk, length, totalSamples ->
                currentCoroutineContext().ensureActive()
                val emitted = withContext(nativeDispatcher) {
                    TinyAsrNative.nativeFilePush(fileHandle, chunk, length)
                    drainReadySegments(fileHandle)
                }
                for (seg in emitted) {
                    allSegments.add(seg)
                    onSegment(seg)
                }

                val decodedPos = withContext(nativeDispatcher) {
                    TinyAsrNative.nativeFilePosition(fileHandle).coerceAtLeast(0f)
                }
                val denom = if (knownDurationSec > 0.5f) {
                    knownDurationSec
                } else {
                    (totalSamples.toFloat() / AppConfig.AUDIO_SAMPLE_RATE).coerceAtLeast(1f)
                }
                val progress = (decodedPos / denom).coerceIn(0f, 0.96f)
                onProgress(progress, decodedPos)
            }

            // Flush remaining segments after EOF
            withContext(nativeDispatcher) {
                TinyAsrNative.nativeFileFinish(fileHandle)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val wordsBytes = TinyAsrNative.nativeFileNext(fileHandle) ?: break
                    val words = AsrJsonCodec.parseWords(wordsBytes)
                    val seg = AsrJsonCodec.buildSegmentFromWords(words)
                    if (seg != null) {
                        allSegments.add(seg)
                        onSegment(seg)
                    }
                    val pos = TinyAsrNative.nativeFilePosition(fileHandle).coerceAtLeast(0f)
                    val pct = if (actualDurationSec > 0f) {
                        (pos / actualDurationSec).coerceIn(0.96f, 0.99f)
                    } else 0.99f
                    onProgress(pct, pos)
                }
            }

            onProgress(1f, actualDurationSec)
            return allSegments to actualDurationSec
        } finally {
            withContext(nativeDispatcher) {
                TinyAsrNative.nativeFileFree(fileHandle)
            }
        }
    }

    private fun drainReadySegments(fileHandle: Long): List<TranscriptSegment> {
        val list = ArrayList<TranscriptSegment>()
        while (true) {
            val bytes = TinyAsrNative.nativeFileNext(fileHandle) ?: break
            val words = AsrJsonCodec.parseWords(bytes)
            AsrJsonCodec.buildSegmentFromWords(words)?.let { list.add(it) }
        }
        return list
    }

    class LiveAsrSession internal constructor(
        private var handle: Long,
        private val dispatcher: kotlinx.coroutines.CoroutineDispatcher,
        private val executor: java.util.concurrent.ExecutorService
    ) {
        suspend fun push(pcm: FloatArray, length: Int): List<LiveAsrEvent> = withContext(dispatcher) {
            if (handle == 0L || length <= 0) return@withContext emptyList()
            val bytes = TinyAsrNative.nativeSessionPush(handle, pcm, length)
            AsrJsonCodec.parseEvents(bytes)
        }

        suspend fun finish(): List<LiveAsrEvent> = withContext(dispatcher) {
            if (handle == 0L) return@withContext emptyList()
            val bytes = TinyAsrNative.nativeSessionFinish(handle)
            AsrJsonCodec.parseEvents(bytes)
        }

        suspend fun close() = withContext(dispatcher) {
            val h = handle
            handle = 0L
            if (h != 0L) {
                TinyAsrNative.nativeSessionFree(h)
            }
        }

        fun closeAsync() {
            executor.execute {
                val h = handle
                handle = 0L
                if (h != 0L) {
                    runCatching { TinyAsrNative.nativeSessionFree(h) }
                }
            }
        }
    }
}
