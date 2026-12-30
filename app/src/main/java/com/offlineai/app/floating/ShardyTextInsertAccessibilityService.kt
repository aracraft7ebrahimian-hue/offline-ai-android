package com.offlineai.app.floating

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Privacy-strict AccessibilityService for Shardy Floating Voice-to-Text (Wispr Flow style).
 *
 * PRIVACY GUARANTEE:
 * - Never reads, logs, stores, or transmits text from any other app in background events.
 * - [onAccessibilityEvent] inspects ONLY boolean editable focus (`focused.isEditable && !focused.isPassword`)
 *   and whether the soft keyboard window (`TYPE_INPUT_METHOD`) is open, so the Wispr Flow pill appears
 *   ONLY when typing with the keyboard visible and stays completely hidden otherwise.
 * - Only writes spoken text into the currently focused editable field at the exact moment the user taps
 *   ✓ / «قطع و درج».
 */
class ShardyTextInsertAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var instance: ShardyTextInsertAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnectedFlow: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _isTextFieldFocused = MutableStateFlow(false)
        val isTextFieldFocusedFlow: StateFlow<Boolean> = _isTextFieldFocused.asStateFlow()

        private val _isKeyboardOpen = MutableStateFlow(false)
        val isKeyboardOpenFlow: StateFlow<Boolean> = _isKeyboardOpen.asStateFlow()

        private val _keyboardHeightPx = MutableStateFlow(0)
        val keyboardHeightPxFlow: StateFlow<Int> = _keyboardHeightPx.asStateFlow()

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
            val svc = instance ?: return _activePackage.value
            return runCatching { svc.rootInActiveWindow?.packageName?.toString() }.getOrNull() ?: _activePackage.value
        }

        internal fun updateStateForTesting(
            connected: Boolean,
            focused: Boolean,
            keyboardOpen: Boolean,
            hostPackage: String? = null,
            keyboardHeightPx: Int = if (keyboardOpen) 780 else 0
        ) {
            _isConnected.value = connected
            _isTextFieldFocused.value = focused
            _isKeyboardOpen.value = keyboardOpen
            _keyboardHeightPx.value = keyboardHeightPx
            _activePackage.value = hostPackage
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        refreshInputFocusState()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Privacy-strict: ONLY inspects boolean editable focus, IME window presence & active package;
        // NEVER accesses node.text or event.text in background events.
        if (event == null) return
        val pkg = event.packageName?.toString()
        if (pkg == packageName && event.eventType != AccessibilityEvent.TYPE_VIEW_FOCUSED) {
            return
        }
        refreshInputFocusState()
    }

    private fun refreshInputFocusState() {
        // 1. Inspect interactive windows for IME (soft keyboard) visibility & exact height
        var imeVisible: Boolean? = null
        var imeHeight = 0
        var appFocusedEditable = false
        var hostPkg: String? = null

        runCatching {
            val winList = windows
            if (!winList.isNullOrEmpty()) {
                var foundIme = false
                for (w in winList) {
                    if (w.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                        val rect = Rect()
                        w.getBoundsInScreen(rect)
                        if (rect.height() > 120) {
                            foundIme = true
                            imeHeight = rect.height()
                        }
                    }
                    if (w.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                        val wRoot = w.root ?: continue
                        val wPkg = wRoot.packageName?.toString()
                        if (wPkg == packageName) continue
                        val focused = wRoot.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                        if (focused != null && FloatingVisibilityPolicy.isEditableInputEligible(
                                isEditable = focused.isEditable,
                                isPassword = focused.isPassword
                            )
                        ) {
                            appFocusedEditable = true
                            hostPkg = wPkg
                        }
                    }
                }
                imeVisible = foundIme
            }
        }

        // 2. Fallback to rootInActiveWindow (covers OEMs where windows list omits active app)
        if (!appFocusedEditable) {
            runCatching {
                val root = rootInActiveWindow
                val focused = root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (focused != null && FloatingVisibilityPolicy.isEditableInputEligible(
                        isEditable = focused.isEditable,
                        isPassword = focused.isPassword
                    )
                ) {
                    appFocusedEditable = true
                    hostPkg = root.packageName?.toString()
                }
            }
        }

        val resolvedImeOpen = imeVisible ?: appFocusedEditable
        if (_isTextFieldFocused.value != appFocusedEditable) {
            _isTextFieldFocused.value = appFocusedEditable
        }
        if (_isKeyboardOpen.value != resolvedImeOpen) {
            _isKeyboardOpen.value = resolvedImeOpen
        }
        if (_keyboardHeightPx.value != imeHeight) {
            _keyboardHeightPx.value = imeHeight
        }
        if (hostPkg != null && hostPkg != packageName) {
            _activePackage.value = hostPkg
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
        _isKeyboardOpen.value = false
        _keyboardHeightPx.value = 0
        _activePackage.value = null
        super.onDestroy()
    }

    private fun performDirectInsert(textToInsert: String): Boolean {
        val clean = textToInsert.trim()
        if (clean.isEmpty()) return false

        // Search active window first, then fallback to interactive application windows (for Telegram/WhatsApp/Chrome/SMS)
        val focused = findFocusedEditableNode() ?: return false
        return try {
            if (!focused.isEditable || focused.isPassword) return false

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

    private fun findFocusedEditableNode(): AccessibilityNodeInfo? {
        runCatching {
            val active = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (active != null && active.isEditable && !active.isPassword) return active
        }
        runCatching {
            val winList = windows ?: return null
            for (w in winList) {
                if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val wRoot = w.root ?: continue
                if (wRoot.packageName?.toString() == packageName) continue
                val focused = wRoot.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (focused != null && focused.isEditable && !focused.isPassword) return focused
            }
        }
        return null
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
