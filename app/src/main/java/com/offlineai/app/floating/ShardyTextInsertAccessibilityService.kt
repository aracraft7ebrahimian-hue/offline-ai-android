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
 * Privacy-strict AccessibilityService for Shardy Floating Voice-to-Text (Wispr Flow style).
 *
 * PRIVACY GUARANTEE:
 * - Never reads, logs, stores, or transmits text from any other app in background events.
 * - [onAccessibilityEvent] checks ONLY a boolean focus flag (`focused.isEditable && !focused.isPassword`)
 *   so the minimal floating icon appears ONLY when typing inside a text field and stays hidden otherwise.
 * - Only writes spoken text into the currently focused editable field at the exact moment the user taps
 *   "قطع و درج" (or finishes floating recording in Direct Insert mode).
 */
class ShardyTextInsertAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var instance: ShardyTextInsertAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnectedFlow: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _isTextFieldFocused = MutableStateFlow(false)
        val isTextFieldFocusedFlow: StateFlow<Boolean> = _isTextFieldFocused.asStateFlow()

        private val _activePackage = MutableStateFlow<String?>(null)
        val activePackageFlow: StateFlow<String?> = _activePackage.asStateFlow()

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
         * Reads ONLY the currently highlighted text when the user EXPLICITLY taps
         * «خواندن متن انتخاب‌شده» in the floating quick menu. Strictly skips password fields
         * and is never called passively or in background events.
         */
        fun getSelectedTextOnDemand(): String? {
            val svc = instance ?: return null
            return runCatching {
                val root = svc.rootInActiveWindow ?: return@runCatching null
                svc.findSelectedText(root)?.trim()?.takeIf { it.isNotEmpty() }
            }.getOrNull()
        }

        fun getActiveHostPackageName(): String? {
            val svc = instance ?: return null
            return runCatching { svc.rootInActiveWindow?.packageName?.toString() }.getOrNull()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        refreshInputFocusState()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Privacy-strict: ONLY inspects boolean editable focus & active package;
        // NEVER accesses node.text or event.text in background events.
        if (event == null) return
        val pkg = event.packageName?.toString()
        // Ignore our own overlay window events so tapping the floating pill never clears focus state
        if (pkg == packageName && event.eventType != AccessibilityEvent.TYPE_VIEW_FOCUSED) {
            return
        }
        refreshInputFocusState()
    }

    private fun refreshInputFocusState() {
        val state = runCatching {
            val root = rootInActiveWindow ?: return@runCatching Pair(false, null as String?)
            val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            val eligible = focused != null && FloatingVisibilityPolicy.isEditableInputEligible(
                isEditable = focused.isEditable,
                isPassword = focused.isPassword
            )
            Pair(eligible, root.packageName?.toString())
        }.getOrDefault(Pair(false, null))

        if (_isTextFieldFocused.value != state.first) {
            _isTextFieldFocused.value = state.first
        }
        if (state.second != null && state.second != packageName) {
            _activePackage.value = state.second
        }
    }

    override fun onInterrupt() {
        // Nothing to cancel
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        _isTextFieldFocused.value = false
        _activePackage.value = null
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

    private fun findSelectedText(node: AccessibilityNodeInfo?): String? {
        if (node == null || node.isPassword) return null
        val start = node.textSelectionStart
        val end = node.textSelectionEnd
        val text = node.text
        if (text != null && start >= 0 && end > start && end <= text.length) {
            return text.subSequence(start, end).toString()
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findSelectedText(child)
            if (!found.isNullOrBlank()) return found
        }
        return null
    }
}
