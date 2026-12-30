package com.offlineai.app.engine.chat

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

enum class TtsPlaybackState {
    IDLE,
    PLAYING,
    PAUSED
}

/**
 * Enhanced Android TextToSpeech controller supporting:
 * - Speed control (0.5x to 2.0x)
 * - Sentence-chunked Play, Pause, Resume, and Stop
 * - Quick read-aloud toggle for individual chat messages
 */
class AndroidTtsSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var pendingAction: (() -> Unit)? = null

    private var sentences: List<String> = emptyList()
    private var currentSentenceIndex: Int = 0
    private var activeId: Long = -1L
    private var speechRate: Float = 1.0f

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _playbackState = MutableStateFlow(TtsPlaybackState.IDLE)
    val playbackState: StateFlow<TtsPlaybackState> = _playbackState.asStateFlow()

    private val _progressFraction = MutableStateFlow(0f)
    val progressFraction: StateFlow<Float> = _progressFraction.asStateFlow()

    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.5f, 2.0f)
        runCatching { tts?.setSpeechRate(speechRate) }
    }

    fun speak(messageId: Long, text: String, rate: Float = speechRate, onUnavailable: (String) -> Unit = {}) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        if (_speakingMessageId.value == messageId && _playbackState.value == TtsPlaybackState.PLAYING) {
            stop()
            return
        }

        speechRate = rate.coerceIn(0.5f, 2.0f)
        val split = splitIntoSentences(clean)
        if (split.isEmpty()) return

        ensureInitialized(onUnavailable) {
            activeId = messageId
            sentences = split
            currentSentenceIndex = 0
            speakCurrentSentence()
        }
    }

    fun pause() {
        if (_playbackState.value != TtsPlaybackState.PLAYING) return
        runCatching { tts?.stop() }
        _playbackState.value = TtsPlaybackState.PAUSED
    }

    fun resume(onUnavailable: (String) -> Unit = {}) {
        if (_playbackState.value != TtsPlaybackState.PAUSED || sentences.isEmpty()) return
        ensureInitialized(onUnavailable) {
            speakCurrentSentence()
        }
    }

    fun stop() {
        pendingAction = null
        runCatching { tts?.stop() }
        sentences = emptyList()
        currentSentenceIndex = 0
        activeId = -1L
        _speakingMessageId.value = null
        _playbackState.value = TtsPlaybackState.IDLE
        _progressFraction.value = 0f
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        isInitialized = false
    }

    private fun ensureInitialized(onUnavailable: (String) -> Unit, action: () -> Unit) {
        if (tts != null && isInitialized) {
            action()
            return
        }
        pendingAction = action
        if (tts == null) {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isInitialized = true
                    configureEngine()
                    val pending = pendingAction
                    pendingAction = null
                    pending?.invoke()
                } else {
                    pendingAction = null
                    _playbackState.value = TtsPlaybackState.IDLE
                    _speakingMessageId.value = null
                    onUnavailable("موتور خواندن متن (TTS) روی این گوشی فعال نیست.")
                }
            }
        }
    }

    private fun configureEngine() {
        val engine = tts ?: return
        val faLocale = Locale("fa", "IR")
        val res = engine.setLanguage(faLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.getDefault())
        }
        engine.setSpeechRate(speechRate)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                if (_playbackState.value != TtsPlaybackState.PLAYING) return
                val next = currentSentenceIndex + 1
                if (next < sentences.size) {
                    currentSentenceIndex = next
                    speakCurrentSentence()
                } else {
                    _playbackState.value = TtsPlaybackState.IDLE
                    _speakingMessageId.value = null
                    _progressFraction.value = 1f
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _playbackState.value = TtsPlaybackState.IDLE
                _speakingMessageId.value = null
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                _playbackState.value = TtsPlaybackState.IDLE
                _speakingMessageId.value = null
            }
        })
    }

    private fun speakCurrentSentence() {
        val engine = tts ?: return
        val idx = currentSentenceIndex
        if (idx !in sentences.indices) {
            stop()
            return
        }
        engine.setSpeechRate(speechRate)
        _speakingMessageId.value = activeId
        _playbackState.value = TtsPlaybackState.PLAYING
        _progressFraction.value = (idx.toFloat() / sentences.size.coerceAtLeast(1)).coerceIn(0f, 1f)
        val uttId = "shardy_${activeId}_${idx}_${UUID.randomUUID()}"
        engine.speak(sentences[idx], TextToSpeech.QUEUE_FLUSH, null, uttId)
    }

    private fun splitIntoSentences(text: String): List<String> {
        val raw = text.split(Regex("(?<=[.!?؟\\n])\\s+"))
        val out = ArrayList<String>()
        for (part in raw) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.length <= 240) {
                out.add(trimmed)
            } else {
                var offset = 0
                while (offset < trimmed.length) {
                    val end = (offset + 220).coerceAtMost(trimmed.length)
                    out.add(trimmed.substring(offset, end).trim())
                    offset = end
                }
            }
        }
        return out
    }
}
