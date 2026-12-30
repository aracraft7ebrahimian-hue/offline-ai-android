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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.chat.ChatSessionEntity
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.chat.AndroidTtsSpeaker
import com.offlineai.app.engine.chat.LlamaEngine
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
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning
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
        promptText = "۵ ایده عملی و کم‌هزینه برای شروع یک کار آنلاین در ایران پیشنهاد بده."
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    llamaEngine: LlamaEngine,
    tinyAsrEngine: TinyAsrEngine,
    audioRecorder: AudioRecorder,
    chatRepository: ChatRepository,
    ttsSpeaker: AndroidTtsSpeaker,
    initialSessionId: Long?,
    initialDraftText: String?,
    onDraftConsumed: () -> Unit,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val vm: ChatViewModel = viewModel(
        factory = ChatViewModel.Factory(
            llamaEngine = llamaEngine,
            tinyAsrEngine = tinyAsrEngine,
            audioRecorder = audioRecorder,
            modelManager = modelManager,
            chatRepository = chatRepository
        )
    )

    val uiState by vm.uiState.collectAsState()
    val messages by vm.messages.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val historyQuery by vm.historySearchQuery.collectAsState()
    val modelStatuses by modelManager.statuses.collectAsState()
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())
    val speakingMsgId by ttsSpeaker.speakingMessageId.collectAsState()

    val chatModelStatus = modelStatuses[OfflineChatModelModule.id] ?: ModelStatus.NotDownloaded
    val isChatModelReady = chatModelStatus is ModelStatus.Ready

    var showHistorySheet by remember { mutableStateOf(false) }
    var editingMessageText by remember { mutableStateOf<String?>(null) }
    var showMicPermissionDialog by remember { mutableStateOf(false) }
    var lowRamBannerDismissed by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.toggleVoiceInput()
        } else {
            showMicPermissionDialog = true
        }
    }

    // Load initial session or external draft from ResultScreen ("ارسال به چت")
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

    // Auto-load LLM into RAM when model is ready and Chat screen is open
    LaunchedEffect(isChatModelReady) {
        if (isChatModelReady) {
            vm.preloadModelIfReady()
        }
    }

    // Release LLM RAM & stop TTS immediately upon leaving ChatScreen so Voice stays lightweight
    DisposableEffect(Unit) {
        onDispose {
            ttsSpeaker.stop()
            vm.releaseResourcesOnExit()
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, uiState.streamingText.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val lastUserMessageIndex = remember(messages) {
        messages.indexOfLast { it.role == "user" }
    }
    val lastAssistantMessageIndex = remember(messages) {
        messages.indexOfLast { it.role == "assistant" }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        PersianScreenTopBar(
            title = "چت آفلاین",
            subtitle = when {
                !isChatModelReady -> "مدل Qwen3.5-2B هنوز دانلود نشده است"
                uiState.engineState == ChatEngineState.LOADING_MODEL -> "در حال بارگذاری مدل در رم گوشی..."
                uiState.engineState == ChatEngineState.GENERATING -> "در حال نوشتن پاسخ..."
                else -> {
                    val ctx = uiState.memoryProfile?.contextTokens ?: 2048
                    "Qwen3.5-2B • کانتکست ${PersianFormat.number(ctx)} توکن • آفلاین"
                }
            },
            onBack = onBack,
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
                        tint = BrandCyan
                    )
                }
            }
        )

        // If Qwen3.5-2B is NOT downloaded, show Persian guide screen with size, ETA, and resumable download
        if (!isChatModelReady) {
            ChatModelSetupGuide(
                status = chatModelStatus,
                isOnline = isOnline,
                onStartOrResumeDownload = { modelManager.startDownload(OfflineChatModelModule.id) },
                onPauseDownload = { modelManager.pauseDownload(OfflineChatModelModule.id) },
                onOpenModels = onOpenModels
            )
            return@Column
        }

        // Low-RAM gentle warning banner for 4 GB phones (auto power-saving mode)
        val memProfile = uiState.memoryProfile
        AnimatedVisibility(visible = memProfile?.isLowRamWarning == true && !lowRamBannerDismissed) {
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
                            text = "حالت صرفه‌جویی خودکار فعال است (کانتکست ۲۰۴۸ توکن). برای سرعت و پایداری بهتر روی گوشی‌های ۴ گیگابایت رم، برنامه‌های باز دیگر را ببندید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { lowRamBannerDismissed = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "بستن",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Error Banner (Insufficient RAM / Incomplete Model / Decode Error)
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
                                color = StatusError,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    vm.clearError()
                                    vm.preloadModelIfReady()
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("تلاش مجدد")
                            }
                            TextButton(onClick = onOpenModels) {
                                Text("بررسی در صفحه مدل‌ها")
                            }
                        }
                    }
                }
            }
        }

        // Model Loading Indicator
        AnimatedVisibility(visible = uiState.engineState == ChatEngineState.LOADING_MODEL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BrandCyan.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    color = BrandCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "در حال آماده‌سازی مدل Qwen3.5-2B در حافظه گوشی...",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandCyan
                )
            }
        }

        // Messages Area or Persian Starter Prompts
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
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            BrandTurquoise.copy(alpha = 0.22f),
                                            BrandViolet.copy(alpha = 0.22f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = BrandTurquoise,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = "دستیار فارسی آفلاین آماده است",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "تمام گفتگوها فقط روی گوشی شما پردازش می‌شوند و با خروج از این صفحه رم گوشی خودکار آزاد می‌شود.",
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
                                        vm.sendMessage(starter.promptText)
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(messages, key = { _, msg -> msg.id }) { idx, msg ->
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
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("OfflineAI Chat", displayContent))
                            onShowMessage("متن پاسخ کپی شد.")
                        },
                        onShare = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, displayContent)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "اشتراک‌گذاری پاسخ"))
                        },
                        onSpeakToggle = {
                            ttsSpeaker.speak(msg.id, displayContent) { err ->
                                onShowMessage(err)
                            }
                        },
                        onEditUserMessage = {
                            editingMessageText = msg.content
                        },
                        onRegenerate = {
                            ttsSpeaker.stop()
                            vm.regenerateLastResponse()
                        }
                    )
                }

                // Continue button when generation was stopped mid-response or reached token limit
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
                                    tint = BrandCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ادامه پاسخ", color = BrandCyan)
                            }
                        }
                    }
                }
            }
        }

        // Voice dictation status strip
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
                    TextButton(onClick = { vm.stopVoiceInput(commitToField = true) }) {
                        Text("پایان ضبط", color = RecordCrimson)
                    }
                }
            }
        }

        // Bottom Composer Bar (Mic -> Offline TinyASR into field + Text Input + Send/Stop)
        ChatComposerBar(
            inputText = uiState.inputText,
            isGenerating = uiState.engineState == ChatEngineState.GENERATING,
            isVoiceListening = uiState.isVoiceListening,
            isVoiceFinalizing = uiState.isVoiceFinalizing,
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
            onSendClick = {
                ttsSpeaker.stop()
                vm.sendMessage()
            },
            onStopClick = { vm.stopGeneration() }
        )
    }

    // Chat History Bottom Sheet (Search, Jalali date, single & bulk delete)
    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ChatHistorySheetContent(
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
                    vm.deleteAllSessions()
                    onShowMessage("تمام تاریخچه گفتگوها پاک شد.")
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
                TextButton(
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
                TextButton(onClick = { editingMessageText = null }) {
                    Text("انصراف")
                }
            }
        )
    }

    // Mic Permission Denied Dialog
    if (showMicPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showMicPermissionDialog = false },
            title = { Text("دسترسی میکروفون لازم است") },
            text = {
                Text("برای تبدیل صدای شما به متن داخل کادر پیام (با مدل آفلاین TinyASR)، دسترسی میکروفون را از تنظیمات گوشی فعال کنید.")
            },
            confirmButton = {
                TextButton(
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
                TextButton(onClick = { showMicPermissionDialog = false }) {
                    Text("بستن")
                }
            }
        )
    }
}

@Composable
private fun ChatModelSetupGuide(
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
    val downloadedBytes = when (status) {
        is ModelStatus.Downloading -> status.downloadedBytes
        is ModelStatus.Paused -> status.downloadedBytes
        is ModelStatus.Error -> status.downloadedBytes
        else -> 0L
    }
    val totalBytes = AppConfig.QWEN35_2B_BYTES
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
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            BrandTurquoise.copy(alpha = 0.22f),
                                            BrandViolet.copy(alpha = 0.22f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = BrandTurquoise,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "راه‌اندازی چت آفلاین (Qwen3.5-2B)",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "لایسنس Apache 2.0 • کوانتایز Q4_K_M • موتور llama.cpp",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.textMuted
                            )
                        }
                    }

                    Text(
                        text = "برای گفتگوی کاملاً آفلاین روی گوشی، مدل Qwen3.5-2B باید یک‌بار روی حافظه داخلی دانلود شود. پس از دانلود، بدون هیچ اینترنت و سروری پاسخگوی شماست.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InfoPillTile(
                            title = "حجم دانلود",
                            value = PersianFormat.bytes(totalBytes),
                            modifier = Modifier.weight(1f)
                        )
                        InfoPillTile(
                            title = "زمان تقریبی",
                            value = "۳ تا ۱۰ دقیقه",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (isDownloading || isPaused || downloadedBytes > 0L) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                color = BrandCyan,
                                trackColor = extended.surfaceHighlight
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${PersianFormat.bytes(downloadedBytes)} از ${PersianFormat.bytes(totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = PersianFormat.percent(progress),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = BrandCyan
                                )
                            }
                            Text(
                                text = "در صورت قطع شدن اینترنت، دانلود از همین نقطه ادامه می‌یابد.",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.textMuted
                            )
                        }
                    }

                    if (errorMsg != null) {
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError
                        )
                    } else if (!isOnline && !isDownloading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.WifiOff,
                                contentDescription = null,
                                tint = StatusWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "اتصال اینترنت برقرار نیست. برای دانلود اولیه مدل به وای‌فای یا اینترنت متصل شوید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusWarning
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
                                text = if (downloadedBytes > 0L) "ادامه دانلود مدل" else "دانلود مدل چت",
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
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = extended.textMuted
        )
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
                tint = BrandCyan,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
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
                                    BrandCyan.copy(alpha = if (extended.isDark) 0.24f else 0.16f),
                                    BrandViolet.copy(alpha = if (extended.isDark) 0.26f else 0.14f)
                                )
                            )
                        ).border(1.dp, BrandCyan.copy(alpha = 0.38f), bubbleShape)
                    } else {
                        Modifier
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, extended.cardBorder, bubbleShape)
                    }
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (displayContent.isEmpty() && isStreaming) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = BrandCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "در حال تفکر و نگارش...",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textMuted
                        )
                    }
                } else {
                    Text(
                        text = if (isStreaming) "$displayContent ▍" else displayContent,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = outputFontSizeSp.sp,
                            lineHeight = (outputFontSizeSp * 1.65f).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Footer: Persian time + quick actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.textMuted
                    )

                    if (!isStreaming && displayContent.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (isUser && isLastUserMessage && !isBusy) {
                                SmallBubbleIcon(
                                    icon = Icons.Outlined.Edit,
                                    contentDescription = "ویرایش پیام",
                                    tint = BrandCyan,
                                    onClick = onEditUserMessage
                                )
                            }
                            if (!isUser) {
                                SmallBubbleIcon(
                                    icon = if (isSpeaking) Icons.Outlined.StopCircle else Icons.Outlined.VolumeUp,
                                    contentDescription = if (isSpeaking) "توقف خواندن" else "خواندن پاسخ",
                                    tint = if (isSpeaking) RecordCrimson else BrandTurquoise,
                                    onClick = onSpeakToggle
                                )
                                SmallBubbleIcon(
                                    icon = Icons.Outlined.ContentCopy,
                                    contentDescription = "کپی",
                                    tint = extended.textMuted,
                                    onClick = onCopy
                                )
                                SmallBubbleIcon(
                                    icon = Icons.Outlined.Share,
                                    contentDescription = "اشتراک‌گذاری",
                                    tint = extended.textMuted,
                                    onClick = onShare
                                )
                                if (isLastAssistantMessage && !isBusy) {
                                    SmallBubbleIcon(
                                        icon = Icons.Outlined.Refresh,
                                        contentDescription = "تولید دوباره",
                                        tint = BrandViolet,
                                        onClick = onRegenerate
                                    )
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(30.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun ChatComposerBar(
    inputText: String,
    isGenerating: Boolean,
    isVoiceListening: Boolean,
    isVoiceFinalizing: Boolean,
    onInputChange: (String) -> Unit,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit
) {
    val extended = LocalExtendedColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Offline Mic button (TinyASR -> fills inputText without auto-send)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isVoiceListening) RecordCrimson.copy(alpha = 0.2f)
                        else extended.surfaceElevated
                    )
                    .border(
                        1.dp,
                        if (isVoiceListening) RecordCrimson else extended.cardBorder,
                        CircleShape
                    )
                    .clickable(enabled = !isGenerating && !isVoiceFinalizing, onClick = onMicClick),
                contentAlignment = Alignment.Center
            ) {
                if (isVoiceFinalizing) {
                    CircularProgressIndicator(
                        color = BrandCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isVoiceListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                        contentDescription = if (isVoiceListening) "توقف ضبط صدا" else "ورودی صوتی آفلاین",
                        tint = if (isVoiceListening) RecordCrimson else BrandCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
                placeholder = { Text("پیام خود را بنویسید یا با میکروفون بگویید...") },
                maxLines = 4,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BrandCyan,
                    unfocusedBorderColor = extended.cardBorder,
                    focusedContainerColor = extended.surfaceElevated,
                    unfocusedContainerColor = extended.surfaceElevated
                ),
                modifier = Modifier.weight(1f)
            )

            // Send or Stop Button
            if (isGenerating) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(RecordCrimson)
                        .clickable(onClick = onStopClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Stop,
                        contentDescription = "توقف پاسخ",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                val canSend = inputText.isNotBlank() && !isVoiceFinalizing
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) BrandGradientHorizontal
                            else Brush.horizontalGradient(
                                listOf(extended.surfaceHighlight, extended.surfaceHighlight)
                            )
                        )
                        .clickable(enabled = canSend, onClick = onSendClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "ارسال پیام",
                        tint = if (canSend) Color(0xFF04131D) else extended.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatHistorySheetContent(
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
            Text(
                text = "تاریخچه گفتگوها",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (sessions.isNotEmpty()) {
                    IconButton(onClick = { confirmClearAll = true }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "حذف همه",
                            tint = StatusError
                        )
                    }
                }
                TextButton(onClick = onNewChat) {
                    Text("گفتگوی جدید", color = BrandCyan)
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("جستجو در گفتگوها...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = BrandCyan) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (sessions.isEmpty()) {
            Text(
                text = if (searchQuery.isBlank()) "هنوز گفتگویی ذخیره نشده است." else "نتیجه‌ای پیدا نشد.",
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
                    val isSelected = session.id == currentSessionId
                    ModernCard(
                        highlightBorder = isSelected,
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
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = JalaliCalendar.formatDateTime(session.updatedAtMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalExtendedColors.current.textMuted
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSession(session.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "حذف گفتگو",
                                    tint = LocalExtendedColors.current.textMuted,
                                    modifier = Modifier.size(19.dp)
                                )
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
            title = { Text("حذف تمام گفتگوها؟") },
            text = { Text("همه گفتگوهای آفلاین به‌صورت دائمی از گوشی پاک می‌شوند.") },
            confirmButton = {
                TextButton(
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
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}

private fun formatPersianClock(epochMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val raw = String.format(
        Locale.US,
        "%02d:%02d",
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE)
    )
    return PersianFormat.digitsOnly(raw)
}
