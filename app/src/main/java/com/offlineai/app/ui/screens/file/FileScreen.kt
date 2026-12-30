package com.offlineai.app.ui.screens.file

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ButtonDefaults
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.asr.MultiModelFileAsr
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import com.offlineai.app.ui.components.AsrModelsSetupCard
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess

@Composable
fun FileScreen(
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    engine: MultiModelFileAsr,
    historyRepository: HistoryRepository,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenResult: (Long) -> Unit,
    onlineSttClient: com.offlineai.app.engine.asr.OnlineSttClient? = null,
    preferencesRepository: com.offlineai.app.core.storage.PreferencesRepository? = null,
    tokenStore: com.offlineai.app.core.security.SecureTokenStore? = null
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val vm: FileTranscribeViewModel = viewModel(
        factory = FileTranscribeViewModel.Factory(context, engine, historyRepository, onlineSttClient)
    )
    val uiState by vm.uiState.collectAsState()
    val modelStatuses by modelManager.statuses.collectAsState()
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())
    val isAsrReady = modelManager.isAnyAsrReady()
    val prefs by (preferencesRepository?.preferencesFlow
        ?: kotlinx.coroutines.flow.flowOf(com.offlineai.app.core.storage.UserPreferences()))
        .collectAsState(initial = com.offlineai.app.core.storage.UserPreferences())
    val hasOnlineKey by (tokenStore?.hasOnlineSttKeyFlow
        ?: kotlinx.coroutines.flow.MutableStateFlow(false)).collectAsState()

    var useOnlineMode by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showOnlinePrivacyDialog by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.onFileSelected(uri)
        }
    }

    if (showOnlinePrivacyDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showOnlinePrivacyDialog = false },
            title = { Text("ارسال صدا در حالت آنلاین") },
            text = {
                Text("در حالت صوت آنلاین، فایل صوتی یا ویدیویی انتخاب‌شده فقط با کلید API شخصی شما به ارائه‌دهنده انتخابی ارسال می‌شود. در حالت آفلاین هیچ صدایی از گوشی خارج نمی‌شود.")
            },
            confirmButton = {
                androidx.compose.material3.FilledTonalButton(
                    onClick = {
                        showOnlinePrivacyDialog = false
                        useOnlineMode = true
                        scope.launch { preferencesRepository?.setOnlineSttPrivacyAcknowledged(true) }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("متوجه شدم، ادامه") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showOnlinePrivacyDialog = false },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("ماندن روی آفلاین") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "تبدیل فایل صوتی و ویدیو",
            subtitle = if (useOnlineMode) "حالت آنلاین با کلید API شخصی شما" else "تبدیل کاملاً آفلاین روی گوشی با زمان‌بندی",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Offline (default) / Online mode switch
            if (onlineSttClient != null) {
                item {
                    ModernCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { useOnlineMode = false },
                                shape = RoundedCornerShape(12.dp),
                                colors = if (!useOnlineMode) ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) else ButtonDefaults.outlinedButtonColors(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("آفلاین (پیش‌فرض)", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!prefs.onlineSttSettings.privacyAcknowledged) {
                                        showOnlinePrivacyDialog = true
                                    } else {
                                        useOnlineMode = true
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = if (useOnlineMode) ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) else ButtonDefaults.outlinedButtonColors(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (hasOnlineKey) "آنلاین (کلید شما)" else "آنلاین", maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (!useOnlineMode && !isAsrReady) {
                item {
                    AsrModelsSetupCard(
                        statuses = modelStatuses,
                        isOnline = isOnline,
                        onDownloadAll = { modelManager.downloadAllAsrModels() },
                        onPauseAll = {
                            modelManager.pauseDownload(PersianAsrModelModule.id)
                            modelManager.pauseDownload(SileroVadModelModule.id)
                        },
                        onOpenModels = onOpenModels
                    )
                }
            }

            // File Selection Card
            item {
                ModernCard(highlightBorder = uiState.metadata != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (uiState.phase == FileTranscribePhase.INSPECTING) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ShardyMorphLoadingIndicator(size = 22.dp, color = BrandCyan)
                                Text(
                                    text = "در حال بررسی فایل صوتی...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        } else if (uiState.metadata == null) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(BrandCyan.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AudioFile,
                                        contentDescription = null,
                                        tint = BrandCyan,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Text(
                                    text = "فایل صوتی مورد نظر را انتخاب کنید",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "پشتیبانی از MP3، M4A، WAV، OGG، Opus، FLAC و فایل‌های ضبط‌شده گوشی",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                GradientActionButton(
                                    text = "انتخاب فایل صوتی",
                                    icon = Icons.Outlined.FolderOpen,
                                    onClick = { filePicker.launch(arrayOf("audio/*", "video/mp4", "*/*")) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            val meta = uiState.metadata!!
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(BrandTurquoise.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AudioFile,
                                        contentDescription = null,
                                        tint = BrandTurquoise,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = meta.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (meta.durationSeconds > 0f) {
                                            Text(
                                                text = "مدت: ${PersianFormat.durationSeconds(meta.durationSeconds)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (meta.sizeBytes > 0L) {
                                            Text(
                                                text = "حجم: ${PersianFormat.bytes(meta.sizeBytes)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LocalExtendedColors.current.textMuted
                                            )
                                        }
                                    }
                                }
                            }

                            if (uiState.phase == FileTranscribePhase.TRANSCRIBING) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LinearProgressIndicator(
                                        progress = { uiState.progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = LocalExtendedColors.current.surfaceHighlight
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "پردازش‌شده: ${PersianFormat.durationSeconds(uiState.decodedSeconds)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = PersianFormat.percent(uiState.progress),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = BrandCyan
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { vm.cancelTranscription() },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("لغو تبدیل")
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GradientActionButton(
                                        text = if (useOnlineMode) "شروع تبدیل آنلاین"
                                        else if (uiState.phase == FileTranscribePhase.DONE) "تبدیل مجدد"
                                        else "شروع تبدیل",
                                        icon = Icons.Outlined.PlayArrow,
                                        enabled = if (useOnlineMode) true else isAsrReady,
                                        onClick = {
                                            if (useOnlineMode) {
                                                vm.startOnlineTranscription(
                                                    settings = prefs.onlineSttSettings,
                                                    languageHint = modelManager.activeTinyAsrLangCode()
                                                )
                                            } else {
                                                vm.startTranscription()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { filePicker.launch(arrayOf("audio/*", "video/mp4", "*/*")) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.height(52.dp)
                                    ) {
                                        Text("تغییر فایل")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Invalid File / Error Card with 1-tap Offline Fallback preserving selected audio!
            if (uiState.errorMessage != null) {
                item {
                    ModernCard(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = StatusError,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = uiState.errorMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LocalExtendedColors.current.statusErrorText
                                )
                            }
                            if (uiState.offerOfflineFallback && isAsrReady) {
                                androidx.compose.material3.FilledTonalButton(
                                    onClick = {
                                        useOnlineMode = false
                                        vm.startTranscription()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("تبدیل همین فایل به‌صورت آفلاین")
                                }
                            }
                        }
                    }
                }
            }

            // Action Banner when Completed
            if (uiState.phase == FileTranscribePhase.DONE && uiState.savedHistoryId != null) {
                item {
                    ModernCard(highlightBorder = true, contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تبدیل فایل کامل شد",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LocalExtendedColors.current.statusSuccessText
                                )
                                StatusPill(
                                    text = "${PersianFormat.number(uiState.segments.size)} بخش",
                                    containerColor = StatusSuccess.copy(alpha = 0.16f),
                                    contentColor = StatusSuccess
                                )
                            }
                            GradientActionButton(
                                text = "ویرایش، کپی و اشتراک‌گذاری نتیجه",
                                icon = Icons.Outlined.EditNote,
                                onClick = { onOpenResult(uiState.savedHistoryId!!) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Timestamped Sections List
            if (uiState.segments.isNotEmpty()) {
                item {
                    Text(
                        text = "متن بخش‌بندی‌شده با تایم‌استمپ",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(uiState.segments) { segment ->
                    ModernCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = BrandViolet,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = PersianFormat.timestampRange(segment.startSec, segment.endSec),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = BrandViolet
                                )
                            }
                            Text(
                                text = segment.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = outputFontSizeSp.sp,
                                    lineHeight = (outputFontSizeSp * 1.65f).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
