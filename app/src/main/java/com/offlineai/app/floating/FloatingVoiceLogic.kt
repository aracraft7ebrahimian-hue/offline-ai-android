package com.offlineai.app.floating

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

data class FloatingBubbleSettings(
    val sizeDp: Int = 60,
    val opacity: Float = 0.95f,
    val silenceTimeoutSec: Int = 3,
    val autoCopyEnabled: Boolean = true,
    val bubbleFontSizeSp: Float = 15f
) {
    val silenceTimeoutMs: Long get() = silenceTimeoutSec.coerceIn(1, 10) * 1000L
}

/**
 * Pure, deterministic silence auto-stop tracker for floating voice recording.
 *
 * Behavior:
 * - Waits until speech is detected (via audio RMS >= [rmsSpeechThreshold] or non-empty ASR text).
 * - Once speech has occurred, tracks continuous silence; triggers auto-stop when continuous silence
 *   reaches [silenceThresholdMs].
 * - If no speech ever starts within [initialNoSpeechTimeoutMs], stops automatically to avoid
 *   keeping the microphone open and draining battery.
 */
class SilenceAutoStopTracker(
    private val silenceThresholdMs: Long = 3_000L,
    private val rmsSpeechThreshold: Float = 0.035f,
    private val initialNoSpeechTimeoutMs: Long = 15_000L
) {
    private var startedAtMs: Long = -1L
    private var hasDetectedSpeech: Boolean = false
    private var lastSpeechAtMs: Long = -1L
    private var lastObservedTextLen: Int = 0

    fun reset(nowMs: Long) {
        startedAtMs = nowMs
        hasDetectedSpeech = false
        lastSpeechAtMs = -1L
        lastObservedTextLen = 0
    }

    /**
     * Feed a new audio frame / ASR text snapshot and return true if recording should auto-stop.
     */
    fun onSample(nowMs: Long, audioRms: Float, currentText: String): Boolean {
        if (startedAtMs < 0L) {
            startedAtMs = nowMs
        }

        val cleanLen = currentText.trim().length
        val textGrew = cleanLen > lastObservedTextLen
        if (textGrew) {
            lastObservedTextLen = cleanLen
        }

        val isVoiceActive = audioRms >= rmsSpeechThreshold || textGrew
        if (isVoiceActive) {
            hasDetectedSpeech = true
            lastSpeechAtMs = nowMs
            return false
        }

        if (hasDetectedSpeech) {
            val silentForMs = nowMs - lastSpeechAtMs
            return silentForMs >= silenceThresholdMs.coerceAtLeast(1_000L)
        }

        // No speech detected since start -> stop safely after initial timeout
        return (nowMs - startedAtMs) >= initialNoSpeechTimeoutMs
    }

    fun hasSpeech(): Boolean = hasDetectedSpeech
}

interface ClipboardWriter {
    fun copyText(label: String, text: String): Boolean
}

class AndroidClipboardWriter(private val context: Context) : ClipboardWriter {
    override fun copyText(label: String, text: String): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        }.getOrDefault(false)
    }
}

data class FloatingCopyOutcome(
    val copied: Boolean,
    val sanitizedText: String,
    val userMessageFa: String
)

object FloatingClipboardHelper {
    const val COPY_SUCCESS_MESSAGE_FA = "کپی شد، بچسبان و بفرست"
    const val SAVED_WITHOUT_COPY_MESSAGE_FA = "متن در تاریخچه ذخیره شد"
    const val EMPTY_SPEECH_MESSAGE_FA = "صدایی تشخیص داده نشد"

    fun finalizeText(
        rawText: String,
        autoCopyEnabled: Boolean,
        writer: ClipboardWriter,
        label: String = "Shardy"
    ): FloatingCopyOutcome {
        val clean = rawText.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) {
            return FloatingCopyOutcome(
                copied = false,
                sanitizedText = "",
                userMessageFa = EMPTY_SPEECH_MESSAGE_FA
            )
        }
        if (!autoCopyEnabled) {
            return FloatingCopyOutcome(
                copied = false,
                sanitizedText = clean,
                userMessageFa = SAVED_WITHOUT_COPY_MESSAGE_FA
            )
        }
        val ok = writer.copyText(label, clean)
        return FloatingCopyOutcome(
            copied = ok,
            sanitizedText = clean,
            userMessageFa = if (ok) COPY_SUCCESS_MESSAGE_FA else "خطا در کپی به کلیپ‌بورد"
        )
    }

    fun buildHistoryTitle(text: String, maxChars: Int = 44): String {
        val clean = text.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return "ضبط شناور"
        return if (clean.length <= maxChars) clean else clean.take(maxChars).trimEnd() + "…"
    }
}
