package com.offlineai.app.engine.chat

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Lightweight wrapper around Android's built-in TextToSpeech for reading assistant responses aloud.
 */
class AndroidTtsSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var pendingSpeak: Pair<Long, String>? = null

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    fun speak(messageId: Long, text: String, onUnavailable: (String) -> Unit = {}) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        if (_speakingMessageId.value == messageId) {
            stop()
            return
        }

        if (tts == null) {
            pendingSpeak = messageId to clean
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isInitialized = true
                    configureLocale()
                    val pending = pendingSpeak
                    pendingSpeak = null
                    if (pending != null) {
                        speakInternal(pending.first, pending.second)
                    }
                } else {
                    pendingSpeak = null
                    _speakingMessageId.value = null
                    onUnavailable("موتور خواندن متن (TTS) روی این گوشی در دسترس نیست.")
                }
            }
            return
        }

        if (!isInitialized) {
            pendingSpeak = messageId to clean
            return
        }

        speakInternal(messageId, clean)
    }

    private fun configureLocale() {
        val engine = tts ?: return
        val faLocale = Locale("fa", "IR")
        val res = engine.setLanguage(faLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.getDefault())
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                _speakingMessageId.value = null
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _speakingMessageId.value = null
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                _speakingMessageId.value = null
            }
        })
    }

    private fun speakInternal(messageId: Long, text: String) {
        val engine = tts ?: return
        engine.stop()
        _speakingMessageId.value = messageId
        val utteranceId = "msg_${messageId}_${UUID.randomUUID()}"
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
        pendingSpeak = null
        runCatching { tts?.stop() }
        _speakingMessageId.value = null
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        isInitialized = false
    }
}
