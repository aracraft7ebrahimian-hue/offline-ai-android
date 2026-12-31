package com.offlineai.app.floating

import android.Manifest
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.offlineai.app.AppContainer
import com.offlineai.app.MainActivity
import com.offlineai.app.OfflineAiApp
import com.offlineai.app.R
import android.app.AlarmManager
import com.offlineai.app.engine.tts.ShardyWavWriter
import com.offlineai.app.core.storage.AsrExecutionMode
import com.offlineai.app.core.storage.OnlineSttSettings
import com.offlineai.app.core.storage.ShardyColorPalette
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.LiveAsrEvent
import com.offlineai.app.engine.asr.OnlineSttResult
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.asr.WordTimestamp
import com.offlineai.app.ui.navigation.NavRoutes
import com.offlineai.app.widget.ShardyWidgetHelper
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Wispr-Flow-style Liquid Glass Floating Voice-to-Text Overlay Service for Shardy v5.0.
 *
 * Key guarantees:
 * - Minimal circular transparent Shardy pill (default 40dp, zero dark square border) tinted by active color theme.
 * - Smart visibility (default ONLY_WHEN_TYPING): appears ONLY when focused in an editable text box AND keyboard open;
 *   completely hidden (View.GONE) with zero CPU/battery drain the rest of the time.
 * - Manual reveal button in persistent notification & Settings for apps that don't expose standard IME focus.
 * - Auto-recovers after device reboot (ShardyBootReceiver) or swipe-close (onTaskRemoved).
 * - Reference-4 slim iridescent Liquid Glass recording capsule above keyboard (✕ cancel / fading live waveform / ✓ confirm)
 *   plus slim live caption & framed «قطع و درج» + Offline/Online mode toggle with zero-loss offline fallback.
 */
class FloatingVoiceService : Service() {

    companion object {
        const val ACTION_START = "com.offlineai.app.floating.START"
        const val ACTION_STOP = "com.offlineai.app.floating.STOP"
        const val ACTION_SHOW_ICON = "com.offlineai.app.floating.SHOW_ICON"
        const val ACTION_HIDE_ICON = "com.offlineai.app.floating.HIDE_ICON"

        private const val CHANNEL_ID = "shardy_floating_voice_channel"
        private const val NOTIFICATION_ID = 3042

        private val _isRunning = MutableStateFlow(false)
        val isRunningFlow: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isIconHidden = MutableStateFlow(false)
        val isIconHiddenFlow: StateFlow<Boolean> = _isIconHidden.asStateFlow()

        fun startOverlay(context: Context) {
            val intent = Intent(context, FloatingVoiceService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun showIcon(context: Context) {
            val intent = Intent(context, FloatingVoiceService::class.java).setAction(ACTION_SHOW_ICON)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopOverlay(context: Context) {
            val intent = Intent(context, FloatingVoiceService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }

    private lateinit var windowManager: WindowManager
    private lateinit var container: AppContainer
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var bubbleSettings = FloatingBubbleSettings()
    private var onlineSttSettings = OnlineSttSettings()
    private var activePalette = ShardyColorPalette.CYAN
    private var activeThemeIsDark = true
    private var isLowRamDevice = false
    private var isCrossWindowBlurAvailable = false
    private var crossWindowBlurListener: java.util.function.Consumer<Boolean>? = null
    private var isA11yConnected = false
    private var isTextFieldFocused = false
    private var isKeyboardOpen = false
    private var keyboardHeightPx = 0
    private var manualOverrideVisible = false
    private var userHasManuallyMoved = false
    private var vazirFont: Typeface? = null

    private var bubbleView: LiquidGlassFloatingIconView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var liveBubbleView: LiquidGlassPillContainer? = null
    private var liveBubbleParams: WindowManager.LayoutParams? = null
    private var liveTextView: TextView? = null
    private var liveUndoBtn: TextView? = null
    private var liveWaveformView: FloatingWaveformView? = null
    private var liveStopActionBtn: TextView? = null
    private var alternativesPopupView: LinearLayout? = null

    private var streamingPipeline: StreamingVoicePipeline? = null
    private var streamingCollectorJob: Job? = null
    private var activeRealtimeConfig = RealtimeCorrectionConfig()
    private var latestStreamingState = StreamingTranscriptState()

    private var dismissZoneView: FrameLayout? = null
    private var menuView: LinearLayout? = null
    private var toastPillView: TextView? = null

    @Volatile
    private var isRecording = false
    @Volatile
    private var isProcessing = false
    @Volatile
    private var useOnlineForCurrentRecording = false
    private var recordingJob: Job? = null
    private var liveSession: TinyAsrEngine.LiveAsrSession? = null
    private var committedWordsSnapshot = mutableListOf<WordTimestamp>()
    private var onlinePcmChunks = mutableListOf<FloatArray>()
    private var latestLiveText = ""
    private var recordingStartMs: Long = 0L
    private var pulseAnimator: ValueAnimator? = null
    private var hideToastRunnable: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        container = (application as OfflineAiApp).container
        vazirFont = runCatching { ResourcesCompat.getFont(this, R.font.vazirmatn_regular) }.getOrNull()
        isLowRamDevice = com.offlineai.app.ui.theme.detectLowRamDevice(this)
        registerCrossWindowBlurMonitor()
        createNotificationChannel()
        observeSettingsAndFocus()
    }

    private fun registerCrossWindowBlurMonitor() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isCrossWindowBlurAvailable = runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)
            val listener = java.util.function.Consumer<Boolean> { enabled ->
                isCrossWindowBlurAvailable = enabled
                mainHandler.post { applyBubbleVisualSettings(snapToConfiguredSide = false) }
            }
            crossWindowBlurListener = listener
            runCatching { windowManager.addCrossWindowBlurEnabledListener(mainExecutor, listener) }
        } else {
            isCrossWindowBlurAvailable = false
        }
    }

    private fun canUseCrossWindowBlur(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isCrossWindowBlurAvailable && !isLowRamDevice

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch { container.preferencesRepository.setFloatingServiceEnabled(false) }
                stopAllAndExit()
                return START_NOT_STICKY
            }
            ACTION_HIDE_ICON -> {
                manualOverrideVisible = false
                hideIconTemporarily()
                return START_STICKY
            }
            ACTION_SHOW_ICON -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopAllAndExit()
                    return START_NOT_STICKY
                }
                manualOverrideVisible = true
                _isRunning.value = true
                _isIconHidden.value = false
                serviceScope.launch { container.preferencesRepository.setFloatingServiceEnabled(true) }
                startOrUpdateForeground(recording = isRecording, iconHidden = false)
                updateEffectiveIconVisibility(animate = true)
            }
            ACTION_START, null -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopAllAndExit()
                    return START_NOT_STICKY
                }
                _isRunning.value = true
                _isIconHidden.value = false
                serviceScope.launch { container.preferencesRepository.setFloatingServiceEnabled(true) }
                startOrUpdateForeground(recording = isRecording, iconHidden = false)
                updateEffectiveIconVisibility(animate = false)
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Auto-recover after user swipes the app away if floating service is still enabled
        if (container.preferencesRepository.isFloatingServiceEnabledSync() && Settings.canDrawOverlays(this)) {
            runCatching {
                val restartIntent = Intent(applicationContext, FloatingVoiceService::class.java).setAction(ACTION_START)
                val pi = PendingIntent.getForegroundService(
                    applicationContext, 3049, restartIntent,
                    PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
                )
                val am = getSystemService(ALARM_SERVICE) as? AlarmManager
                am?.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 1200L, pi)
            }
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            crossWindowBlurListener?.let { listener ->
                runCatching { windowManager.removeCrossWindowBlurEnabledListener(listener) }
            }
            crossWindowBlurListener = null
        }
        stopRecordingInternal(finalizeResult = false)
        removeAllOverlayViews()
        _isRunning.value = false
        _isIconHidden.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeSettingsAndFocus() {
        serviceScope.launch {
            combine(
                container.preferencesRepository.preferencesFlow,
                ShardyTextInsertAccessibilityService.isConnectedFlow,
                ShardyTextInsertAccessibilityService.isTextFieldFocusedFlow,
                ShardyTextInsertAccessibilityService.isKeyboardOpenFlow,
                ShardyTextInsertAccessibilityService.keyboardHeightPxFlow
            ) { prefs: UserPreferences, connected: Boolean, focused: Boolean, kbdOpen: Boolean, kbdH: Int ->
                arrayOf<Any>(prefs, connected, focused, kbdOpen, kbdH)
            }.collectLatest { tuple ->
                val prefs = tuple[0] as UserPreferences
                val connected = tuple[1] as Boolean
                val focused = tuple[2] as Boolean
                val kbdOpen = tuple[3] as Boolean
                val kbdH = tuple[4] as Int

                val dockSideChanged = bubbleSettings.dockSide != prefs.floatingSettings.dockSide
                val kbdHeightChanged = keyboardHeightPx != kbdH
                bubbleSettings = prefs.floatingSettings
                onlineSttSettings = prefs.onlineSttSettings
                activePalette = prefs.colorPalette
                activeThemeIsDark = prefs.themeMode.isDark
                isA11yConnected = connected
                isTextFieldFocused = focused
                isKeyboardOpen = kbdOpen
                keyboardHeightPx = kbdH

                if (dockSideChanged) {
                    userHasManuallyMoved = false
                }
                applyBubbleVisualSettings(snapToConfiguredSide = dockSideChanged)
                if (kbdHeightChanged) {
                    repositionOverlaysAboveKeyboard()
                }
                updateEffectiveIconVisibility(animate = true)
                if (_isRunning.value) {
                    startOrUpdateForeground(recording = isRecording, iconHidden = _isIconHidden.value)
                }
            }
        }
    }

    private fun computeSafeKeyboardOffsetPx(): Int {
        val dm = resources.displayMetrics
        val minOffset = dp(96)
        val maxOffset = (dm.heightPixels * 0.56f).roundToInt().coerceAtLeast(minOffset)
        val raw = when {
            keyboardHeightPx > dp(120) -> keyboardHeightPx + dp(12)
            isKeyboardOpen || isTextFieldFocused -> dp(296)
            else -> dp(112)
        }
        return raw.coerceIn(minOffset, maxOffset)
    }

    private fun repositionOverlaysAboveKeyboard() {
        val dm = resources.displayMetrics
        val targetOffset = computeSafeKeyboardOffsetPx()
        // Spring-move the single slim recording capsule cleanly above the keyboard
        val bar = liveBubbleView
        val barLp = liveBubbleParams
        if (bar != null && barLp != null && barLp.y != targetOffset) {
            ValueAnimator.ofInt(barLp.y, targetOffset).apply {
                duration = 200L
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    barLp.y = anim.animatedValue as Int
                    runCatching { windowManager.updateViewLayout(bar, barLp) }
                }
                start()
            }
        }
        // Keep the idle bubble above the keyboard if not manually dragged
        val bView = bubbleView
        val bLp = bubbleParams
        if (bView != null && bLp != null && !userHasManuallyMoved) {
            val safeY = (dm.heightPixels - targetOffset - bLp.height - dp(14))
                .coerceIn(dp(64), dm.heightPixels - bLp.height - dp(96))
            if (abs(bLp.y - safeY) > dp(8)) {
                bLp.y = safeY
                runCatching { windowManager.updateViewLayout(bView, bLp) }
            }
        }
    }

    /**
     * Section 7.5 Zero-Overhead Visibility:
     * - When hidden: REMOVES bubbleView from WindowManager, cancels animators & stops idle processing.
     * - When visible: attaches pure circular LiquidGlassFloatingIconView with smooth spring appear.
     */
    private fun updateEffectiveIconVisibility(animate: Boolean) {
        val shouldShow = FloatingVisibilityPolicy.shouldShowIcon(
            visibilityMode = bubbleSettings.visibilityMode,
            isAccessibilityConnected = isA11yConnected || ShardyTextInsertAccessibilityService.isServiceEnabled(this),
            isTextFieldFocused = isTextFieldFocused,
            isRecording = isRecording,
            isProcessing = isProcessing,
            isManuallyHidden = _isIconHidden.value,
            isKeyboardOpen = isKeyboardOpen,
            manualOverrideVisible = manualOverrideVisible
        )
        if (shouldShow && !isRecording) {
            val wasDetached = bubbleView == null
            ensureBubbleAttached()
            val view = bubbleView ?: return
            if (wasDetached && animate) {
                view.scaleX = 0.78f
                view.scaleY = 0.78f
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(170L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        } else {
            // Detach completely from WindowManager when hidden (or while the single slim recording pill is open)
            detachBubbleView()
        }
    }

    private fun detachBubbleView() {
        dismissQuickMenu()
        if (!isRecording && !isProcessing) {
            stopPulseAnimation()
            stopProcessingAnimation()
        }
        bubbleView?.let { v ->
            v.animate().cancel()
            runCatching { windowManager.removeView(v) }
        }
        bubbleView = null
        bubbleParams = null
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "حباب شناور شاردی",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "اعلان سبک برای فعال بودن حباب شناور صدا به متن شاردی"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(recording: Boolean, iconHidden: Boolean): Notification {
        val openPending = PendingIntent.getActivity(
            this, 10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPending = PendingIntent.getService(
            this, 11,
            Intent(this, FloatingVoiceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val smartWaiting = !recording && !iconHidden &&
            bubbleSettings.visibilityMode == FloatingVisibilityMode.ONLY_WHEN_TYPING

        val title = when {
            recording -> "شاردی در حال ضبط صدا..."
            iconHidden -> "حباب شناور شاردی پنهان است"
            smartWaiting && !isA11yConnected -> "نیاز به فعال‌سازی دسترس‌پذیری"
            smartWaiting -> "حباب شناور آماده (فقط موقع نوشتن)"
            else -> "حباب شناور شاردی فعال است"
        }
        val text = when {
            recording -> "برای درج متن، ✓ یا «قطع و درج» را بزنید"
            iconHidden -> "برای نمایش دوباره حباب روی دکمه زیر بزنید"
            smartWaiting && !isA11yConnected -> "برای نمایش خودکار بالای کیبورد، دسترس‌پذیری را فعال کنید یا دستی نمایش دهید"
            smartWaiting -> "با باز شدن کیبورد ظاهر می‌شود • بدون مصرف باتری هنگام پنهان بودن"
            else -> "آماده ضبط • بدون مصرف باتری در حالت عادی"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_shardy)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (iconHidden || smartWaiting) {
            val showPending = PendingIntent.getService(
                this, 12,
                Intent(this, FloatingVoiceService::class.java).setAction(ACTION_SHOW_ICON),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, if (iconHidden) "نمایش دوباره حباب" else "نمایش دستی حباب", showPending)
        }
        builder.addAction(0, "توقف سرویس", stopPending)
        return builder.build()
    }

    private fun startOrUpdateForeground(recording: Boolean, iconHidden: Boolean) {
        val notification = buildNotification(recording, iconHidden)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val hasMic = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val fgsType = if (recording && hasMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
                startForeground(NOTIFICATION_ID, notification, fgsType)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val hasMic = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (recording && hasMic) {
                    startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Throwable) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun configuredDockX(sizePx: Int): Int {
        val dm = resources.displayMetrics
        val margin = dp(8)
        return when (bubbleSettings.dockSide) {
            FloatingDockSide.LEFT -> margin
            FloatingDockSide.RIGHT -> (dm.widthPixels - sizePx - margin).coerceAtLeast(margin)
        }
    }

    private fun computeCappedIconSizePx(): Int {
        val dm = resources.displayMetrics
        val maxTenPercentPx = (dm.widthPixels / 10f).roundToInt().coerceAtLeast(dp(34))
        val requestedPx = dp(bubbleSettings.sizeDp.coerceIn(32, 48))
        return requestedPx.coerceAtMost(maxTenPercentPx)
    }

    /**
     * Pure circular Liquid Glass floating icon (Wispr Flow style):
     * - Strictly <= 1/10 screen width
     * - ZERO square background, ZERO elevation box shadow, alpha == 0 outside circle
     * - Liquid Glass circular rim, top specular highlight, and transparent window
     */
    private fun ensureBubbleAttached() {
        if (bubbleView != null) return

        val sizePx = computeCappedIconSizePx()
        val dm = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = configuredDockX(sizePx)
            val kbdOffset = computeSafeKeyboardOffsetPx()
            y = (dm.heightPixels - kbdOffset - sizePx - dp(14))
                .coerceIn(dp(64), dm.heightPixels - sizePx - dp(96))
        }

        val iconView = LiquidGlassFloatingIconView(this).apply {
            configure(
                accentStartArgb = activePalette.floatingAccentStartHex,
                accentEndArgb = activePalette.floatingAccentEndHex,
                isDark = activeThemeIsDark,
                useLiveBlurTint = canUseCrossWindowBlur(),
                opacity = bubbleSettings.opacity
            )
            contentDescription = "آیکون شناور شاردی"
        }

        attachTouchHandler(iconView, params)

        bubbleView = iconView
        bubbleParams = params

        runCatching { windowManager.addView(iconView, params) }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun applyBubbleVisualSettings(snapToConfiguredSide: Boolean = false) {
        val view = bubbleView
        val params = bubbleParams
        if (view != null && params != null) {
            val sizePx = computeCappedIconSizePx()
            view.configure(
                accentStartArgb = activePalette.floatingAccentStartHex,
                accentEndArgb = activePalette.floatingAccentEndHex,
                isDark = activeThemeIsDark,
                useLiveBlurTint = canUseCrossWindowBlur(),
                opacity = bubbleSettings.opacity
            )
            var layoutChanged = false
            if (params.width != sizePx || params.height != sizePx) {
                params.width = sizePx
                params.height = sizePx
                layoutChanged = true
            }
            if (snapToConfiguredSide || !userHasManuallyMoved) {
                val targetX = configuredDockX(sizePx)
                if (params.x != targetX) {
                    params.x = targetX
                    layoutChanged = true
                }
            }
            if (layoutChanged) {
                runCatching { windowManager.updateViewLayout(view, params) }
            }
        }
        liveBubbleView?.configureGlass(
            accentArgb = activePalette.floatingAccentStartHex,
            isDark = activeThemeIsDark,
            useLiveBlurTint = canUseCrossWindowBlur()
        )
        liveTextView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, bubbleSettings.bubbleFontSizeSp.coerceIn(12f, 15f))
        liveStopActionBtn?.text = "✓ ${stopButtonLabel()}"
        liveWaveformView?.setAccentColors(
            activePalette.floatingAccentStartHex,
            activePalette.floatingAccentEndHex
        )
    }

    private fun stopButtonLabel(): String = "قطع و درج"

    private fun attachTouchHandler(view: View, params: WindowManager.LayoutParams) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false
        var longPressFired = false

        val longPressRunnable = Runnable {
            if (!isDragging) {
                longPressFired = true
                showQuickMenu()
            }
        }

        view.setOnTouchListener { _, event ->
            val dm = resources.displayMetrics
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dismissQuickMenu()
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    longPressFired = false
                    mainHandler.postDelayed(longPressRunnable, longPressTimeout)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).roundToInt()
                    val dy = (event.rawY - initialTouchY).roundToInt()
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        userHasManuallyMoved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                        showDismissZone()
                    }
                    if (isDragging) {
                        params.x = (initialX + dx).coerceIn(0, dm.widthPixels - params.width)
                        params.y = (initialY + dy).coerceIn(dp(24), dm.heightPixels - params.height - dp(24))
                        runCatching { windowManager.updateViewLayout(view, params) }
                        highlightDismissZone(isOverDismissZone(event.rawX, event.rawY))
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    val overDismiss = isDragging && isOverDismissZone(event.rawX, event.rawY)
                    val pushedToEdge = isDragging && FloatingVisibilityPolicy.shouldHideOnEdgeDrag(
                        startX = initialTouchX,
                        endX = event.rawX,
                        screenWidthPx = dm.widthPixels,
                        edgeThresholdPx = dp(18).toFloat(),
                        minDragPx = dp(52).toFloat()
                    )
                    hideDismissZone()
                    if (overDismiss || pushedToEdge) {
                        hideIconTemporarily()
                    } else if (isDragging) {
                        snapToNearestEdge(view, params)
                    } else if (!longPressFired) {
                        onBubbleTapped()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun isOverDismissZone(rawX: Float, rawY: Float): Boolean {
        val dm = resources.displayMetrics
        val centerX = dm.widthPixels / 2f
        val targetY = dm.heightPixels - dp(92).toFloat()
        val dist = sqrt((rawX - centerX) * (rawX - centerX) + (rawY - targetY) * (rawY - targetY))
        return dist <= dp(78)
    }

    private fun snapToNearestEdge(view: View, params: WindowManager.LayoutParams) {
        val dm = resources.displayMetrics
        val startX = params.x
        val margin = dp(8)
        val endX = if (startX + params.width / 2 < dm.widthPixels / 2) margin else dm.widthPixels - params.width - margin
        ValueAnimator.ofInt(startX, endX).apply {
            duration = 200L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                runCatching { windowManager.updateViewLayout(view, params) }
            }
            start()
        }
    }

    private fun showDismissZone() {
        if (dismissZoneView != null) return
        val zone = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CCEF4444"))
                setStroke(dp(2), Color.WHITE)
            }
            elevation = dp(8).toFloat()
        }
        val cross = TextView(this).apply {
            text = "×"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        zone.addView(cross, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val lp = WindowManager.LayoutParams(
            dp(58), dp(58),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(48)
        }
        dismissZoneView = zone
        runCatching { windowManager.addView(zone, lp) }
    }

    private fun highlightDismissZone(active: Boolean) {
        val scale = if (active) 1.20f else 1.0f
        dismissZoneView?.animate()?.scaleX(scale)?.scaleY(scale)?.setDuration(100L)?.start()
    }

    private fun hideDismissZone() {
        dismissZoneView?.let { runCatching { windowManager.removeView(it) } }
        dismissZoneView = null
    }

    private fun showQuickMenu() {
        dismissQuickMenu()
        val bp = bubbleParams ?: return
        val dm = resources.displayMetrics

        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(activePalette.floatingBarBgHex)
                setStroke(dp(1), withAlpha(activePalette.floatingAccentStartHex, 130))
            }
            elevation = dp(10).toFloat()
            val p = dp(6)
            setPadding(p, p, p, p)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        fun addItem(label: String, textColor: Int = Color.parseColor("#F1F5F9"), onClick: () -> Unit) {
            val tv = TextView(this).apply {
                text = label
                setTextColor(textColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                vazirFont?.let { typeface = it }
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setOnClickListener {
                    dismissQuickMenu()
                    onClick()
                }
            }
            menu.addView(tv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        addItem("تاریخچه") { openAppRoute(NavRoutes.HISTORY) }
        addItem("تنظیمات") { openAppRoute(NavRoutes.SETTINGS) }
        addItem("خواندن متن انتخاب‌شده") { readSelectedTextAloud() }
        addItem("باز کردن شاردی") { openAppRoute(NavRoutes.HOME) }
        addItem("پنهان کردن آیکون", Color.parseColor("#FBBF24")) { hideIconTemporarily() }
        addItem("توقف کامل سرویس", Color.parseColor("#F87171")) { stopAllAndExit() }

        val menuWidth = dp(200)
        val xPos = if (bp.x > dm.widthPixels / 2) {
            (bp.x - menuWidth - dp(10)).coerceAtLeast(dp(12))
        } else {
            (bp.x + bp.width + dp(10)).coerceAtMost(dm.widthPixels - menuWidth - dp(12))
        }
        val yPos = bp.y.coerceIn(dp(48), dm.heightPixels - dp(280))

        val lp = WindowManager.LayoutParams(
            menuWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = xPos
            y = yPos
        }

        menu.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                dismissQuickMenu()
                true
            } else false
        }

        menuView = menu
        runCatching { windowManager.addView(menu, lp) }
    }

    private fun dismissQuickMenu() {
        menuView?.let { runCatching { windowManager.removeView(it) } }
        menuView = null
    }

    private fun readSelectedTextAloud() {
        val selected = ShardyTextInsertAccessibilityService.getSelectedTextOnDemand()
        val textToRead = if (!selected.isNullOrBlank()) {
            selected
        } else {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
        }

        if (textToRead.isNullOrBlank()) {
            showToastPill("ابتدا متنی را انتخاب یا کپی کنید")
            return
        }

        if (!container.ttsSpeaker.isModelReady()) {
            showToastPill("«صدای شاردی» دانلود نشده؛ در حال باز کردن مدل‌ها")
            openAppRoute(NavRoutes.MODELS)
            return
        }

        showToastPill("در حال خواندن با صدای شاردی...")
        container.ttsSpeaker.speak(
            messageId = 88888L,
            text = textToRead,
            saveToHistory = true,
            onModelMissing = { openAppRoute(NavRoutes.MODELS) },
            onError = { msg -> showToastPill(msg) }
        )
    }

    private fun openAppRoute(route: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ShardyWidgetHelper.EXTRA_TARGET_ROUTE, route)
        }
        startActivity(intent)
    }

    private fun hideIconTemporarily() {
        if (isRecording) stopRecordingInternal(finalizeResult = true)
        dismissQuickMenu()
        removeLiveBubble()
        bubbleView?.visibility = View.GONE
        _isIconHidden.value = true
        startOrUpdateForeground(recording = false, iconHidden = true)
        showToastPill("آیکون پنهان شد؛ از اعلان برگردانید")
    }

    private fun onBubbleTapped() {
        dismissQuickMenu()
        if (isRecording) {
            stopRecordingInternal(finalizeResult = true)
        } else {
            startRecordingInternal()
        }
    }

    private fun startRecordingInternal() {
        if (isRecording) return

        val hasMic = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            showToastPill("اجازه میکروفون داده نشده؛ از تنظیمات شاردی فعال کنید")
            openAppRoute(NavRoutes.SETTINGS)
            return
        }

        val wantsOnline = onlineSttSettings.mode == AsrExecutionMode.ONLINE &&
            container.secureTokenStore.hasOnlineSttKeyFlow.value
        val offlineReady = container.modelManager.areAsrModelsReady()
        if (!wantsOnline && !offlineReady) {
            showToastPill("مدل تبدیل صدا دانلود نشده؛ در حال باز کردن مدل‌ها")
            openAppRoute(NavRoutes.MODELS)
            return
        }

        isRecording = true
        useOnlineForCurrentRecording = wantsOnline
        committedWordsSnapshot = mutableListOf()
        onlinePcmChunks = mutableListOf()
        latestLiveText = ""
        latestStreamingState = StreamingTranscriptState()
        recordingStartMs = SystemClock.elapsedRealtime()
        updateEffectiveIconVisibility(animate = false)
        startOrUpdateForeground(recording = true, iconHidden = false)
        startPulseAnimation()
        showSlimRecordingBar(if (wantsOnline) "ضبط آنلاین" else "در حال گوش دادن...")

        val useSilenceAutoStop = bubbleSettings.silenceAutoStopEnabled
        val silenceTracker = SilenceAutoStopTracker(
            silenceThresholdMs = bubbleSettings.silenceTimeoutMs
        ).also { it.reset(SystemClock.elapsedRealtime()) }

        // Section 8: Start conflated Dispatchers.Default 3-layer streaming correction pipeline
        val pipeline = StreamingVoicePipeline(scope = serviceScope).also { it.start() }
        streamingPipeline = pipeline
        streamingCollectorJob?.cancel()
        streamingCollectorJob = serviceScope.launch {
            pipeline.stateFlow.collect { st ->
                latestStreamingState = st
                if (st.displayText.isNotBlank()) {
                    latestLiveText = st.displayText
                    renderStreamingStateInPill(st)
                }
            }
        }

        recordingJob = serviceScope.launch {
            var latestPartial = ""
            var lastSpeechAtMs = SystemClock.elapsedRealtime()
            try {
                if (container.llamaEngine.isLoaded) {
                    withContext(Dispatchers.IO) { runCatching { container.llamaEngine.unload() } }
                }

                // Load personal dictionary & shortcuts once for real-time Layer 3 correction
                val (dictMap, shortcutsMap) = withContext(Dispatchers.IO) {
                    val d = runCatching { container.floatingLexiconRepository.getDictionaryMap() }.getOrDefault(emptyMap())
                    val s = runCatching { container.floatingLexiconRepository.getShortcutsMap() }.getOrDefault(emptyMap())
                    d to s
                }
                val hostPkg = if (bubbleSettings.toneAdaptEnabled) {
                    ShardyTextInsertAccessibilityService.getActiveHostPackageName()
                } else null
                activeRealtimeConfig = RealtimeCorrectionConfig(
                    enabled = bubbleSettings.smartCleanupEnabled,
                    removeFillers = bubbleSettings.smartCleanupEnabled,
                    personalDictionary = dictMap,
                    voiceShortcuts = shortcutsMap,
                    targetPackageName = hostPkg,
                    adaptToneToTargetApp = bubbleSettings.toneAdaptEnabled
                )

                val session = if (!useOnlineForCurrentRecording && offlineReady) {
                    withContext(Dispatchers.IO) { container.tinyAsrEngine.openLiveSession() }
                } else {
                    null
                }
                liveSession = session
                updateLiveBubbleText(
                    status = if (useOnlineForCurrentRecording) "آنلاین" else "آفلاین",
                    body = ""
                )

                var latestVisualAmp = 0f
                container.audioRecorder.recordLoop(
                    isPaused = { !isRecording },
                    onAmplitude = { amp ->
                        latestVisualAmp = amp
                        if (amp > 0.14f) lastSpeechAtMs = SystemClock.elapsedRealtime()
                        liveWaveformView?.pushAmplitude(amp)
                    },
                    onAudioChunk = { floatSamples, length ->
                        if (!isRecording) return@recordLoop
                        val nowMs = SystemClock.elapsedRealtime()

                        if (useOnlineForCurrentRecording) {
                            synchronized(onlinePcmChunks) {
                                onlinePcmChunks.add(floatSamples.copyOf(length))
                            }
                        } else if (session != null) {
                            val events = session.push(floatSamples, length)
                            var changed = false
                            for (event in events) {
                                when (event) {
                                    is LiveAsrEvent.Commit -> {
                                        committedWordsSnapshot.addAll(event.words)
                                        latestPartial = ""
                                        changed = true
                                    }
                                    is LiveAsrEvent.Replace -> {
                                        committedWordsSnapshot.clear()
                                        committedWordsSnapshot.addAll(event.words)
                                        latestPartial = ""
                                        changed = true
                                    }
                                    is LiveAsrEvent.Partial -> {
                                        latestPartial = AsrJsonCodec.wordsToText(event.open + event.tail)
                                        changed = true
                                    }
                                    is LiveAsrEvent.Eou -> Unit
                                }
                            }

                            val combined = buildCombinedLiveText(committedWordsSnapshot, latestPartial)
                            val vadSilentMs = (nowMs - lastSpeechAtMs).coerceAtLeast(0L)
                            if (changed || vadSilentMs >= 600L) {
                                // Non-blocking conflated offer to Dispatchers.Default stabilizer + corrector
                                pipeline.offerPartial(
                                    rawText = combined,
                                    config = activeRealtimeConfig,
                                    nowMs = nowMs,
                                    vadSilentMs = vadSilentMs
                                )
                            }
                        }

                        if (useSilenceAutoStop) {
                            val approxRms = latestVisualAmp / 4.5f
                            val shouldStop = silenceTracker.onSample(
                                nowMs = nowMs,
                                audioRms = approxRms,
                                currentText = latestLiveText
                            )
                            if (shouldStop && isRecording) {
                                mainHandler.post { stopRecordingInternal(finalizeResult = true) }
                            }
                        }
                    }
                )
            } catch (_: CancellationException) {
                // Normal stop or cancel
            } catch (t: Throwable) {
                isRecording = false
                isProcessing = false
                streamingCollectorJob?.cancel()
                streamingPipeline?.stop()
                stopPulseAnimation()
                removeLiveBubble()
                updateEffectiveIconVisibility(animate = true)
                startOrUpdateForeground(recording = false, iconHidden = _isIconHidden.value)
                showToastPill(t.message ?: "خطا در ضبط صدا")
            }
        }
    }

    @Volatile
    private var lastDeliveredText: String = ""
    private var processingAnimator: ValueAnimator? = null

    private fun stopRecordingInternal(finalizeResult: Boolean) {
        if (!isRecording && liveSession == null && onlinePcmChunks.isEmpty()) return
        val wasOnline = useOnlineForCurrentRecording
        isRecording = false
        stopPulseAnimation()

        recordingJob?.cancel()
        recordingJob = null
        streamingCollectorJob?.cancel()
        streamingCollectorJob = null
        val activePipeline = streamingPipeline
        activePipeline?.stop()
        streamingPipeline = null

        val session = liveSession
        liveSession = null
        val pcmSnapshot = synchronized(onlinePcmChunks) {
            val copy = onlinePcmChunks.toList()
            onlinePcmChunks.clear()
            copy
        }
        val durationSec = ((SystemClock.elapsedRealtime() - recordingStartMs).coerceAtLeast(500L)) / 1000f

        if (!finalizeResult || (!wasOnline && session == null)) {
            isProcessing = false
            serviceScope.launch(Dispatchers.IO) {
                runCatching { session?.close() }
                runCatching { container.tinyAsrEngine.unload() }
            }
            removeLiveBubble()
            updateEffectiveIconVisibility(animate = true)
            startOrUpdateForeground(recording = false, iconHidden = _isIconHidden.value)
            if (!finalizeResult) {
                showToastPill("لغو شد؛ متنی درج نشد")
            }
            return
        }

        // Distinct processing state
        isProcessing = true
        startProcessingAnimation()
        val fallbackText = latestLiveText
        val wordsCopy = committedWordsSnapshot.toMutableList()
        liveStopActionBtn?.isEnabled = false
        updateLiveBubbleText(status = "در حال پردازش...", body = fallbackText)

        serviceScope.launch {
            val decodeStartMs = SystemClock.elapsedRealtime()
            var rawSpoken = ""
            var finalWords: List<WordTimestamp> = wordsCopy
            var fallbackNote: String? = null

            if (wasOnline) {
                val wavFile = File(cacheDir, "shardy_floating_${System.currentTimeMillis()}.wav")
                val totalLen = pcmSnapshot.sumOf { it.size }
                if (totalLen > 1600) {
                    val flat = FloatArray(totalLen)
                    var pos = 0
                    for (chunk in pcmSnapshot) {
                        System.arraycopy(chunk, 0, flat, pos, chunk.size)
                        pos += chunk.size
                    }
                    withContext(Dispatchers.IO) {
                        val pcm16 = ShardyWavWriter.floatToPcm16(flat)
                        ShardyWavWriter.writeWavFile(pcm16, 16_000, wavFile)
                    }
                    val res = container.onlineSttClient.transcribeFile(
                        audioFile = wavFile,
                        mimeType = "audio/wav",
                        languageHint = container.modelManager.activeTinyAsrLangCode(),
                        settings = onlineSttSettings
                    )
                    when (res) {
                        is OnlineSttResult.Success -> rawSpoken = res.text.trim()
                        is OnlineSttResult.Failure -> {
                            // Zero-loss fallback: transcribe the saved audio offline automatically if model is ready!
                            if (container.modelManager.areAsrModelsReady()) {
                                updateLiveBubbleText(status = "تبدیل آفلاین جایگزین...", body = "")
                                val offlineText = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val offSess = container.tinyAsrEngine.openLiveSession()
                                        val collected = mutableListOf<WordTimestamp>()
                                        val ev1 = offSess.push(flat, flat.size)
                                        val ev2 = offSess.finish()
                                        (ev1 + ev2).forEach { ev ->
                                            when (ev) {
                                                is LiveAsrEvent.Commit -> collected.addAll(ev.words)
                                                is LiveAsrEvent.Replace -> {
                                                    collected.clear()
                                                    collected.addAll(ev.words)
                                                }
                                                else -> Unit
                                            }
                                        }
                                        offSess.close()
                                        container.tinyAsrEngine.unload()
                                        AsrJsonCodec.wordsToText(collected).trim()
                                    }.getOrDefault("")
                                }
                                rawSpoken = offlineText
                                fallbackNote = if (offlineText.isNotBlank()) "آنلاین در دسترس نبود؛ با آفلاین درج شد"
                                else res.error.userMessageFa
                            } else {
                                fallbackNote = res.error.userMessageFa
                            }
                        }
                    }
                    runCatching { wavFile.delete() }
                }
            } else if (session != null) {
                finalWords = withContext(Dispatchers.IO) {
                    val tailEvents = runCatching { session.finish() }.getOrDefault(emptyList())
                    for (event in tailEvents) {
                        when (event) {
                            is LiveAsrEvent.Commit -> wordsCopy.addAll(event.words)
                            is LiveAsrEvent.Replace -> {
                                wordsCopy.clear()
                                wordsCopy.addAll(event.words)
                            }
                            is LiveAsrEvent.Partial -> Unit
                            is LiveAsrEvent.Eou -> Unit
                        }
                    }
                    runCatching { session.close() }
                    runCatching { container.tinyAsrEngine.unload() }
                    wordsCopy
                }
                rawSpoken = AsrJsonCodec.wordsToText(finalWords).ifBlank { fallbackText }.trim()
            }

            val decodeMs = (SystemClock.elapsedRealtime() - decodeStartMs).coerceAtLeast(1L)
            if (rawSpoken.isNotBlank()) {
                container.liveMonitor.recordAsrBenchmark(
                    audioDurationSec = durationSec,
                    decodeDurationSec = decodeMs / 1000f,
                    modelLabel = if (wasOnline) "صوت آنلاین" else container.modelManager.activeTinyAsrDisplayName()
                )
            }

            val editCmd = SmartSpeechCleaner.detectVoiceEditCommand(rawSpoken)
            var processedText = rawSpoken
            var customErrorToast: String? = null

            if (editCmd != null && lastDeliveredText.isNotBlank()) {
                if (editCmd == VoiceEditCommandType.TRANSLATE_ENGLISH) {
                    if (container.modelManager.offlineChatModelFile() != null) {
                        updateLiveBubbleText(status = "ترجمه آفلاین...", body = lastDeliveredText)
                        val translated: String? = withContext(Dispatchers.IO) {
                            runCatching {
                                val (resText, _) = container.llamaEngine.runSinglePrompt(
                                    systemPrompt = "Translate the user's Persian text into natural, concise English. Return ONLY the English translation without explanation.",
                                    userPrompt = lastDeliveredText,
                                    maxTokens = 256,
                                    onTokenChunk = {}
                                )
                                container.llamaEngine.unload()
                                resText.trim()
                            }.getOrNull()
                        }
                        if (!translated.isNullOrBlank()) {
                            processedText = translated
                        } else {
                            customErrorToast = "ترجمه آفلاین ناموفق بود؛ رم گوشی را بررسی کنید"
                            processedText = ""
                        }
                    } else {
                        customErrorToast = "برای ترجمه به انگلیسی، مدل چت آفلاین را از صفحه مدل‌ها دانلود کنید"
                        processedText = ""
                    }
                } else {
                    processedText = SmartSpeechCleaner.applyOfflineVoiceEdit(lastDeliveredText, editCmd)
                }
            } else if (rawSpoken.isNotBlank()) {
                val finalCorrected = OfflineRealtimeCorrector.correctRealtime(
                    rawInput = rawSpoken,
                    config = activeRealtimeConfig,
                    finalizePunctuation = true
                )
                processedText = finalCorrected.text
            }

            isProcessing = false
            stopProcessingAnimation()
            removeLiveBubble()
            updateEffectiveIconVisibility(animate = true)
            startOrUpdateForeground(recording = false, iconHidden = _isIconHidden.value)

            if (customErrorToast != null) {
                showToastPill(customErrorToast)
                return@launch
            }

            val directInserter = object : DirectTextInserter {
                override fun insertAtCursor(text: String): Boolean =
                    ShardyTextInsertAccessibilityService.insertTextAtCursor(text)
            }
            val bridge = AccessibilityCommittedStreamingBridge(directInserter)
            val outcome = FloatingClipboardHelper.finalizeText(
                rawText = processedText,
                autoCopyEnabled = bubbleSettings.autoCopyEnabled,
                writer = AndroidClipboardWriter(this@FloatingVoiceService),
                label = "Shardy",
                deliveryMode = bubbleSettings.deliveryMode,
                directInserter = object : DirectTextInserter {
                    override fun insertAtCursor(text: String): Boolean = bridge.commitFinal(text)
                }
            )

            if (outcome.sanitizedText.isNotBlank()) {
                lastDeliveredText = outcome.sanitizedText
                val segment = AsrJsonCodec.buildSegmentFromWords(finalWords)
                val segmentsJson = AsrJsonCodec.segmentsToJson(listOfNotNull(segment))
                withContext(Dispatchers.IO) {
                    runCatching {
                        container.historyRepository.saveNew(
                            title = FloatingClipboardHelper.buildHistoryTitle(outcome.sanitizedText),
                            text = outcome.sanitizedText,
                            segmentsJson = segmentsJson,
                            sourceType = "FLOATING",
                            durationSeconds = durationSec,
                            tagLabel = "شناور"
                        )
                    }
                }
            }
            showToastPill(fallbackNote ?: outcome.userMessageFa)
        }
    }

    private fun startProcessingAnimation() {
        val icon = bubbleView ?: return
        processingAnimator?.cancel()
        processingAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 460L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { anim ->
                icon.setRingState(LiquidGlassFloatingIconView.RingState.PROCESSING, anim.animatedValue as Float)
            }
            start()
        }
    }

    private fun stopProcessingAnimation() {
        processingAnimator?.cancel()
        processingAnimator = null
        bubbleView?.setRingState(LiquidGlassFloatingIconView.RingState.IDLE, 0f)
    }

    private fun buildCombinedLiveText(committed: List<WordTimestamp>, partial: String): String {
        val committedText = AsrJsonCodec.wordsToText(committed)
        return when {
            committedText.isBlank() -> partial
            partial.isBlank() -> committedText
            else -> "$committedText $partial"
        }.trim()
    }

    /**
     * Reference-4 & Section 5/7.5 Single Ultra-Slim Wispr Flow Liquid Glass Recording Capsule:
     * STRICTLY ONE single 48dp refractive Liquid Glass pill floating cleanly right above the keyboard
     * (ZERO stacked second dark bar, ZERO overlap on message input box or chat messages!):
     *   [ ✕ Cancel (32dp) | Live tapered waveform + inline RTL live text + Undo ↶ | Accent «✓ قطع و درج» ]
     */
    private fun showSlimRecordingBar(initialStatus: String) {
        removeLiveBubble()
        val dm = resources.displayMetrics
        val maxPillWidth = (dm.widthPixels - dp(24)).coerceAtMost(dp(384))
        val pillHeight = dp(48)

        val pill = LiquidGlassPillContainer(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(dp(8), dp(6), dp(8), dp(6))
            configureGlass(
                accentArgb = activePalette.floatingAccentStartHex,
                isDark = activeThemeIsDark,
                useLiveBlurTint = canUseCrossWindowBlur()
            )
        }

        val inkPrimary = if (activeThemeIsDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val cancelBg = if (activeThemeIsDark) Color.parseColor("#28FFFFFF") else Color.parseColor("#180F172A")
        val cancelStroke = if (activeThemeIsDark) Color.parseColor("#4AFFFFFF") else Color.parseColor("#330F172A")

        val cancelBtn = TextView(this).apply {
            text = "✕"
            contentDescription = "لغو ضبط"
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(cancelBg)
                setStroke(dp(1), cancelStroke)
            }
            setOnClickListener { stopRecordingInternal(finalizeResult = false) }
        }

        val wave = FloatingWaveformView(this).apply {
            setAccentColors(activePalette.floatingAccentStartHex, activePalette.floatingAccentEndHex)
        }

        val bodyTv = TextView(this).apply {
            text = initialStatus
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, bubbleSettings.bubbleFontSizeSp.coerceIn(12f, 14.5f))
            maxLines = 1
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            textDirection = View.TEXT_DIRECTION_RTL
            vazirFont?.let { typeface = it }
            setPadding(dp(6), 0, dp(6), 0)
            setOnClickListener { showWordAlternativesIfAvailable() }
        }

        val undoBtn = TextView(this).apply {
            text = "↶"
            contentDescription = "برگرداندن اصلاح"
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(cancelBg)
                setStroke(dp(1), cancelStroke)
            }
            visibility = View.GONE
            setOnClickListener {
                val reverted = streamingPipeline?.undoLastCorrection()
                if (reverted != null) {
                    latestStreamingState = reverted
                    latestLiveText = reverted.displayText
                    renderStreamingStateInPill(reverted)
                    showToastPill("اصلاح خودکار برگردانده شد")
                }
            }
        }

        val stopInsertBtn = TextView(this).apply {
            text = "✓ ${stopButtonLabel()}"
            setTextColor(Color.parseColor("#06101B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            vazirFont?.let { typeface = Typeface.create(it, Typeface.BOLD) }
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(activePalette.floatingAccentStartHex, activePalette.floatingAccentEndHex)
            ).apply {
                cornerRadius = dp(17).toFloat()
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { stopRecordingInternal(finalizeResult = true) }
        }

        pill.addView(cancelBtn, LinearLayout.LayoutParams(dp(32), dp(32)))
        pill.addView(
            wave,
            LinearLayout.LayoutParams(dp(56), dp(24)).apply {
                marginStart = dp(8)
            }
        )
        pill.addView(
            bodyTv,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        pill.addView(
            undoBtn,
            LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                marginEnd = dp(4)
            }
        )
        pill.addView(
            stopInsertBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply {
                marginStart = dp(4)
            }
        )

        val aboveKeyboardOffset = computeSafeKeyboardOffsetPx()
        val lp = WindowManager.LayoutParams(
            maxPillWidth,
            pillHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = aboveKeyboardOffset
        }

        liveBubbleView = pill
        liveBubbleParams = lp
        liveTextView = bodyTv
        liveUndoBtn = undoBtn
        liveWaveformView = wave
        liveStopActionBtn = stopInsertBtn

        pill.alpha = 0f
        pill.translationY = dp(12).toFloat()
        runCatching {
            windowManager.addView(pill, lp)
            pill.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(180L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun renderStreamingStateInPill(state: StreamingTranscriptState) {
        val tv = liveTextView ?: return
        val full = state.displayText
        if (full.isBlank()) {
            tv.text = "صحبت کنید..."
            liveUndoBtn?.visibility = View.GONE
            return
        }
        val spannable = android.text.SpannableStringBuilder()
        if (state.committedText.isNotEmpty()) {
            spannable.append(state.committedText)
        }
        if (state.composingText.isNotEmpty()) {
            if (spannable.isNotEmpty()) spannable.append(" ")
            val start = spannable.length
            spannable.append(state.composingText)
            val composingInk = if (activeThemeIsDark) Color.parseColor("#99CBD5E1") else Color.parseColor("#99475569")
            spannable.setSpan(
                android.text.style.ForegroundColorSpan(composingInk),
                start,
                spannable.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        tv.text = spannable
        liveUndoBtn?.visibility = if (state.lastCorrection != null) View.VISIBLE else View.GONE
    }

    private fun showWordAlternativesIfAvailable() {
        val alt = latestStreamingState.wordAlternatives.lastOrNull() ?: return
        if (alt.candidates.size < 2) return
        dismissAlternativesPopup()

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(if (activeThemeIsDark) Color.parseColor("#E6141B2D") else Color.parseColor("#F0FFFFFF"))
                setStroke(dp(1), activePalette.floatingAccentStartHex)
            }
            setPadding(dp(8), dp(5), dp(8), dp(5))
        }
        alt.candidates.forEach { candidate ->
            val chip = TextView(this).apply {
                text = candidate
                setTextColor(if (activeThemeIsDark) Color.WHITE else Color.parseColor("#0F172A"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                vazirFont?.let { typeface = Typeface.create(it, Typeface.BOLD) }
                setPadding(dp(10), dp(4), dp(10), dp(4))
                setOnClickListener {
                    dismissAlternativesPopup()
                    val updated = streamingPipeline?.chooseWordAlternative(alt.wordIndex, candidate)
                    if (updated != null) {
                        latestStreamingState = updated
                        latestLiveText = updated.displayText
                        renderStreamingStateInPill(updated)
                    }
                }
            }
            row.addView(chip)
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = computeSafeKeyboardOffsetPx() + dp(56)
        }
        alternativesPopupView = row
        runCatching { windowManager.addView(row, lp) }
    }

    private fun dismissAlternativesPopup() {
        alternativesPopupView?.let { runCatching { windowManager.removeView(it) } }
        alternativesPopupView = null
    }

    private fun updateLiveBubbleText(status: String, body: String) {
        liveTextView?.text = body.ifBlank { status.ifBlank { "صحبت کنید..." } }
    }

    private fun removeLiveBubble() {
        dismissAlternativesPopup()
        liveBubbleView?.let { runCatching { windowManager.removeView(it) } }
        liveBubbleView = null
        liveBubbleParams = null
        liveTextView = null
        liveUndoBtn = null
        liveWaveformView = null
        liveStopActionBtn = null
    }

    private fun startPulseAnimation() {
        val icon = bubbleView ?: return
        pulseAnimator?.cancel()
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 620L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { anim ->
                icon.setRingState(LiquidGlassFloatingIconView.RingState.RECORDING, anim.animatedValue as Float)
            }
            start()
        }
    }

    private fun stopPulseAnimation() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        bubbleView?.setRingState(LiquidGlassFloatingIconView.RingState.IDLE, 0f)
    }

    /**
     * Positioned safely above bottom navigation bars (y = 116dp) and tinted with active color theme.
     */
    private fun showToastPill(message: String) {
        mainHandler.post {
            hideToastRunnable?.let { mainHandler.removeCallbacks(it) }
            toastPillView?.let { runCatching { windowManager.removeView(it) } }
            toastPillView = null

            val pill = TextView(this).apply {
                text = message
                setTextColor(Color.parseColor("#060A12"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                vazirFont?.let { typeface = Typeface.create(it, Typeface.BOLD) }
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(activePalette.floatingAccentStartHex, activePalette.floatingAccentEndHex)
                ).apply {
                    cornerRadius = dp(24).toFloat()
                }
                setPadding(dp(18), dp(9), dp(18), dp(9))
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }

            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = dp(116)
            }

            toastPillView = pill
            runCatching { windowManager.addView(pill, lp) }

            val hideTask = Runnable {
                toastPillView?.let { runCatching { windowManager.removeView(it) } }
                toastPillView = null
            }
            hideToastRunnable = hideTask
            mainHandler.postDelayed(hideTask, 2600L)
        }
    }

    private fun removeAllOverlayViews() {
        stopPulseAnimation()
        stopProcessingAnimation()
        streamingCollectorJob?.cancel()
        streamingPipeline?.stop()
        hideDismissZone()
        dismissQuickMenu()
        removeLiveBubble()
        hideToastRunnable?.let { mainHandler.removeCallbacks(it) }
        toastPillView?.let { runCatching { windowManager.removeView(it) } }
        toastPillView = null
        detachBubbleView()
    }

    private fun stopAllAndExit() {
        stopRecordingInternal(finalizeResult = false)
        removeAllOverlayViews()
        _isRunning.value = false
        _isIconHidden.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).roundToInt()
}
