package com.offlineai.app.floating

import android.view.inputmethod.InputConnection

/**
 * Dual-path streaming text insertion bridge (Section 8.1):
 * 1. [InputConnectionStreamingBridge]: When an InputConnection is available (e.g., IME or in-app editor),
 *    wraps each word-diff update in beginBatchEdit/endBatchEdit, locks stable words via commitText,
 *    and renders uncertain trailing words via setComposingText without moving prior text or flickering.
 * 2. [AccessibilityCommittedStreamingBridge]: Because Android does NOT expose InputConnection for
 *    third-party apps to AccessibilityService overlays (Telegram, WhatsApp, Chrome, SMS), uncertain
 *    trailing words remain smoothly inside the Liquid Glass floating pill, and finalized/committed
 *    text is inserted cleanly at the cursor via ShardyTextInsertAccessibilityService.
 */
interface StreamingTextBridge {
    fun applyStreamingUpdate(state: StreamingTranscriptState): Boolean
    fun commitFinal(finalText: String): Boolean
}

class InputConnectionStreamingBridge(
    private val inputConnection: InputConnection
) : StreamingTextBridge {

    private var committedCharCount = 0

    override fun applyStreamingUpdate(state: StreamingTranscriptState): Boolean {
        inputConnection.beginBatchEdit()
        return try {
            if (state.selfCorrectionRewroteCommitted && committedCharCount > 0) {
                inputConnection.finishComposingText()
                inputConnection.deleteSurroundingText(committedCharCount, 0)
                if (state.committedText.isNotEmpty()) {
                    inputConnection.commitText(state.committedText, 1)
                    committedCharCount = state.committedText.length
                } else {
                    committedCharCount = 0
                }
            } else if (state.newlyCommittedDelta.isNotEmpty()) {
                val prefixSpace = if (committedCharCount > 0) " " else ""
                val chunk = prefixSpace + state.newlyCommittedDelta
                inputConnection.commitText(chunk, 1)
                committedCharCount += chunk.length
            }

            if (state.composingText.isNotEmpty()) {
                val prefixSpace = if (committedCharCount > 0) " " else ""
                inputConnection.setComposingText(prefixSpace + state.composingText, 1)
            } else {
                inputConnection.finishComposingText()
            }
            true
        } finally {
            inputConnection.endBatchEdit()
        }
    }

    override fun commitFinal(finalText: String): Boolean {
        inputConnection.beginBatchEdit()
        return try {
            inputConnection.finishComposingText()
            if (committedCharCount > 0) {
                inputConnection.deleteSurroundingText(committedCharCount, 0)
            }
            val clean = finalText.trim()
            if (clean.isNotEmpty()) {
                inputConnection.commitText(clean, 1)
            }
            committedCharCount = 0
            true
        } finally {
            inputConnection.endBatchEdit()
        }
    }
}

class AccessibilityCommittedStreamingBridge(
    private val directInserter: DirectTextInserter
) : StreamingTextBridge {

    override fun applyStreamingUpdate(state: StreamingTranscriptState): Boolean {
        // Uncertain trailing words stay inside the Liquid Glass floating pill to guarantee
        // zero flicker, zero duplicate words, and zero cursor jumps in third-party apps without InputConnection.
        return false
    }

    override fun commitFinal(finalText: String): Boolean {
        val clean = finalText.trim()
        if (clean.isEmpty()) return false
        return directInserter.insertAtCursor(clean)
    }
}
