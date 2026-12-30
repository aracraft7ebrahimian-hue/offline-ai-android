package com.offlineai.app.engine.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.offlineai.app.engine.chat.TtsPlaybackState
import com.offlineai.app.model.ModelManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Central streaming offline TTS controller for «صدای شاردی».
 * - Verifies downloaded model presence before synthesizing (guides user to ModelsScreen if missing).
 * - Streams long text sentence-by-sentence via a bounded Channel into AudioTrack (MODE_STREAM)
 *   so audio starts quickly while later sentences synthesize in the background.
 * - Supports Play, Pause, Resume, Stop, live speed (0.5x..2.0x), WAV export/share, and local history.
 * - Zero background CPU/network when idle.
 */
class ShardyTtsController(
    context: Context,
    private val modelManager: ModelManager,
    val historyRepository: ShardyTtsHistoryRepository
) {
    private val appContext = context.applicationContext
    private val engine = ShardyPiperTtsEngine(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var activeJob: Job? = null
    private var activeTrack: AudioTrack? = null
    private val pausedFlag = AtomicBoolean(false)
    private val stopFlag = AtomicBoolean(false)

    @Volatile
    private var currentSpeed: Float = 1.0f

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _playbackState = MutableStateFlow(TtsPlaybackState.IDLE)
    val playbackState: StateFlow<TtsPlaybackState> = _playbackState.asStateFlow()

    private val _isSynthesizing = MutableStateFlow(false)
    val isSynthesizing: StateFlow<Boolean> = _isSynthesizing.asStateFlow()

    private val _progressFraction = MutableStateFlow(0f)
    val progressFraction: StateFlow<Float> = _progressFraction.asStateFlow()

    private val _statusLabel = MutableStateFlow("")
    val statusLabel: StateFlow<String> = _statusLabel.asStateFlow()

    private val _lastWavFile = MutableStateFlow<File?>(null)
    val lastWavFile: StateFlow<File?> = _lastWavFile.asStateFlow()

    private val _lastSpokenText = MutableStateFlow("")
    val lastSpokenText: StateFlow<String> = _lastSpokenText.asStateFlow()

    fun isModelReady(language: com.offlineai.app.core.storage.ShardyUiLanguage = com.offlineai.app.core.storage.ShardyUiLanguage.FA): Boolean =
        modelManager.isTtsReadyFor(language)

    fun setSpeechRate(rate: Float) {
        currentSpeed = rate.coerceIn(0.5f, 2.0f)
    }

    /**
     * Synthesizes and streams speech sentence-by-sentence in Persian, English, or Arabic.
     * If `messageId` is already playing, stops it (toggle behavior for chat bubbles).
     */
    fun speak(
        messageId: Long,
        text: String,
        rate: Float = currentSpeed,
        saveToHistory: Boolean = false,
        language: com.offlineai.app.core.storage.ShardyUiLanguage = com.offlineai.app.core.storage.ShardyUiLanguage.FA,
        onModelMissing: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            onError("متنی برای خواندن وارد نشده است.")
            return
        }

        if (_speakingMessageId.value == messageId &&
            (_playbackState.value == TtsPlaybackState.PLAYING || _playbackState.value == TtsPlaybackState.PAUSED)
        ) {
            stop()
            return
        }

        val onnxFile = modelManager.ttsOnnxFileFor(language)
        val configFile = modelManager.ttsConfigFileFor(language)
        if (onnxFile == null || configFile == null || !modelManager.isTtsReadyFor(language)) {
            onError("بسته صدای «${language.nativeName}» هنوز دانلود نشده است. از صفحه مدل‌ها آن را دانلود کنید.")
            onModelMissing()
            return
        }

        val espeakVoice = when (language) {
            com.offlineai.app.core.storage.ShardyUiLanguage.FA -> "fa"
            com.offlineai.app.core.storage.ShardyUiLanguage.EN -> "en-us"
            com.offlineai.app.core.storage.ShardyUiLanguage.AR -> "ar"
        }

        stop()
        currentSpeed = rate.coerceIn(0.5f, 2.0f)
        val sentences = PersianTtsNormalizer.splitIntoSentences(clean)
        if (sentences.isEmpty()) {
            onError("متن واردشده حاوی کلمه قابل خواندن نبود.")
            return
        }

        stopFlag.set(false)
        pausedFlag.set(false)
        _speakingMessageId.value = messageId
        _isSynthesizing.value = true
        _playbackState.value = TtsPlaybackState.PLAYING
        _progressFraction.value = 0f
        _statusLabel.value = "در حال آماده‌سازی صدای شاردی (${language.nativeName})..."
        _lastSpokenText.value = clean

        activeJob = scope.launch {
            val allPcm = ByteArrayOutputStream()
            var sampleRate = 22_050
            var totalSamplesWritten = 0L
            try {
                val cfgRes = engine.ensureLoaded(onnxFile, configFile)
                val cfg = cfgRes.getOrElse { err ->
                    throw IllegalStateException(
                        err.message ?: "بارگذاری «صدای شاردی» ناموفق بود. فایل را از صفحه مدل‌ها بررسی کنید."
                    )
                }
                sampleRate = cfg.sampleRate

                val chunkChannel = Channel<Pair<Int, ShortArray>>(capacity = 2)
                val producerJob = launch {
                    try {
                        for ((idx, sentence) in sentences.withIndex()) {
                            if (stopFlag.get() || !isActive) break
                            val res = engine.synthesizeSentence(
                                sentence = sentence,
                                speed = currentSpeed,
                                onnxFile = onnxFile,
                                configFile = configFile,
                                defaultVoice = espeakVoice
                            )
                            val pcm = res.getOrElse { err ->
                                throw IllegalStateException(err.message ?: "خطا در تولید صدا.")
                            }
                            if (pcm.isNotEmpty() && !stopFlag.get()) {
                                chunkChannel.send(idx to pcm)
                            }
                        }
                    } finally {
                        chunkChannel.close()
                    }
                }

                val track = createAudioTrack(sampleRate)
                activeTrack = track
                track.play()

                var firstChunkStarted = false
                val totalSentences = sentences.size.coerceAtLeast(1)
                val pauseSamples = (sampleRate * 0.14f).toInt()
                val pauseSilence = ShortArray(pauseSamples)

                for ((idx, pcm) in chunkChannel) {
                    if (stopFlag.get() || !isActive) break
                    if (!firstChunkStarted) {
                        firstChunkStarted = true
                        _isSynthesizing.value = false
                    }
                    _statusLabel.value = if (totalSentences > 1) {
                        "در حال پخش جمله ${idx + 1} از $totalSentences"
                    } else {
                        "در حال پخش صدای شاردی..."
                    }

                    writePcmChunkRespectingPause(track, pcm, allPcm, idx, totalSentences)
                    totalSamplesWritten += pcm.size

                    if (idx < totalSentences - 1 && !stopFlag.get()) {
                        writePcmChunkRespectingPause(track, pauseSilence, allPcm, idx + 1, totalSentences)
                        totalSamplesWritten += pauseSilence.size
                    }
                }

                producerJob.join()

                if (!stopFlag.get() && isActive && allPcm.size() > 0) {
                    // Let remaining AudioTrack buffer finish cleanly
                    delay(120L)
                    val durationSec = totalSamplesWritten.toFloat() / sampleRate.coerceAtLeast(1)
                    val wavBytes = allPcm.toByteArray()
                    val shorts = bytesToShortArray(wavBytes)
                    val cachedFile = if (saveToHistory) {
                        historyRepository.newWavFile().also { f ->
                            ShardyWavWriter.writeWavFile(shorts, sampleRate, f)
                        }
                    } else {
                        File(appContext.cacheDir, "tts_exports/last_shardy_voice.wav").also { f ->
                            ShardyWavWriter.writeWavFile(shorts, sampleRate, f)
                        }
                    }
                    _lastWavFile.value = cachedFile
                    if (saveToHistory) {
                        historyRepository.addEntry(clean, durationSec, cachedFile)
                    }
                    _progressFraction.value = 1f
                    _statusLabel.value = "پخش به پایان رسید"
                }
            } catch (_: CancellationException) {
                // Expected on stop()
            } catch (e: OutOfMemoryError) {
                scope.launch { engine.release() }
                onError("حافظه گوشی کافی نیست. چند برنامه باز را ببندید و دوباره تلاش کنید.")
            } catch (e: Exception) {
                val msg = e.message?.takeIf { it.isNotBlank() }
                    ?: "پخش صدای شاردی با خطا مواجه شد. دوباره تلاش کنید."
                onError(msg)
            } finally {
                _isSynthesizing.value = false
                if (!pausedFlag.get()) {
                    releaseActiveTrack()
                    _playbackState.value = TtsPlaybackState.IDLE
                    _speakingMessageId.value = null
                    if (stopFlag.get()) {
                        _progressFraction.value = 0f
                        _statusLabel.value = ""
                    }
                }
            }
        }
    }

    /**
     * Replays a previously cached `.wav` file from history immediately (zero re-synthesis!).
     */
    fun replayWavFile(
        entryId: Long,
        wavFile: File,
        displayText: String,
        onError: (String) -> Unit = {}
    ) {
        if (!wavFile.exists() || wavFile.length() <= 44L) {
            onError("فایل صوتی این مورد در دسترس نیست؛ دوباره روی «پخش صدا» بزنید.")
            return
        }
        stop()
        stopFlag.set(false)
        pausedFlag.set(false)
        _speakingMessageId.value = entryId
        _isSynthesizing.value = false
        _playbackState.value = TtsPlaybackState.PLAYING
        _progressFraction.value = 0f
        _statusLabel.value = "در حال پخش از تاریخچه..."
        _lastWavFile.value = wavFile
        _lastSpokenText.value = displayText

        activeJob = scope.launch {
            try {
                val (sr, pcm) = readWavPcm16(wavFile)
                val track = createAudioTrack(sr)
                activeTrack = track
                track.play()
                writePcmChunkRespectingPause(track, pcm, null, 0, 1)
                if (!stopFlag.get() && isActive) {
                    delay(100L)
                    _progressFraction.value = 1f
                    _statusLabel.value = "پخش به پایان رسید"
                }
            } catch (_: CancellationException) {
            } catch (_: Exception) {
                onError("امکان پخش این فایل صوتی وجود ندارد.")
            } finally {
                releaseActiveTrack()
                _playbackState.value = TtsPlaybackState.IDLE
                _speakingMessageId.value = null
            }
        }
    }

    /**
     * Synthesizes full text directly to a WAV file without playing (for Save / Share actions).
     */
    suspend fun synthesizeToWavFile(
        text: String,
        speed: Float = currentSpeed
    ): Result<File> = runCatching {
        val clean = text.trim()
        if (clean.isEmpty()) throw IllegalStateException("متنی برای تبدیل به صوت وارد نشده است.")
        val onnxFile = modelManager.persianTtsOnnxFile()
        val configFile = modelManager.persianTtsConfigFile()
        if (onnxFile == null || configFile == null || !modelManager.isPersianTtsReady()) {
            throw IllegalStateException("«صدای شاردی» هنوز دانلود نشده است. ابتدا آن را از صفحه مدل‌ها دانلود کنید.")
        }
        val sentences = PersianTtsNormalizer.splitIntoSentences(clean)
        if (sentences.isEmpty()) throw IllegalStateException("متن قابل تبدیل نیست.")

        val cfg = engine.ensureLoaded(onnxFile, configFile).getOrThrow()
        val pauseSilence = ShortArray((cfg.sampleRate * 0.14f).toInt())
        val all = ByteArrayOutputStream()
        var totalSamples = 0L

        for ((idx, sentence) in sentences.withIndex()) {
            val pcm = engine.synthesizeSentence(sentence, speed, onnxFile, configFile).getOrThrow()
            appendShorts(all, pcm)
            totalSamples += pcm.size
            if (idx < sentences.size - 1) {
                appendShorts(all, pauseSilence)
                totalSamples += pauseSilence.size
            }
        }
        val out = historyRepository.newWavFile()
        ShardyWavWriter.writeWavFile(bytesToShortArray(all.toByteArray()), cfg.sampleRate, out)
        val durationSec = totalSamples.toFloat() / cfg.sampleRate.coerceAtLeast(1)
        historyRepository.addEntry(clean, durationSec, out)
        _lastWavFile.value = out
        _lastSpokenText.value = clean
        out
    }

    fun pause() {
        if (_playbackState.value != TtsPlaybackState.PLAYING) return
        pausedFlag.set(true)
        runCatching { activeTrack?.pause() }
        _playbackState.value = TtsPlaybackState.PAUSED
        _statusLabel.value = "متوقف‌شده"
    }

    fun resume() {
        if (_playbackState.value != TtsPlaybackState.PAUSED) return
        pausedFlag.set(false)
        runCatching { activeTrack?.play() }
        _playbackState.value = TtsPlaybackState.PLAYING
        _statusLabel.value = "در حال پخش صدای شاردی..."
    }

    fun stop() {
        stopFlag.set(true)
        pausedFlag.set(false)
        activeJob?.cancel()
        activeJob = null
        releaseActiveTrack()
        _isSynthesizing.value = false
        _playbackState.value = TtsPlaybackState.IDLE
        _speakingMessageId.value = null
        _progressFraction.value = 0f
        _statusLabel.value = ""
    }

    fun release() {
        stop()
        scope.launch { engine.release() }
    }

    private suspend fun writePcmChunkRespectingPause(
        track: AudioTrack,
        pcm: ShortArray,
        capture: ByteArrayOutputStream?,
        chunkIndex: Int,
        totalChunks: Int
    ) {
        if (capture != null && capture.size() < 22_050 * 2 * 300) appendShorts(capture, pcm)
        var offset = 0
        val sliceSize = 1024
        while (offset < pcm.size && !stopFlag.get()) {
            while (pausedFlag.get() && !stopFlag.get()) {
                delay(40L)
            }
            if (stopFlag.get()) break
            val count = minOf(sliceSize, pcm.size - offset)
            val written = track.write(pcm, offset, count)
            if (written < 0) break
            offset += if (written > 0) written else count
            val inChunk = offset.toFloat() / pcm.size.coerceAtLeast(1)
            _progressFraction.value = ((chunkIndex + inChunk) / totalChunks.coerceAtLeast(1)).coerceIn(0f, 1f)
        }
    }

    private fun createAudioTrack(sampleRate: Int): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRate / 4)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf * 2)
            .build()
    }

    private fun releaseActiveTrack() {
        val track = activeTrack
        activeTrack = null
        if (track != null) {
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private fun appendShorts(out: ByteArrayOutputStream, shorts: ShortArray) {
        val buf = ByteBuffer.allocate(shorts.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (s in shorts) buf.putShort(s)
        out.write(buf.array())
    }

    private fun bytesToShortArray(bytes: ByteArray): ShortArray {
        val out = ShortArray(bytes.size / 2)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(out)
        return out
    }

    private fun readWavPcm16(file: File): Pair<Int, ShortArray> {
        RandomAccessFile(file, "r").use { raf ->
            val header = ByteArray(44)
            raf.readFully(header)
            val sr = ByteBuffer.wrap(header, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.coerceIn(8000, 48000)
            val dataLen = (raf.length() - 44L).toInt().coerceAtLeast(0)
            val pcmBytes = ByteArray(dataLen)
            raf.readFully(pcmBytes)
            return sr to bytesToShortArray(pcmBytes)
        }
    }
}
