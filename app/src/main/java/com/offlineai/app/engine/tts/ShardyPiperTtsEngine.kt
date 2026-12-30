package com.offlineai.app.engine.tts

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * Offline Piper VITS neural TTS engine powered by Microsoft ONNX Runtime (`arm64-v8a`)
 * and minimal native espeak-ng G2P (`fa` + `en-US`).
 *
 * Tuned for 4 GB RAM phones: sequential execution, bounded CPU threads, arena allocator disabled
 * for lower peak RSS, and clean on-demand release when idle or on low-memory trims.
 */
class ShardyPiperTtsEngine(context: Context) {

    private val g2p = EspeakNativeG2p(context.applicationContext)
    private val mutex = Mutex()

    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var config: PiperVoiceConfig? = null
    private var loadedOnnxPath: String? = null
    private var loadedConfigPath: String? = null

    val sampleRate: Int
        get() = config?.sampleRate ?: 22_050

    suspend fun ensureLoaded(onnxFile: File, configFile: File): Result<PiperVoiceConfig> = mutex.withLock {
        runCatching {
            val sameFiles = session != null &&
                config != null &&
                loadedOnnxPath == onnxFile.absolutePath &&
                loadedConfigPath == configFile.absolutePath
            if (sameFiles) return@runCatching config!!

            releaseLocked()

            if (!onnxFile.exists() || !configFile.exists()) {
                throw IllegalStateException("فایل‌های «صدای شاردی» یافت نشد. لطفاً از صفحه مدل‌ها دانلود کنید.")
            }
            if (!g2p.ensureInitialized()) {
                throw IllegalStateException("موتور تلفظ آفلاین روی این دستگاه آماده نشد.")
            }

            val parsedConfig = PiperVoiceConfig.parse(configFile)
            val ortEnv = OrtEnvironment.getEnvironment()
            val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)

            val opts = OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL)
                setIntraOpNumThreads(threads)
                setInterOpNumThreads(1)
                setMemoryPatternOptimization(true)
                runCatching { setCPUArenaAllocator(false) }
            }

            val createdSession = opts.use {
                ortEnv.createSession(onnxFile.absolutePath, it)
            }

            env = ortEnv
            session = createdSession
            config = parsedConfig
            loadedOnnxPath = onnxFile.absolutePath
            loadedConfigPath = configFile.absolutePath
            parsedConfig
        }
    }

    /**
     * Synthesizes one normalized sentence chunk into mono 16-bit PCM samples at `sampleRate`.
     * Language-tagged segments are phonemized independently ("fa" vs "en-us") so English words
     * inside Persian text keep crisp English pronunciation without inline switch artifacts.
     */
    suspend fun synthesizeSentence(
        sentence: String,
        speed: Float,
        onnxFile: File,
        configFile: File,
        defaultVoice: String = "fa"
    ): Result<ShortArray> = mutex.withLock {
        runCatching {
            val activeConfig = config?.takeIf {
                session != null && loadedOnnxPath == onnxFile.absolutePath && loadedConfigPath == configFile.absolutePath
            } ?: run {
                // Load inline while holding mutex
                releaseLocked()
                if (!onnxFile.exists() || !configFile.exists()) {
                    throw IllegalStateException("فایل‌های «صدای شاردی» یافت نشد. لطفاً از صفحه مدل‌ها دانلود کنید.")
                }
                if (!g2p.ensureInitialized()) {
                    throw IllegalStateException("موتور تلفظ آفلاین روی این دستگاه آماده نشد.")
                }
                val parsed = PiperVoiceConfig.parse(configFile)
                val ortEnv = OrtEnvironment.getEnvironment()
                val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
                val opts = OrtSession.SessionOptions().apply {
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                    setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL)
                    setIntraOpNumThreads(threads)
                    setInterOpNumThreads(1)
                    setMemoryPatternOptimization(true)
                    runCatching { setCPUArenaAllocator(false) }
                }
                val created = opts.use { ortEnv.createSession(onnxFile.absolutePath, it) }
                env = ortEnv
                session = created
                config = parsed
                loadedOnnxPath = onnxFile.absolutePath
                loadedConfigPath = configFile.absolutePath
                parsed
            }

            val ortEnv = env ?: throw IllegalStateException("موتور صدا در دسترس نیست.")
            val ortSession = session ?: throw IllegalStateException("نشست موتور صدا آماده نیست.")

            val combinedIpa = if (defaultVoice == "fa") {
                val segments = PersianTtsNormalizer.segmentByLanguage(sentence)
                if (segments.isEmpty()) return@runCatching ShortArray(0)
                val ipaBuilder = StringBuilder()
                for (seg in segments) {
                    val ipa = g2p.textToIpa(seg.text, seg.voice)
                    if (ipa.isNotEmpty()) {
                        if (ipaBuilder.isNotEmpty()) ipaBuilder.append(' ')
                        ipaBuilder.append(ipa)
                    }
                }
                ipaBuilder.toString().trim()
            } else {
                g2p.textToIpa(sentence.trim(), defaultVoice).trim()
            }
            if (combinedIpa.isEmpty()) return@runCatching ShortArray(0)

            val tokenIds = activeConfig.encodeIpaToIds(combinedIpa)
            if (tokenIds.size < 3) return@runCatching ShortArray(0)

            val safeSpeed = speed.coerceIn(0.5f, 2.0f)
            val lengthScale = (activeConfig.lengthScale / safeSpeed).coerceIn(0.4f, 2.4f)
            val scales = floatArrayOf(activeConfig.noiseScale, lengthScale, activeConfig.noiseW)

            OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(tokenIds), longArrayOf(1L, tokenIds.size.toLong())).use { inputTensor ->
                OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(longArrayOf(tokenIds.size.toLong())), longArrayOf(1L)).use { lenTensor ->
                    OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(scales), longArrayOf(3L)).use { scalesTensor ->
                        val inputs = mapOf(
                            "input" to inputTensor,
                            "input_lengths" to lenTensor,
                            "scales" to scalesTensor
                        )
                        ortSession.run(inputs).use { results ->
                            val raw = results[0].value
                            val floatAudio = extractFloatAudio(raw)
                            ShardyWavWriter.floatToPcm16(floatAudio)
                        }
                    }
                }
            }
        }
    }

    suspend fun release() = mutex.withLock {
        releaseLocked()
    }

    private fun releaseLocked() {
        runCatching { session?.close() }
        session = null
        config = null
        loadedOnnxPath = null
        loadedConfigPath = null
        g2p.release()
        // Note: OrtEnvironment is a process-wide singleton in onnxruntime-android; do not close env.
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractFloatAudio(rawValue: Any?): FloatArray {
        return when (rawValue) {
            is FloatArray -> rawValue
            is Array<*> -> {
                var cur: Any? = rawValue
                while (cur is Array<*> && cur.isNotEmpty()) {
                    cur = cur[0]
                }
                cur as? FloatArray ?: FloatArray(0)
            }
            else -> FloatArray(0)
        }
    }
}
