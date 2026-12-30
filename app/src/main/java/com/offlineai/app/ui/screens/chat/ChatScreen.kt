package com.offlineai.app.ui.screens.chat

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.offlineai.app.ui.components.ShardyTextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.offlineai.app.R
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.chat.ChatSessionEntity
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.tts.ShardyTtsController
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.engine.chat.ThinkingReplyParser
import com.offlineai.app.engine.chat.ShardyOnlineClient
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandGradientHorizontal
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.RecordCrimson
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import com.offlineai.app.ui.theme.ShardySprings
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning
import com.offlineai.app.ui.theme.expressiveClickable
import com.offlineai.app.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

private data class StarterPrompt(val label: String, val promptText: String)

private val PERSIAN_STARTER_PROMPTS = listOf(
    StarterPrompt(
        label = "خلاصه‌سازی متن",
        promptText = "لطفاً این متن را در ۳ نکته کوتاه و واضح به فارسی خلاصه کن:\n"
    ),
    StarterPrompt(
        label = "اصلاح نوشته و نگارش",
        promptText = "لطفاً این متن فارسی را از نظر نگارشی و املایی اصلاح و روان کن:\n"
    ),
    StarterPrompt(
        label = "نوشتن پیام رسمی",
        promptText = "یک پیام کوتاه، محترمانه و رسمی برای هماهنگی جلسه کاری بنویس."
    ),
    StarterPrompt(
        label = "ایده‌پردازی سریع",
        promptText = "۵ ایده عملی و کم‌هزینه برای شروع یک کار آنلاین پیشنهاد بده."
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    preferencesRepository: PreferencesRepository,
    tokenStore: SecureTokenStore,
    onlineClient: ShardyOnlineClient,
    llamaEngine: LlamaEngine,
    tinyAsrEngine: TinyAsrEngine,
    audioRecorder: AudioRecorder,
    chatRepository: ChatRepository,
    ttsSpeaker: ShardyTtsController,
    initialSessionId: Long?,
    initialMode: ChatMode?,
    initialDraftText: String?,
    onDraftConsumed: () -> Unit,
    outputFontSizeSp: Float,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenTokenSetup: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSessionChanged: (Long?) -> Unit = {},
    onModeChanged: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vm: ChatViewModel = viewModel(
        factory = ChatViewModel.Factory(
            llamaEngine = llamaEngine,
            onlineClient = onlineClient,
            tokenStore = tokenStore,
            tinyAsrEngine = tinyAsrEngine,
            audioRecorder = audioRecorder,
            modelManager = modelManager,
            chatRepository = chatRepository
        )
    )

    val uiState by vm.uiState.collectAsState()
    LaunchedEffect(uiState.currentSessionId) { onSessionChanged(uiState.currentSessionId) }
    LaunchedEffect(uiState.chatMode) { onModeChanged(uiState.chatMode.name) }
    val messages by vm.messages.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val historyQuery by vm.historySearchQuery.collectAsState()
    val modelStatuses by modelManager.statuses.collectAsState()
    val hasToken by tokenStore.hasTokenFlow.collectAsState()
    val prefs by preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences())
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())
    val speakingMsgId by ttsSpeaker.speakingMessageId.collectAsState()

    val activeChatId by modelManager.selectedChatModelId.collectAsState()
    val chatModelStatus = modelStatuses[activeChatId] ?: modelStatuses[OfflineChatModelModule.id] ?: ModelStatus.NotDownloaded
    val isOfflineModelReady = modelManager.isOfflineChatReady()
    val activeChatTierLabel = modelManager.activeChatTierLabelFa()

    var showHistorySheet by remember { mutableStateOf(false) }
    var editingMessageText by remember { mutableStateOf<String?>(null) }
    var showMicPermissionDialog by remember { mutableStateOf(false) }
    var lowRamBannerDismissed by remember { mutableStateOf(false) }
    var showOnlinePrivacyDialog by remember { mutableStateOf(false) }
    var pendingOnlineSendText by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.toggleVoiceInput()
        } else {
            showMicPermissionDialog = true
        }
    }

    LaunchedEffect(initialMode) {
        if (initialMode != null) {
            vm.switchMode(initialMode)
        }
    }
    LaunchedEffect(initialSessionId) {
        if (initialSessionId != null && initialSessionId > 0L) {
            vm.openSession(initialSessionId)
        }
    }
    LaunchedEffect(initialDraftText) {
        if (!initialDraftText.isNullOrBlank()) {
            vm.setDraftFromExternal(initialDraftText)
            onDraftConsumed()
        }
    }
    LaunchedEffect(isOfflineModelReady, uiState.chatMode) {
        if (uiState.chatMode == ChatMode.OFFLINE && isOfflineModelReady) {
            vm.preloadOfflineModelIfReady()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            ttsSpeaker.stop()
            vm.releaseResourcesOnExit()
        }
    }

    val listState = rememberLazyListState()
    val imeBottomPx = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)
    LaunchedEffect(messages.size, uiState.streamingText.length, imeBottomPx > 0) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val lastUserMessageIndex = remember(messages) { messages.indexOfLast { it.role == "user" } }
    val lastAssistantMessageIndex = remember(messages) { messages.indexOfLast { it.role == "assistant" } }
    val extended = LocalExtendedColors.current

    fun triggerSend(overrideText: String? = null) {
        if (uiState.chatMode == ChatMode.ONLINE && !prefs.onlinePrivacyAcknowledged) {
            pendingOnlineSendText = overrideText ?: uiState.inputText
            showOnlinePrivacyDialog = true
        } else {
            ttsSpeaker.stop()
            vm.sendMessage(overrideText)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {
        PersianScreenTopBar(
            title = if (uiState.chatMode == ChatMode.OFFLINE) "شاردی آفلاین" else "شاردی آنلاین",
            subtitle = when {
                uiState.chatMode == ChatMode.ONLINE -> {
                    if (!isOnline) "اینترنت قطع است — می‌توانید روی آفلاین بروید"
                    else if (hasToken) "متصل با توکن شخصی شما • پاسخ جریانی"
                    else "شاردی آنلاین آماده • پاسخ جریانی"
                }
                !isOfflineModelReady -> "هسته آفلاین هنوز دانلود نشده است"
                uiState.engineState == ChatEngineState.LOADING_MODEL -> "در حال آماده‌سازی شاردی آفلاین در رم..."
                uiState.engineState == ChatEngineState.GENERATING -> "شاردی در حال نوشتن پاسخ..."
                else -> {
                    val ctx = uiState.memoryProfile?.contextTokens ?: 2048
                    "مدل $activeChatTierLabel • کاملاً روی گوشی (${PersianFormat.number(ctx)} توکن)"
                }
            },
            onBack = if (showBackButton) onBack else null,
            actions = {
                IconButton(onClick = { showHistorySheet = true }) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = "تاریخچه گفتگوها",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = {
                        ttsSpeaker.stop()
                        vm.startNewChat()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddComment,
                        contentDescription = "گفتگوی جدید",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )

        // Permanent Offline / Online Mode Switcher & Destination Clarity Indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(extended.surfaceElevated)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChatModeChip(
                label = "شاردی آفلاین",
                icon = Icons.Outlined.CloudOff,
                selected = uiState.chatMode == ChatMode.OFFLINE,
                accentColor = BrandTurquoise,
                onClick = { vm.switchMode(ChatMode.OFFLINE) },
                modifier = Modifier.weight(1f)
            )
            ChatModeChip(
                label = "شاردی آنلاین",
                icon = Icons.Outlined.Language,
                selected = uiState.chatMode == ChatMode.ONLINE,
                accentColor = BrandViolet,
                onClick = { vm.switchMode(ChatMode.ONLINE) },
                modifier = Modifier.weight(1f)
            )
        }

        // Gate 1: Offline mode without downloaded offline chat core
        if (uiState.chatMode == ChatMode.OFFLINE && !isOfflineModelReady) {
            OfflineChatSetupGuide(
                status = chatModelStatus,
                isOnline = isOnline,
                onStartOrResumeDownload = { modelManager.startDownload(OfflineChatModelModule.id) },
                onPauseDownload = { modelManager.pauseDownload(OfflineChatModelModule.id) },
                onOpenModels = onOpenModels
            )
            return@Column
        }

        // Gate 2: Online mode without internet (built-in hidden access is ready out-of-the-box)
        if (uiState.chatMode == ChatMode.ONLINE && !isOnline) {
            OnlineChatSetupGuide(
                hasToken = true,
                isOnline = false,
                onOpenTokenSetup = onOpenTokenSetup,
                onSwitchToOffline = { vm.switchMode(ChatMode.OFFLINE) }
            )
            return@Column
        }

        // Low-RAM gentle warning banner on 4 GB phones (Offline mode only)
        val memProfile = uiState.memoryProfile
        AnimatedVisibility(
            visible = uiState.chatMode == ChatMode.OFFLINE &&
                memProfile?.isLowRamWarning == true &&
                !lowRamBannerDismissed
        ) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                ModernCard(contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Memory,
                            contentDescription = null,
                            tint = StatusWarning,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "حالت صرفه‌جویی خودکار فعال است (کانتکست ۲۰۴۸ توکن). برای اجرای روان‌تر روی گوشی‌های ۴ گیگابایت رم، اپ‌های باز دیگر را ببندید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { lowRamBannerDismissed = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "بستن", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Transparent online destination notice strip
        AnimatedVisibility(visible = uiState.chatMode == ChatMode.ONLINE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BrandViolet.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = BrandViolet,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (hasToken) "حالت آنلاین با توکن شخصی شما فعال است."
                    else "حالت آنلاین فعال است: پیام‌های این گفتگو از طریق اینترنت پردازش می‌شوند.",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandViolet
                )
            }
        }

        // Error Banner
        AnimatedVisibility(visible = uiState.errorMessage != null) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                ModernCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = StatusError,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalExtendedColors.current.statusErrorText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    vm.clearError()
                                    if (uiState.chatMode == ChatMode.OFFLINE) vm.preloadOfflineModelIfReady()
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("تلاش مجدد", maxLines = 1, softWrap = false)
                            }
                            if (uiState.chatMode == ChatMode.ONLINE) {
                                OutlinedButton(onClick = onOpenTokenSetup, shape = RoundedCornerShape(12.dp)) {
                                    Text("تنظیم توکن", maxLines = 1, softWrap = false)
                                }
                            } else {
                                OutlinedButton(onClick = onOpenModels, shape = RoundedCornerShape(12.dp)) {
                                    Text("صفحه مدل‌ها", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Shape-Morphing Loading Indicator (DESIGN.md: never circular spinner)
        AnimatedVisibility(visible = uiState.engineState == ChatEngineState.LOADING_MODEL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShardyMorphLoadingIndicator(
                    size = 20.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "در حال آماده‌سازی شاردی آفلاین در حافظه گوشی...",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        // Messages Area or Onboarding Persian Empty State (3-5 tappable real-task prompts)
        if (messages.isEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.shardy_logo_circle),
                            contentDescription = "لوگوی Shardy",
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = if (uiState.chatMode == ChatMode.OFFLINE) {
                                "سلام! من شاردی آفلاین هستم"
                            } else {
                                "سلام! من شاردی آنلاین هستم"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (uiState.chatMode == ChatMode.OFFLINE) {
                                "دستیار فارسی‌زبان روی خود گوشی — بدون اینترنت و با آزادسازی خودکار رم."
                            } else {
                                "پاسخ‌گویی سریع آنلاین با امکان جابه‌جایی آنی به حالت آفلاین در بالای صفحه."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                item {
                    Text(
                        text = "پیشنهادهای شروع گفتگو",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PERSIAN_STARTER_PROMPTS.forEach { starter ->
                            StarterPromptChip(
                                label = starter.label,
                                onClick = {
                                    if (starter.promptText.endsWith("\n")) {
                                        vm.onInputChanged(starter.promptText)
                                    } else {
                                        triggerSend(starter.promptText)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(messages, key = { _, msg -> msg.id }) { idx, msg ->
                    val showDayHeader = idx == 0 ||
                        !JalaliCalendar.isSameLocalDay(messages[idx - 1].createdAtMillis, msg.createdAtMillis)
                    if (showDayHeader) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            StatusPill(
                                text = JalaliCalendar.formatDateOnly(msg.createdAtMillis),
                                containerColor = extended.surfaceElevated,
                                contentColor = extended.textMuted
                            )
                        }
                    }

                    val isStreamingThis = uiState.streamingMessageId == msg.id &&
                        uiState.engineState == ChatEngineState.GENERATING
                    val displayContent = if (isStreamingThis) uiState.streamingText else msg.content

                    ChatBubbleItem(
                        message = msg,
                        displayContent = displayContent,
                        isStreaming = isStreamingThis,
                        isLastUserMessage = idx == lastUserMessageIndex,
                        isLastAssistantMessage = idx == lastAssistantMessageIndex,
                        isBusy = uiState.engineState == ChatEngineState.GENERATING,
                        isSpeaking = speakingMsgId == msg.id,
                        outputFontSizeSp = outputFontSizeSp,
                        onCopy = {
                            val cleanCopy = ThinkingReplyParser.stripThinking(displayContent)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Shardy Chat", cleanCopy))
                            onShowMessage("متن پاسخ کپی شد.")
                        },
                        onShare = {
                            val cleanShare = ThinkingReplyParser.stripThinking(displayContent)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, cleanShare)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "اشتراک‌گذاری پاسخ"))
                        },
                        onSpeakToggle = {
                            val cleanSpeak = ThinkingReplyParser.stripThinking(displayContent)
                            ttsSpeaker.speak(
                                messageId = msg.id,
                                text = cleanSpeak,
                                rate = prefs.ttsSpeed,
                                saveToHistory = true,
                                onModelMissing = onOpenModels,
                                onError = onShowMessage
                            )
                        },
                        onEditUserMessage = { editingMessageText = msg.content },
                        onRegenerate = {
                            ttsSpeaker.stop()
                            vm.regenerateLastResponse()
                        }
                    )
                }

                if (uiState.canContinueLastMessage && uiState.engineState != ChatEngineState.GENERATING) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            OutlinedButton(
                                onClick = { vm.continueLastResponse() },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ادامه پاسخ", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // Offline Voice Dictation Strip
        AnimatedVisibility(visible = uiState.voiceStatusHint != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(RecordCrimson.copy(alpha = 0.14f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = uiState.voiceStatusHint ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = RecordCrimson,
                    modifier = Modifier.weight(1f)
                )
                if (uiState.isVoiceListening) {
                    OutlinedButton(
                        onClick = { vm.stopVoiceInput(commitToField = true) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("پایان ضبط", color = RecordCrimson, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Dynamic context-refreshed follow-up chips (DESIGN.md)
        val contextualSuggestions = remember(messages.lastOrNull()?.id, messages.lastOrNull()?.content) {
            val last = messages.lastOrNull()?.content.orEmpty()
            when {
                messages.isEmpty() -> listOf("خلاصه ۳ نکته‌ای", "نوشتن ایمیل رسمی", "ترجمه فارسی به انگلیسی")
                last.contains("کد") || last.contains("برنامه") -> listOf("توضیح ساده‌تر", "مثال کوتاه‌تر بده", "تست بنویس")
                last.length > 260 -> listOf("کوتاه‌ترش کن", "تبدیل به چک‌لیست", "به انگلیسی ترجمه کن")
                else -> listOf("مثال عملی بده", "رسمی‌تر بنویس", "ادامه و جزئیات بیشتر")
            }
        }

        // Bottom Composer Bar
        ChatComposerBar(
            inputText = uiState.inputText,
            isGenerating = uiState.engineState == ChatEngineState.GENERATING,
            isVoiceListening = uiState.isVoiceListening,
            isVoiceFinalizing = uiState.isVoiceFinalizing,
            suggestedFollowUps = contextualSuggestions,
            onSuggestionClick = { chipText ->
                if (messages.isEmpty()) {
                    vm.onInputChanged("$chipText:\n")
                } else {
                    triggerSend(chipText)
                }
            },
            onInputChange = { vm.onInputChanged(it) },
            onMicClick = {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    vm.toggleVoiceInput()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onSendClick = { triggerSend() },
            onStopClick = { vm.stopGeneration() }
        )
    }

    // First-time Online Privacy Confirmation Dialog
    if (showOnlinePrivacyDialog) {
        AlertDialog(
            onDismissRequest = {
                showOnlinePrivacyDialog = false
                pendingOnlineSendText = null
            },
            title = { Text("اطلاع‌رسانی حریم خصوصی شاردی آنلاین") },
            text = {
                Text("در حالت «شاردی آنلاین»، پیام‌های همین گفتگو با توکن شخصی شما برای پردازش به سرور ارسال می‌شوند. در حالت «شاردی آفلاین» هیچ داده‌ای از گوشی خارج نمی‌شود. ادامه می‌دهید؟")
            },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        showOnlinePrivacyDialog = false
                        val toSend = pendingOnlineSendText
                        pendingOnlineSendText = null
                        scope.launch {
                            preferencesRepository.setOnlinePrivacyAcknowledged(true)
                        }
                        ttsSpeaker.stop()
                        vm.sendMessage(toSend)
                    }
                ) {
                    Text("متوجه شدم و ارسال کن")
                }
            },
            dismissButton = {
                ShardyTextButton(
                    onClick = {
                        showOnlinePrivacyDialog = false
                        pendingOnlineSendText = null
                    }
                ) {
                    Text("انصراف")
                }
            }
        )
    }

    // Chat History Sheet (for current mode: Offline or Online)
    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ChatHistorySheetContent(
                mode = uiState.chatMode,
                sessions = sessions,
                currentSessionId = uiState.currentSessionId,
                searchQuery = historyQuery,
                onSearchChange = { vm.onHistorySearchChanged(it) },
                onSelectSession = { id ->
                    showHistorySheet = false
                    vm.openSession(id)
                },
                onNewChat = {
                    showHistorySheet = false
                    vm.startNewChat()
                },
                onDeleteSession = { id ->
                    vm.deleteSession(id)
                    onShowMessage("گفتگو حذف شد.")
                },
                onDeleteAll = {
                    vm.deleteAllSessionsInCurrentMode()
                    onShowMessage("گفتگوهای این بخش پاک شدند.")
                }
            )
        }
    }

    // Edit Last User Message Dialog
    editingMessageText?.let { initial ->
        var draft by remember(initial) { mutableStateOf(initial) }
        AlertDialog(
            onDismissRequest = { editingMessageText = null },
            title = { Text("ویرایش آخرین پیام") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    minLines = 2,
                    maxLines = 6
                )
            },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        editingMessageText = null
                        ttsSpeaker.stop()
                        vm.editLastUserMessage(draft)
                    },
                    enabled = draft.isNotBlank()
                ) {
                    Text("ذخیره و تولید دوباره")
                }
            },
            dismissButton = {
                ShardyTextButton(onClick = { editingMessageText = null }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (showMicPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showMicPermissionDialog = false },
            title = { Text("دسترسی میکروفون لازم است") },
            text = {
                Text("برای تبدیل صدای شما به متن داخل کادر پیام به‌صورت آفلاین، دسترسی میکروفون را از تنظیمات گوشی فعال کنید.")
            },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        showMicPermissionDialog = false
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Text("تنظیمات")
                }
            },
            dismissButton = {
                ShardyTextButton(onClick = { showMicPermissionDialog = false }) {
                    Text("بستن")
                }
            }
        )
    }
}

@Composable
private fun ChatModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) accentColor.copy(alpha = 0.6f) else Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else LocalExtendedColors.current.textMuted,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onSurface else LocalExtendedColors.current.textMuted
            )
        }
    }
}

@Composable
private fun OnlineChatSetupGuide(
    hasToken: Boolean,
    isOnline: Boolean,
    onOpenTokenSetup: () -> Unit,
    onSwitchToOffline: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ModernCard(highlightBorder = true, contentPadding = PaddingValues(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.shardy_logo),
                            contentDescription = "لوگوی Shardy",
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (!hasToken) "ورود توکن شاردی آنلاین" else "اتصال اینترنت قطع است",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "شاردی آنلاین با توکن اختصاصی شما",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalExtendedColors.current.textMuted
                            )
                        }
                    }

                    Text(
                        text = if (!hasToken) {
                            "برای استفاده از شاردی آنلاین کافی است توکن شخصی شاردی خود را یک‌بار در حافظه امن گوشی وارد کنید. بدون توکن هم می‌توانید همیشه از شاردی آفلاین استفاده کنید."
                        } else {
                            "برای چت آنلاین اتصال اینترنت لازم است. همین الان می‌توانید بدون اینترنت روی «شاردی آفلاین» جابه‌جا شوید."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!hasToken) {
                            GradientActionButton(
                                text = "ورود توکن شاردی",
                                icon = Icons.Outlined.Key,
                                onClick = onOpenTokenSetup,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedButton(
                            onClick = onSwitchToOffline,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Icon(Icons.Outlined.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("رفتن به شاردی آفلاین")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineChatSetupGuide(
    status: ModelStatus,
    isOnline: Boolean,
    onStartOrResumeDownload: () -> Unit,
    onPauseDownload: () -> Unit,
    onOpenModels: () -> Unit
) {
    val extended = LocalExtendedColors.current
    val isDownloading = status is ModelStatus.Downloading || status is ModelStatus.Extracting
    val isPaused = status is ModelStatus.Paused
    val errorMsg = (status as? ModelStatus.Error)?.messageFa
    val speedBps = (status as? ModelStatus.Downloading)?.bytesPerSecond ?: 0L
    val downloadedBytes = when (status) {
        is ModelStatus.Downloading -> status.downloadedBytes
        is ModelStatus.Paused -> status.downloadedBytes
        is ModelStatus.Error -> status.downloadedBytes
        else -> 0L
    }
    val totalBytes = AppConfig.OFFLINE_CHAT_MODEL_BYTES
    val progress = (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ModernCard(highlightBorder = true, contentPadding = PaddingValues(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.shardy_logo),
                            contentDescription = "لوگوی Shardy",
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "راه‌اندازی شاردی آفلاین",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "اجرای کاملاً محلی روی گوشی بدون اینترنت",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.textMuted
                            )
                        }
                    }

                    Text(
                        text = "برای گفتگوی فارسی، ترجمه، خلاصه‌سازی و ایجنت‌های کاملاً آفلاین، هسته شاردی آفلاین یک‌بار روی حافظه داخلی گوشی دانلود می‌شود.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InfoPillTile("حجم دانلود", PersianFormat.bytes(totalBytes), Modifier.weight(1f))
                        InfoPillTile("زمان تقریبی", "۳ تا ۱۰ دقیقه", Modifier.weight(1f))
                    }

                    if (isDownloading || isPaused || downloadedBytes > 0L) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = extended.surfaceHighlight
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = buildString {
                                        append("${PersianFormat.bytes(downloadedBytes)} از ${PersianFormat.bytes(totalBytes)}")
                                        if (speedBps > 0L) append(" • ${PersianFormat.speed(speedBps)}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = PersianFormat.percent(progress),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "در صورت قطع اینترنت، دانلود از همین نقطه ادامه می‌یابد.",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.textMuted
                            )
                        }
                    }

                    if (errorMsg != null) {
                        Text(errorMsg, style = MaterialTheme.typography.bodySmall, color = LocalExtendedColors.current.statusErrorText)
                    } else if (!isOnline && !isDownloading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = LocalExtendedColors.current.statusWarningText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "اینترنت متصل نیست. برای دانلود اولیه بسته آفلاین به اینترنت متصل شوید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalExtendedColors.current.statusWarningText
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isDownloading) {
                            OutlinedButton(
                                onClick = onPauseDownload,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("توقف موقت")
                            }
                        } else {
                            GradientActionButton(
                                text = if (downloadedBytes > 0L) "ادامه دانلود" else "دانلود هسته آفلاین",
                                icon = Icons.Outlined.CloudDownload,
                                onClick = onStartOrResumeDownload,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Button(
                            onClick = onOpenModels,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extended.surfaceElevated,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text("صفحه مدل‌ها")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPillTile(title: String, value: String, modifier: Modifier = Modifier) {
    val extended = LocalExtendedColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(extended.surfaceElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = extended.textMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun StarterPromptChip(label: String, onClick: () -> Unit) {
    val extended = LocalExtendedColors.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, extended.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessageEntity,
    displayContent: String,
    isStreaming: Boolean,
    isLastUserMessage: Boolean,
    isLastAssistantMessage: Boolean,
    isBusy: Boolean,
    isSpeaking: Boolean,
    outputFontSizeSp: Float,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSpeakToggle: () -> Unit,
    onEditUserMessage: () -> Unit,
    onRegenerate: () -> Unit
) {
    val isUser = message.role == "user"
    val extended = LocalExtendedColors.current
    val timeLabel = remember(message.createdAtMillis) { formatPersianClock(message.createdAtMillis) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.Start else Alignment.End
    ) {
        val bubbleShape = RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = if (isUser) 6.dp else 20.dp,
            bottomEnd = if (isUser) 20.dp else 6.dp
        )

        Box(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(bubbleShape)
                .then(
                    if (isUser) {
                        Modifier.background(
                            Brush.linearGradient(
                                listOf(
                                    extended.accentStart.copy(alpha = if (extended.isDark) 0.24f else 0.16f),
                                    extended.accentEnd.copy(alpha = if (extended.isDark) 0.26f else 0.14f)
                                )
                            )
                        ).border(1.dp, extended.accentStart.copy(alpha = 0.42f), bubbleShape)
                    } else {
                        Modifier
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, extended.cardBorder, bubbleShape)
                    }
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val parsed = remember(displayContent, isStreaming, isUser) {
                    if (isUser) {
                        com.offlineai.app.engine.chat.ParsedAssistantReply(null, displayContent, false)
                    } else {
                        ThinkingReplyParser.parse(displayContent, isStreaming = isStreaming)
                    }
                }
                var showThinking by remember(message.id) { mutableStateOf(false) }

                if (!isUser && !parsed.thinkingText.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { showThinking = !showThinking },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showThinking) "پنهان کردن فکر" else "نمایش فکر",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showThinking) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    AnimatedVisibility(visible = showThinking) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, extended.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = parsed.thinkingText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    lineHeight = 20.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                if ((parsed.finalAnswer.isEmpty() && isStreaming) || parsed.isStillThinking) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShardyMorphLoadingIndicator(
                            size = 18.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (parsed.isStillThinking) "شاردی در حال فکر کردن و تحلیل..." else "شاردی در حال نگارش پاسخ...",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textMuted
                        )
                    }
                } else {
                    Text(
                        text = if (isStreaming) "${parsed.finalAnswer} ▍" else parsed.finalAnswer,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = outputFontSizeSp.sp,
                            lineHeight = (outputFontSizeSp * 1.55f).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = extended.textMuted)

                    if (!isStreaming && displayContent.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (isUser) {
                                SmallBubbleIcon(
                                    icon = if (isSpeaking) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = if (isSpeaking) "توقف خواندن" else "خواندن پیام",
                                    tint = if (isSpeaking) extended.statusErrorText else MaterialTheme.colorScheme.primary,
                                    onClick = onSpeakToggle
                                )
                                SmallBubbleIcon(Icons.Outlined.ContentCopy, "کپی پیام", extended.textMuted, onCopy)
                                if (isLastUserMessage && !isBusy) {
                                    SmallBubbleIcon(Icons.Outlined.Edit, "ویرایش پیام", MaterialTheme.colorScheme.primary, onEditUserMessage)
                                }
                            } else {
                                SmallBubbleIcon(
                                    icon = if (isSpeaking) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = if (isSpeaking) "توقف خواندن" else "خواندن پاسخ",
                                    tint = if (isSpeaking) extended.statusErrorText else MaterialTheme.colorScheme.primary,
                                    onClick = onSpeakToggle
                                )
                                SmallBubbleIcon(Icons.Outlined.ContentCopy, "کپی", extended.textMuted, onCopy)
                                SmallBubbleIcon(Icons.Outlined.Share, "اشتراک‌گذاری", extended.textMuted, onShare)
                                if (!isBusy) {
                                    SmallBubbleIcon(Icons.Outlined.Refresh, "تولید دوباره", BrandViolet, onRegenerate)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallBubbleIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ChatComposerBar(
    inputText: String,
    isGenerating: Boolean,
    isVoiceListening: Boolean,
    isVoiceFinalizing: Boolean,
    suggestedFollowUps: List<String> = emptyList(),
    onSuggestionClick: (String) -> Unit = {},
    onInputChange: (String) -> Unit,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit
) {
    val extended = LocalExtendedColors.current
    val reduceMotion = rememberReduceMotion()
    // Material 3 Expressive shape-morphing send -> stop button (circle <-> rounded square)
    val actionCorner by animateDpAsState(
        targetValue = if (isGenerating) 14.dp else 24.dp,
        animationSpec = ShardySprings.spatialFast(reduceMotion),
        label = "send_stop_morph"
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isVoiceListening) RecordCrimson.copy(alpha = 0.2f) else extended.surfaceElevated)
                        .border(1.dp, if (isVoiceListening) RecordCrimson else extended.cardBorder, CircleShape)
                        .expressiveClickable(enabled = !isGenerating && !isVoiceFinalizing, onClick = onMicClick),
                    contentAlignment = Alignment.Center
                ) {
                    if (isVoiceFinalizing) {
                        ShardyMorphLoadingIndicator(size = 22.dp, color = MaterialTheme.colorScheme.primary)
                    } else {
                        Icon(
                            imageVector = if (isVoiceListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                            contentDescription = if (isVoiceListening) "توقف ضبط" else "ورودی صوتی آفلاین",
                            tint = if (isVoiceListening) RecordCrimson else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = { Text("پیام خود را بنویسید یا با میکروفون بگویید...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.cardBorder,
                        focusedContainerColor = extended.surfaceElevated,
                        unfocusedContainerColor = extended.surfaceElevated
                    ),
                    modifier = Modifier.weight(1f)
                )

                val canSend = inputText.isNotBlank() && !isVoiceFinalizing
                val actionShape = RoundedCornerShape(actionCorner)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(actionShape)
                        .background(
                            when {
                                isGenerating -> Brush.horizontalGradient(listOf(RecordCrimson, RecordCrimson))
                                canSend -> extended.accentBrush
                                else -> Brush.horizontalGradient(listOf(extended.surfaceHighlight, extended.surfaceHighlight))
                            }
                        )
                        .expressiveClickable(
                            enabled = isGenerating || canSend,
                            onClick = if (isGenerating) onStopClick else onSendClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isGenerating) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.Send,
                        contentDescription = if (isGenerating) "توقف پاسخ" else "ارسال پیام",
                        tint = when {
                            isGenerating -> Color.White
                            canSend -> MaterialTheme.colorScheme.onPrimary
                            else -> extended.textMuted
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Context-refreshed pill suggestion chips under the input (DESIGN.md)
            if (suggestedFollowUps.isNotEmpty() && !isGenerating) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(suggestedFollowUps) { suggestion ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = androidx.compose.foundation.BorderStroke(1.dp, extended.cardBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .expressiveClickable { onSuggestionClick(suggestion) }
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatHistorySheetContent(
    mode: ChatMode,
    sessions: List<ChatSessionEntity>,
    currentSessionId: Long?,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSelectSession: (Long) -> Unit,
    onNewChat: () -> Unit,
    onDeleteSession: (Long) -> Unit,
    onDeleteAll: () -> Unit
) {
    var confirmClearAll by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("تاریخچه ${mode.labelFa}", style = MaterialTheme.typography.titleLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (sessions.isNotEmpty()) {
                    IconButton(onClick = { confirmClearAll = true }) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "حذف همه", tint = StatusError)
                    }
                }
                ShardyTextButton(onClick = onNewChat) {
                    Text("گفتگوی جدید", color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("جستجو در گفتگوها...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (sessions.isEmpty()) {
            Text(
                text = if (searchQuery.isBlank()) "هنوز گفتگویی در ${mode.labelFa} ذخیره نشده است." else "نتیجه‌ای پیدا نشد.",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalExtendedColors.current.textMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                textAlign = TextAlign.Center
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    ModernCard(
                        highlightBorder = session.id == currentSessionId,
                        onClick = { onSelectSession(session.id) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = JalaliCalendar.formatDateTime(session.updatedAtMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalExtendedColors.current.textMuted
                                )
                            }
                            IconButton(onClick = { onDeleteSession(session.id) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف گفتگو", tint = LocalExtendedColors.current.textMuted, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("حذف گفتگوهای ${mode.labelFa}؟") },
            text = { Text("همه گفتگوهای این بخش به‌صورت دائمی از گوشی پاک می‌شوند.") },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        confirmClearAll = false
                        onDeleteAll()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) {
                    Text("حذف همه")
                }
            },
            dismissButton = {
                ShardyTextButton(onClick = { confirmClearAll = false }) { Text("انصراف") }
            }
        )
    }
}

private fun formatPersianClock(epochMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val raw = String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    return PersianFormat.digitsOnly(raw)
}
