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
import com.offlineai.app.core.storage.ShardyColorPalette
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.LiveAsrEvent
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.asr.WordTimestamp
import com.offlineai.app.ui.navigation.NavRoutes
import com.offlineai.app.widget.ShardyWidgetHelper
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
 * Wispr-Flow-style Floating Offline Voice-to-Text Overlay Service for Shardy.
 *
 * Key guarantees:
 * - Minimal circular transparent Shardy logo (default 40dp, zero dark square border) tinted by active color theme.
 * - Smart visibility (default ONLY_WHEN_TYPING): appears ONLY when focused in an editable text box;
 *   completely hidden (View.GONE) with zero CPU/battery drain the rest of the time.
 * - Slim, sleek recording bar right above the keyboard with live waveform, streaming text, and framed «قطع و درج».
 * - Direct cursor insertion via AccessibilityService with instant clipboard fallback («کپی شد، بچسبان»).
 * - Drag-to-edge or bottom dismiss hides temporarily (restorable from persistent notification).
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
    private var activePalette = ShardyColorPalette.CYAN
    private var isA11yConnected = false
    private var isTextFieldFocused = false
    private var userHasManuallyMoved = false
    private var vazirFont: Typeface? = null

    private var bubbleView: FrameLayout? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var idleRimView: View? = null
    private var recordingRingView: View? = null

    private var liveBubbleView: LinearLayout? = null
    private var liveBubbleParams: WindowManager.LayoutParams? = null
    private var liveTextView: TextView? = null
    private var liveStatusView: TextView? = null
    private var liveWaveformView: FloatingWaveformView? = null
    private var liveStopActionBtn: TextView? = null

    private var dismissZoneView: FrameLayout? = null
    private var menuView: LinearLayout? = null
    private var toastPillView: TextView? = null

    @Volatile
    private var isRecording = false
    @Volatile
    private var isProcessing = false
    private var recordingJob: Job? = null
    private var liveSession: TinyAsrEngine.LiveAsrSession? = null
    private var committedWordsSnapshot = mutableListOf<WordTimestamp>()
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
        createNotificationChannel()
        observeSettingsAndFocus()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAllAndExit()
                return START_NOT_STICKY
            }
            ACTION_HIDE_ICON -> {
                hideIconTemporarily()
                return START_STICKY
            }
            ACTION_SHOW_ICON, ACTION_START, null -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopAllAndExit()
                    return START_NOT_STICKY
                }
                _isRunning.value = true
                _isIconHidden.value = false
                startOrUpdateForeground(recording = isRecording, iconHidden = false)
                ensureBubbleAttached()
                updateEffectiveIconVisibility(animate = false)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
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
                ShardyTextInsertAccessibilityService.isTextFieldFocusedFlow
            ) { prefs: UserPreferences, connected: Boolean, focused: Boolean ->
                Triple(prefs, connected, focused)
            }.collectLatest { (prefs, connected, focused) ->
                val dockSideChanged = bubbleSettings.dockSide != prefs.floatingSettings.dockSide
                bubbleSettings = prefs.floatingSettings
                activePalette = prefs.colorPalette
                isA11yConnected = connected
                isTextFieldFocused = focused

                if (dockSideChanged) {
                    userHasManuallyMoved = false
                }
                applyBubbleVisualSettings(snapToConfiguredSide = dockSideChanged)
                updateEffectiveIconVisibility(animate = true)
                if (_isRunning.value) {
                    startOrUpdateForeground(recording = isRecording, iconHidden = _isIconHidden.value)
                }
            }
        }
    }

    private fun updateEffectiveIconVisibility(animate: Boolean) {
        val view = bubbleView ?: return
        val shouldShow = FloatingVisibilityPolicy.shouldShowIcon(
            visibilityMode = bubbleSettings.visibilityMode,
            isAccessibilityConnected = isA11yConnected || ShardyTextInsertAccessibilityService.isServiceEnabled(this),
            isTextFieldFocused = isTextFieldFocused,
            isRecording = isRecording,
            isProcessing = isProcessing,
            isManuallyHidden = _isIconHidden.value
        )
        if (shouldShow) {
            if (view.visibility != View.VISIBLE) {
                view.visibility = View.VISIBLE
                if (animate) {
                    view.alpha = 0f
                    view.scaleX = 0.82f
                    view.scaleY = 0.82f
                    view.animate()
                        .alpha(bubbleSettings.opacity)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(150L)
                        .start()
                } else {
                    view.alpha = bubbleSettings.opacity
                    view.scaleX = 1f
                    view.scaleY = 1f
                }
            }
        } else {
            if (view.visibility == View.VISIBLE) {
                dismissQuickMenu()
                view.animate().cancel()
                view.visibility = View.GONE
            }
        }
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "آیکون شناور شاردی",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "اعلان سبک برای فعال بودن دکمه شناور تبدیل صدا به متن آفلاین"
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
            recording -> "شاردی در حال ضبط صدای آفلاین..."
            iconHidden -> "آیکون شناور شاردی پنهان است"
            smartWaiting && !isA11yConnected -> "نیاز به فعال‌سازی دسترس‌پذیری"
            smartWaiting -> "آیکون شناور آماده (فقط موقع نوشتن)"
            else -> "آیکون شناور شاردی فعال است"
        }
        val text = when {
            recording -> "برای درج متن، دکمه «قطع و درج» یا خود آیکون را بزنید"
            iconHidden -> "برای نمایش دوباره آیکون روی دکمه زیر بزنید"
            smartWaiting && !isA11yConnected -> "برای نمایش خودکار کنار کادر متن، سرویس دسترس‌پذیری را در تنظیمات فعال کنید"
            smartWaiting -> "وقتی وارد کادر متنی شوید آیکون کوچک ظاهر می‌شود • بدون مصرف باتری"
            else -> "آماده ضبط آفلاین • بدون مصرف باتری در حالت عادی"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_shardy)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (iconHidden) {
            val showPending = PendingIntent.getService(
                this, 12,
                Intent(this, FloatingVoiceService::class.java).setAction(ACTION_SHOW_ICON),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "نمایش دوباره آیکون", showPending)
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

    /**
     * Minimal, transparent-edge circular floating Shardy pill (Wispr Flow style: default 40dp,
     * zero dark square border, subtle theme-colored rim).
     */
    private fun ensureBubbleAttached() {
        if (bubbleView != null) return

        val sizePx = dp(bubbleSettings.sizeDp)
        val dm = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = configuredDockX(sizePx)
            // Dock comfortably near typing / keyboard height (Wispr Flow style)
            y = (dm.heightPixels * 0.54f).roundToInt()
        }

        val root = FrameLayout(this).apply {
            alpha = bubbleSettings.opacity
            setBackgroundColor(Color.TRANSPARENT)
            clipChildren = false
            clipToPadding = false
            visibility = View.GONE
        }

        val rim = View(this).apply {
            background = buildIdleRimDrawable()
        }
        root.addView(rim, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val ring = View(this).apply {
            background = buildRecordingRingDrawable()
            visibility = View.GONE
        }
        root.addView(ring, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // Transparent circular cutout logo with oval outline shadow — ZERO dark square around icon!
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.shardy_logo_circle)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.TRANSPARENT)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            clipToOutline = true
            elevation = dp(5).toFloat()
        }

        val pad = dp(2)
        root.addView(
            logo,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
                setMargins(pad, pad, pad, pad)
            }
        )

        attachTouchHandler(root, params)

        bubbleView = root
        bubbleParams = params
        idleRimView = rim
        recordingRingView = ring

        runCatching { windowManager.addView(root, params) }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun buildIdleRimDrawable(): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.TRANSPARENT)
        setStroke(dp(2), withAlpha(activePalette.floatingAccentStartHex, 215))
    }

    private fun buildRecordingRingDrawable(): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(withAlpha(activePalette.floatingAccentStartHex, 52))
        setStroke(dp(3), activePalette.floatingAccentStartHex)
    }

    private fun applyBubbleVisualSettings(snapToConfiguredSide: Boolean = false) {
        val view = bubbleView ?: return
        val params = bubbleParams ?: return
        val sizePx = dp(bubbleSettings.sizeDp)
        view.alpha = bubbleSettings.opacity
        idleRimView?.background = buildIdleRimDrawable()
        if (!isProcessing) {
            recordingRingView?.background = buildRecordingRingDrawable()
        }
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
        liveTextView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, bubbleSettings.bubbleFontSizeSp)
        liveStopActionBtn?.text = stopButtonLabel()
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

        if (!container.modelManager.areAsrModelsReady()) {
            showToastPill("مدل تبدیل صدا دانلود نشده؛ در حال باز کردن مدل‌ها")
            openAppRoute(NavRoutes.MODELS)
            return
        }

        isRecording = true
        committedWordsSnapshot = mutableListOf()
        latestLiveText = ""
        recordingStartMs = SystemClock.elapsedRealtime()
        updateEffectiveIconVisibility(animate = false)
        startOrUpdateForeground(recording = true, iconHidden = false)
        startPulseAnimation()
        showSlimRecordingBar("در حال آماده‌سازی...")

        val useSilenceAutoStop = bubbleSettings.silenceAutoStopEnabled
        val silenceTracker = SilenceAutoStopTracker(
            silenceThresholdMs = bubbleSettings.silenceTimeoutMs
        ).also { it.reset(SystemClock.elapsedRealtime()) }

        recordingJob = serviceScope.launch {
            var latestPartial = ""
            try {
                if (container.llamaEngine.isLoaded) {
                    withContext(Dispatchers.IO) { runCatching { container.llamaEngine.unload() } }
                }

                val session = withContext(Dispatchers.IO) {
                    container.tinyAsrEngine.openLiveSession()
                }
                liveSession = session
                updateLiveBubbleText(status = "در حال گوش دادن...", body = "")

                var latestVisualAmp = 0f
                container.audioRecorder.recordLoop(
                    isPaused = { !isRecording },
                    onAmplitude = { amp ->
                        latestVisualAmp = amp
                        liveWaveformView?.pushAmplitude(amp)
                    },
                    onAudioChunk = { floatSamples, length ->
                        if (!isRecording) return@recordLoop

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
                        latestLiveText = combined
                        if (changed) {
                            mainHandler.post {
                                updateLiveBubbleText(status = "ضبط آفلاین", body = combined)
                            }
                        }

                        // Optional silence auto-stop (ONLY if user enabled it in Settings)
                        if (useSilenceAutoStop) {
                            val approxRms = latestVisualAmp / 4.5f
                            val shouldStop = silenceTracker.onSample(
                                nowMs = SystemClock.elapsedRealtime(),
                                audioRms = approxRms,
                                currentText = combined
                            )
                            if (shouldStop && isRecording) {
                                mainHandler.post { stopRecordingInternal(finalizeResult = true) }
                            }
                        }
                    }
                )
            } catch (_: CancellationException) {
                // Normal stop cancellation
            } catch (t: Throwable) {
                isRecording = false
                isProcessing = false
                stopPulseAnimation()
                removeLiveBubble()
                updateEffectiveIconVisibility(animate = true)
                startOrUpdateForeground(recording = false, iconHidden = _isIconHidden.value)
                showToastPill(t.message ?: "خطا در ضبط صدای آفلاین")
            }
        }
    }

    @Volatile
    private var lastDeliveredText: String = ""
    private var processingAnimator: ValueAnimator? = null

    private fun stopRecordingInternal(finalizeResult: Boolean) {
        if (!isRecording && liveSession == null) return
        isRecording = false
        stopPulseAnimation()

        recordingJob?.cancel()
        recordingJob = null

        val session = liveSession
        liveSession = null
        val durationSec = ((SystemClock.elapsedRealtime() - recordingStartMs).coerceAtLeast(500L)) / 1000f

        if (!finalizeResult || session == null) {
            isProcessing = false
            serviceScope.launch(Dispatchers.IO) {
                runCatching { session?.close() }
                runCatching { container.tinyAsrEngine.unload() }
            }
            removeLiveBubble()
            updateEffectiveIconVisibility(animate = true)
            startOrUpdateForeground(recording = false, iconHidden = _isIconHidden.value)
            return
        }

        // Distinct processing state
        isProcessing = true
        startProcessingAnimation()
        val fallbackText = latestLiveText
        val wordsCopy = committedWordsSnapshot.toMutableList()
        liveStopActionBtn?.isEnabled = false
        updateLiveBubbleText(status = "در حال درج...", body = fallbackText)

        serviceScope.launch {
            val finalWords = withContext(Dispatchers.IO) {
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

            val rawSpoken = AsrJsonCodec.wordsToText(finalWords).ifBlank { fallbackText }.trim()

            // Check if user spoke a Voice Edit Command targeting the previous text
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
                val (dictMap, shortcutsMap) = withContext(Dispatchers.IO) {
                    val d = runCatching { container.floatingLexiconRepository.getDictionaryMap() }.getOrDefault(emptyMap())
                    val s = runCatching { container.floatingLexiconRepository.getShortcutsMap() }.getOrDefault(emptyMap())
                    d to s
                }
                val hostPkg = if (bubbleSettings.toneAdaptEnabled) {
                    ShardyTextInsertAccessibilityService.getActiveHostPackageName()
                } else null

                processedText = SmartSpeechCleaner.clean(
                    rawText = rawSpoken,
                    options = SmartCleanupOptions(
                        enabled = bubbleSettings.smartCleanupEnabled,
                        adaptToneToTargetApp = bubbleSettings.toneAdaptEnabled,
                        targetPackageName = hostPkg,
                        personalDictionary = dictMap,
                        voiceShortcuts = shortcutsMap
                    )
                )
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
            val outcome = FloatingClipboardHelper.finalizeText(
                rawText = processedText,
                autoCopyEnabled = bubbleSettings.autoCopyEnabled,
                writer = AndroidClipboardWriter(this@FloatingVoiceService),
                label = "Shardy",
                deliveryMode = bubbleSettings.deliveryMode,
                directInserter = directInserter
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
            showToastPill(outcome.userMessageFa)
        }
    }

    private fun startProcessingAnimation() {
        val ring = recordingRingView ?: return
        ring.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(withAlpha(activePalette.floatingAccentEndHex, 58))
            setStroke(dp(3), activePalette.floatingAccentEndHex)
        }
        ring.visibility = View.VISIBLE
        processingAnimator?.cancel()
        processingAnimator = ValueAnimator.ofFloat(0.95f, 1.24f).apply {
            duration = 460L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { anim ->
                val s = anim.animatedValue as Float
                ring.scaleX = s
                ring.scaleY = s
                ring.alpha = 0.92f
            }
            start()
        }
    }

    private fun stopProcessingAnimation() {
        processingAnimator?.cancel()
        processingAnimator = null
        recordingRingView?.apply {
            background = buildRecordingRingDrawable()
            visibility = View.GONE
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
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
     * Wispr-Flow-style slim floating recording bar docked cleanly right above the keyboard:
     * tiny live waveform + real-time Persian text + framed «قطع و درج» button + compact × cancel.
     */
    private fun showSlimRecordingBar(initialStatus: String) {
        removeLiveBubble()
        val dm = resources.displayMetrics

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(activePalette.floatingBarBgHex)
                setStroke(dp(1), withAlpha(activePalette.floatingAccentStartHex, 175))
            }
            elevation = dp(12).toFloat()
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val wave = FloatingWaveformView(this).apply {
            setAccentColors(activePalette.floatingAccentStartHex, activePalette.floatingAccentEndHex)
        }

        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
        }

        val statusTv = TextView(this).apply {
            text = initialStatus
            setTextColor(activePalette.floatingAccentStartHex)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            vazirFont?.let { typeface = it }
            maxLines = 1
        }

        val bodyTv = TextView(this).apply {
            text = "صحبت کنید..."
            setTextColor(Color.parseColor("#F8FAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, bubbleSettings.bubbleFontSizeSp)
            maxLines = 2
            vazirFont?.let { typeface = it }
        }
        textColumn.addView(statusTv)
        textColumn.addView(bodyTv)

        val stopInsertBtn = TextView(this).apply {
            text = stopButtonLabel()
            setTextColor(Color.parseColor("#060A12"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            vazirFont?.let { typeface = Typeface.create(it, Typeface.BOLD) }
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(activePalette.floatingAccentStartHex, activePalette.floatingAccentEndHex)
            ).apply {
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { stopRecordingInternal(finalizeResult = true) }
        }

        val cancelBtn = TextView(this).apply {
            text = "×"
            setTextColor(Color.parseColor("#F87171"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#26EF4444"))
                setStroke(dp(1), Color.parseColor("#66EF4444"))
            }
            setOnClickListener { stopRecordingInternal(finalizeResult = false) }
        }

        bar.addView(wave, LinearLayout.LayoutParams(dp(44), dp(22)))
        bar.addView(textColumn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(
            stopInsertBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(6)
            }
        )
        bar.addView(cancelBtn, LinearLayout.LayoutParams(dp(34), dp(34)))

        val barWidthPx = (dm.widthPixels * 0.92f).roundToInt().coerceAtMost(dp(396))
        val aboveKeyboardOffset = if (isTextFieldFocused) dp(304) else dp(114)
        val lp = WindowManager.LayoutParams(
            barWidthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = aboveKeyboardOffset
        }

        liveBubbleView = bar
        liveBubbleParams = lp
        liveStatusView = statusTv
        liveTextView = bodyTv
        liveWaveformView = wave
        liveStopActionBtn = stopInsertBtn

        runCatching { windowManager.addView(bar, lp) }
    }

    private fun updateLiveBubbleText(status: String, body: String) {
        liveStatusView?.text = status
        liveTextView?.text = body.ifBlank { "صحبت کنید..." }
    }

    private fun removeLiveBubble() {
        liveBubbleView?.let { runCatching { windowManager.removeView(it) } }
        liveBubbleView = null
        liveBubbleParams = null
        liveStatusView = null
        liveTextView = null
        liveWaveformView = null
        liveStopActionBtn = null
    }

    private fun startPulseAnimation() {
        val ring = recordingRingView ?: return
        ring.background = buildRecordingRingDrawable()
        ring.visibility = View.VISIBLE
        pulseAnimator?.cancel()
        pulseAnimator = ValueAnimator.ofFloat(1.0f, 1.32f).apply {
            duration = 620L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { anim ->
                val s = anim.animatedValue as Float
                ring.scaleX = s
                ring.scaleY = s
                ring.alpha = 1.48f - s * 0.65f
            }
            start()
        }
    }

    private fun stopPulseAnimation() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        recordingRingView?.apply {
            visibility = View.GONE
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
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
                elevation = dp(10).toFloat()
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
        hideDismissZone()
        dismissQuickMenu()
        removeLiveBubble()
        hideToastRunnable?.let { mainHandler.removeCallbacks(it) }
        toastPillView?.let { runCatching { windowManager.removeView(it) } }
        toastPillView = null
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        bubbleParams = null
        idleRimView = null
        recordingRingView = null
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
