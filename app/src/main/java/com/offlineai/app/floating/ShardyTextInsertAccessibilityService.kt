package com.offlineai.app.floating

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Privacy-strict AccessibilityService for Shardy Floating Voice-to-Text.
 *
 * PRIVACY GUARANTEE:
 * - Never reads, logs, stores, or transmits text from any other app in background events.
 * - [onAccessibilityEvent] is intentionally a no-op.
 * - Only inspects the currently focused editable field at the exact moment the user taps
 *   "قطع و درج" (or finishes floating recording in Direct Insert mode) to insert their spoken
 *   text right at the cursor position.
 */
class ShardyTextInsertAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var instance: ShardyTextInsertAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnectedFlow: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isServiceEnabled(context: Context): Boolean {
            if (instance != null) return true
            return runCatching {
                val expected = ComponentName(context, ShardyTextInsertAccessibilityService::class.java).flattenToString()
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                enabled.split(':').any { it.equals(expected, ignoreCase = true) }
            }.getOrDefault(false)
        }

        fun insertTextAtCursor(text: String): Boolean {
            val svc = instance ?: return false
            return svc.performDirectInsert(text)
        }

        /**
         * Returns ONLY the package name of the currently active window (for optional Email vs Messenger tone).
         * Never reads or accesses any user text from other apps.
         */
        fun getActiveHostPackageName(): String? {
            val svc = instance ?: return null
            return runCatching { svc.rootInActiveWindow?.packageName?.toString() }.getOrNull()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally NO-OP: never read, store, or inspect any content passively.
    }

    override fun onInterrupt() {
        // Nothing to cancel
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    private fun performDirectInsert(textToInsert: String): Boolean {
        val clean = textToInsert.trim()
        if (clean.isEmpty()) return false

        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        return try {
            if (!focused.isEditable) return false

            val existing = if (focused.isShowingHintText) {
                ""
            } else {
                focused.text?.toString().orEmpty()
            }
            val selStart = focused.textSelectionStart
            val selEnd = focused.textSelectionEnd

            val merged = DirectTextInsertionHelper.mergeTextAtCursor(
                existingText = existing,
                selectionStart = selStart,
                selectionEnd = selEnd,
                textToInsert = clean
            )

            val setArgs = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, merged.mergedText)
            }
            val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, setArgs)
            if (ok) {
                val selArgs = Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, merged.newCursorPosition)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, merged.newCursorPosition)
                }
                runCatching { focused.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs) }
            }
            ok
        } catch (_: Throwable) {
            false
        }
    }
}
