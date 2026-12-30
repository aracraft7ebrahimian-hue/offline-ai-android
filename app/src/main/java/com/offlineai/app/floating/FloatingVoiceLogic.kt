package com.offlineai.app.floating

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

enum class FloatingDeliveryMode(val id: String, val titleFa: String) {
    DIRECT_INSERT("direct_insert", "درج مستقیم در کادر متن"),
    CLIPBOARD("clipboard", "کپی در کلیپ‌بورد");

    companion object {
        fun fromId(id: String?): FloatingDeliveryMode =
            entries.find { it.id == id } ?: DIRECT_INSERT
    }
}

enum class FloatingDockSide(val id: String, val titleFa: String) {
    RIGHT("right", "سمت راست"),
    LEFT("left", "سمت چپ");

    companion object {
        fun fromId(id: String?): FloatingDockSide =
            entries.find { it.id == id } ?: RIGHT
    }
}

enum class FloatingVisibilityMode(val id: String, val titleFa: String) {
    ONLY_WHEN_TYPING("only_when_typing", "فقط موقع نوشتن"),
    ALWAYS("always", "نمایش همیشه");

    companion object {
        fun fromId(id: String?): FloatingVisibilityMode =
            entries.find { it.id == id } ?: ONLY_WHEN_TYPING
    }
}

data class FloatingBubbleSettings(
    val sizeDp: Int = DEFAULT_SIZE_DP,
    val opacity: Float = 0.94f,
    val dockSide: FloatingDockSide = FloatingDockSide.RIGHT,
    val visibilityMode: FloatingVisibilityMode = FloatingVisibilityMode.ONLY_WHEN_TYPING,
    val silenceAutoStopEnabled: Boolean = false,
    val silenceTimeoutSec: Int = 3,
    val autoCopyEnabled: Boolean = true,
    val deliveryMode: FloatingDeliveryMode = FloatingDeliveryMode.DIRECT_INSERT,
    val bubbleFontSizeSp: Float = 14f,
    val smartCleanupEnabled: Boolean = true,
    val toneAdaptEnabled: Boolean = true
) {
    val silenceTimeoutMs: Long get() = silenceTimeoutSec.coerceIn(2, 6) * 1000L

    companion object {
        const val MIN_SIZE_DP = 32
        const val MAX_SIZE_DP = 52
        const val DEFAULT_SIZE_DP = 40
    }
}

/**
 * Pure, deterministic Wispr-Flow-style visibility & gesture policy.
 * Guarantees the floating pill appears ONLY when typing in an editable input (default mode),
 * stays completely hidden with zero background CPU work otherwise, and supports drag-to-edge hiding.
 */
object FloatingVisibilityPolicy {

    /**
     * Evaluates whether the minimal floating pill should be visible right now.
     */
    fun shouldShowIcon(
        visibilityMode: FloatingVisibilityMode,
        isAccessibilityConnected: Boolean,
        isTextFieldFocused: Boolean,
        isRecording: Boolean,
        isProcessing: Boolean,
        isManuallyHidden: Boolean,
        isKeyboardOpen: Boolean = true,
        manualOverrideVisible: Boolean = false
    ): Boolean {
        if (isManuallyHidden) return false
        if (isRecording || isProcessing || manualOverrideVisible) return true
        return when (visibilityMode) {
            FloatingVisibilityMode.ALWAYS -> true
            FloatingVisibilityMode.ONLY_WHEN_TYPING ->
                isAccessibilityConnected && isTextFieldFocused && isKeyboardOpen
        }
    }

    /**
     * Evaluates whether an active window focus state counts as an eligible editable text field.
     * Password inputs are strictly excluded for user privacy.
     */
    fun isEditableInputEligible(
        isEditable: Boolean,
        isPassword: Boolean
    ): Boolean = isEditable && !isPassword

    /**
     * Detects a deliberate drag-to-screen-edge gesture to temporarily hide the floating pill
     * (restorable anytime from the persistent notification).
     */
    fun shouldHideOnEdgeDrag(
        startX: Float,
        endX: Float,
        screenWidthPx: Int,
        edgeThresholdPx: Float,
        minDragPx: Float
    ): Boolean {
        if (screenWidthPx <= 0) return false
        val draggedDist = kotlin.math.abs(endX - startX)
        if (draggedDist < minDragPx) return false
        val pushedLeftEdge = endX <= edgeThresholdPx && endX < startX
        val pushedRightEdge = endX >= (screenWidthPx - edgeThresholdPx) && endX > startX
        return pushedLeftEdge || pushedRightEdge
    }
}

/**
 * Pure, deterministic silence auto-stop tracker for floating voice recording (optional mode).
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

    fun onSample(nowMs: Long, audioRms: Float, currentText: String): Boolean {
        if (startedAtMs < 0L) startedAtMs = nowMs
        val cleanLen = currentText.trim().length
        val textGrew = cleanLen > lastObservedTextLen
        if (textGrew) lastObservedTextLen = cleanLen

        val isVoiceActive = audioRms >= rmsSpeechThreshold || textGrew
        if (isVoiceActive) {
            hasDetectedSpeech = true
            lastSpeechAtMs = nowMs
            return false
        }

        if (hasDetectedSpeech) {
            return (nowMs - lastSpeechAtMs) >= silenceThresholdMs.coerceAtLeast(1_000L)
        }
        return (nowMs - startedAtMs) >= initialNoSpeechTimeoutMs
    }

    fun hasSpeech(): Boolean = hasDetectedSpeech
}

/**
 * Pure, unit-testable cursor-aware text merger used by [ShardyTextInsertAccessibilityService].
 */
data class MergedTextCursor(
    val mergedText: String,
    val newCursorPosition: Int
)

object DirectTextInsertionHelper {
    fun mergeTextAtCursor(
        existingText: String,
        selectionStart: Int,
        selectionEnd: Int,
        textToInsert: String
    ): MergedTextCursor {
        val cleanInsert = textToInsert.trim()
        if (cleanInsert.isEmpty()) {
            val safeEnd = selectionEnd.coerceIn(0, existingText.length)
            return MergedTextCursor(existingText, safeEnd)
        }
        if (existingText.isEmpty()) {
            return MergedTextCursor(cleanInsert, cleanInsert.length)
        }

        val len = existingText.length
        val start = if (selectionStart in 0..len) selectionStart else len
        val end = if (selectionEnd in start..len) selectionEnd else start

        val before = existingText.substring(0, start)
        val after = existingText.substring(end)

        val needLeadingSpace = before.isNotEmpty() && !before.last().isWhitespace()
        val needTrailingSpace = after.isNotEmpty() && !after.first().isWhitespace()

        val sb = StringBuilder(before.length + cleanInsert.length + after.length + 2)
        sb.append(before)
        if (needLeadingSpace) sb.append(' ')
        sb.append(cleanInsert)
        val cursorPos = sb.length
        if (needTrailingSpace) sb.append(' ')
        sb.append(after)

        return MergedTextCursor(sb.toString(), cursorPos)
    }
}

interface DirectTextInserter {
    fun insertAtCursor(text: String): Boolean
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
    val insertedDirectly: Boolean,
    val copied: Boolean,
    val sanitizedText: String,
    val userMessageFa: String
)

object FloatingClipboardHelper {
    const val DIRECT_INSERT_SUCCESS_FA = "متن مستقیم درج شد"
    const val COPY_SUCCESS_MESSAGE_FA = "کپی شد، بچسبان"
    const val SAVED_WITHOUT_COPY_MESSAGE_FA = "متن در تاریخچه ذخیره شد"
    const val EMPTY_SPEECH_MESSAGE_FA = "صدایی تشخیص داده نشد"

    fun finalizeText(
        rawText: String,
        autoCopyEnabled: Boolean,
        writer: ClipboardWriter,
        label: String = "Shardy",
        deliveryMode: FloatingDeliveryMode = FloatingDeliveryMode.DIRECT_INSERT,
        directInserter: DirectTextInserter? = null
    ): FloatingCopyOutcome {
        val clean = rawText.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) {
            return FloatingCopyOutcome(
                insertedDirectly = false,
                copied = false,
                sanitizedText = "",
                userMessageFa = EMPTY_SPEECH_MESSAGE_FA
            )
        }

        // Attempt direct insertion into focused text field if selected and available
        if (deliveryMode == FloatingDeliveryMode.DIRECT_INSERT && directInserter != null) {
            if (directInserter.insertAtCursor(clean)) {
                return FloatingCopyOutcome(
                    insertedDirectly = true,
                    copied = false,
                    sanitizedText = clean,
                    userMessageFa = DIRECT_INSERT_SUCCESS_FA
                )
            }
            // Fallback seamlessly to clipboard copy when no editable input is focused
            val copiedOk = writer.copyText(label, clean)
            return FloatingCopyOutcome(
                insertedDirectly = false,
                copied = copiedOk,
                sanitizedText = clean,
                userMessageFa = if (copiedOk) COPY_SUCCESS_MESSAGE_FA else "خطا در کپی به کلیپ‌بورد"
            )
        }

        if (!autoCopyEnabled) {
            return FloatingCopyOutcome(
                insertedDirectly = false,
                copied = false,
                sanitizedText = clean,
                userMessageFa = SAVED_WITHOUT_COPY_MESSAGE_FA
            )
        }
        val ok = writer.copyText(label, clean)
        return FloatingCopyOutcome(
            insertedDirectly = false,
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
