package com.offlineai.app.ui.screens.note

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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.LiveAsrEvent
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.asr.WordTimestamp
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import com.offlineai.app.ui.components.AsrModelsSetupCard
import com.offlineai.app.ui.components.LiveWaveformVisualizer
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.RecordCrimson
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.offlineai.app.ui.theme.LocalExtendedColors

@Composable
fun SmartNoteScreen(
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    tinyAsrEngine: TinyAsrEngine,
    llamaEngine: LlamaEngine,
    audioRecorder: AudioRecorder,
    historyRepository: HistoryRepository,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onSendToChat: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelStatuses by modelManager.statuses.collectAsState()
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())
    val isAsrReady = modelStatuses[PersianAsrModelModule.id] is ModelStatus.Ready &&
        modelStatuses[SileroVadModelModule.id] is ModelStatus.Ready

    var isRecording by remember { mutableStateOf(false) }
    var isSummarizing by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var amplitudes by remember { mutableStateOf<List<Float>>(emptyList()) }
    var transcriptText by remember { mutableStateOf("") }
    var noteTitle by remember { mutableStateOf("") }
    var noteSummary by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }

    var recJob by remember { mutableStateOf<Job?>(null) }
    var liveSession by remember { mutableStateOf<TinyAsrEngine.LiveAsrSession?>(null) }
    val committedWords = remember { ArrayList<WordTimestamp>() }

    DisposableEffect(Unit) {
        onDispose {
            recJob?.cancel()
            liveSession?.closeAsync()
            llamaEngine.unloadAsync()
        }
    }

    fun startRecording() {
        committedWords.clear()
        transcriptText = ""
        noteTitle = ""
        noteSummary = ""
        elapsedSec = 0f
        amplitudes = emptyList()
        errorMessage = null
        isRecording = true

        var totalSamples = 0L
        recJob = scope.launch {
            try {
                val s = tinyAsrEngine.openLiveSession()
                liveSession = s
                audioRecorder.recordLoop(
                    isPaused = { false },
                    onAmplitude = { amp -> amplitudes = (amplitudes + amp).takeLast(32) },
                    onAudioChunk = { pcm, len ->
                        totalSamples += len
                        elapsedSec = totalSamples.toFloat() / AppConfig.AUDIO_SAMPLE_RATE
                        val events = s.push(pcm, len)
                        var partial = ""
                        for (ev in events) {
                            when (ev) {
                                is LiveAsrEvent.Commit -> committedWords.addAll(ev.words)
                                is LiveAsrEvent.Replace -> {
                                    committedWords.clear()
                                    committedWords.addAll(ev.words)
                                }
                                is LiveAsrEvent.Partial -> partial = AsrJsonCodec.wordsToText(ev.open + ev.tail)
                                is LiveAsrEvent.Eou -> Unit
                            }
                        }
                        transcriptText = listOf(AsrJsonCodec.wordsToText(committedWords), partial)
                            .filter { it.isNotBlank() }.joinToString(" ")
                    }
                )
            } catch (_: CancellationException) {
            } catch (e: Exception) {
                isRecording = false
                errorMessage = e.message ?: "خطا در ضبط یادداشت صوتی."
            }
        }
    }

    fun finishAndSummarize() {
        isRecording = false
        isSummarizing = true
        val job = recJob
        recJob = null

        scope.launch {
            try {
                job?.cancel()
                job?.join()
                val s = liveSession
                liveSession = null
                if (s != null) {
                    val finalEv = s.finish()
                    for (ev in finalEv) {
                        when (ev) {
                            is LiveAsrEvent.Commit -> committedWords.addAll(ev.words)
                            is LiveAsrEvent.Replace -> {
                                committedWords.clear()
                                committedWords.addAll(ev.words)
                            }
                            else -> Unit
                        }
                    }
                    s.close()
                }
                val finalTranscript = AsrJsonCodec.wordsToText(committedWords).ifBlank { transcriptText }.trim()
                transcriptText = finalTranscript
                if (finalTranscript.isBlank()) {
                    errorMessage = "گفتاری در یادداشت شناسایی نشد."
                    return@launch
                }

                // Generate smart Persian title + summary (uses Shardy Offline Chat core if available, else extractive fallback)
                var generatedTitle = finalTranscript.take(36).trimEnd()
                var generatedSummary = finalTranscript.split(Regex("[.!?؟\\n]+")).take(2).joinToString("، ").trim()

                if (modelManager.isOfflineChatReady()) {
                    runCatching {
                        if (tinyAsrEngine.isLoaded) tinyAsrEngine.unload()
                        val (raw, _) = llamaEngine.runSinglePrompt(
                            systemPrompt = "فقط بر اساس متن ورودی و بدون اطلاعات جعلی، در خط اول بنویس «عنوان: ...» (حداکثر ۶ کلمه) و در خط بعد بنویس «خلاصه: ...» (حداکثر ۲ جمله کوتاه فارسی).",
                            userPrompt = finalTranscript,
                            maxTokens = 160,
                            temperature = 0.25f
                        )
                        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        lines.firstOrNull { it.startsWith("عنوان") }?.substringAfter(':')?.trim()
                            ?.takeIf { it.isNotBlank() }?.let { generatedTitle = it }
                        lines.firstOrNull { it.startsWith("خلاصه") }?.substringAfter(':')?.trim()
                            ?.takeIf { it.isNotBlank() }?.let { generatedSummary = it }
                    }
                }

                noteTitle = generatedTitle
                noteSummary = generatedSummary
                val segments = listOfNotNull(AsrJsonCodec.buildSegmentFromWords(committedWords))
                historyRepository.saveNew(
                    title = noteTitle,
                    text = finalTranscript,
                    segmentsJson = AsrJsonCodec.segmentsToJson(segments),
                    sourceType = "NOTE",
                    durationSeconds = elapsedSec,
                    tagLabel = "یادداشت هوشمند",
                    summaryText = noteSummary
                )
                onShowMessage("یادداشت صوتی هوشمند با عنوان و خلاصه ذخیره شد.")
            } catch (e: Exception) {
                errorMessage = e.message ?: "خطا در تکمیل یادداشت هوشمند."
            } finally {
                isSummarizing = false
                llamaEngine.unloadAsync()
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            startRecording()
        } else {
            permissionDenied = true
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "یادداشت صوتی هوشمند",
            subtitle = "ضبط صدا + متن کامل + عنوان و خلاصه خودکار",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!isAsrReady) {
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

            if (permissionDenied) {
                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("دسترسی میکروفون داده نشده است", style = MaterialTheme.typography.titleMedium)
                            Text("برای ضبط یادداشت صوتی آفلاین، اجازه میکروفون را از تنظیمات فعال کنید.", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null)
                                        )
                                    )
                                }
                            ) { Text("رفتن به تنظیمات") }
                        }
                    }
                }
            }

            item {
                ModernCard(highlightBorder = isRecording) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StatusPill(
                            text = when {
                                isRecording -> "در حال ضبط یادداشت • ${PersianFormat.durationSeconds(elapsedSec)}"
                                isSummarizing -> "در حال ساخت عنوان و خلاصه هوشمند..."
                                else -> "آماده ضبط یادداشت صوتی"
                            },
                            containerColor = (if (isRecording) LocalExtendedColors.current.statusErrorText else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
                            contentColor = if (isRecording) LocalExtendedColors.current.statusErrorText else MaterialTheme.colorScheme.primary
                        )

                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isRecording) Brush.linearGradient(listOf(RecordCrimson, BrandViolet))
                                    else Brush.linearGradient(listOf(BrandTurquoise, BrandCyan, BrandViolet))
                                )
                                .clickable(enabled = isAsrReady && !isSummarizing) {
                                    if (isRecording) {
                                        finishAndSummarize()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) startRecording()
                                        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSummarizing) {
                                ShardyMorphLoadingIndicator(size = 30.dp, color = Color.White)
                            } else {
                                Icon(
                                    imageVector = if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                                    contentDescription = if (isRecording) "پایان و خلاصه‌سازی" else "شروع یادداشت",
                                    tint = if (isRecording) Color.White else Color(0xFF04131D),
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        LiveWaveformVisualizer(amplitudes = amplitudes, isActive = isRecording)
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    ModernCard(contentPadding = PaddingValues(14.dp)) {
                        Text(errorMessage ?: "", style = MaterialTheme.typography.bodySmall, color = LocalExtendedColors.current.statusErrorText)
                    }
                }
            }

            if (noteTitle.isNotBlank() || transcriptText.isNotBlank()) {
                item {
                    ModernCard(highlightBorder = noteTitle.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (noteTitle.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(noteTitle, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                    StatusPill("یادداشت هوشمند", StatusSuccess.copy(alpha = 0.16f), StatusSuccess)
                                }
                            }
                            if (noteSummary.isNotBlank()) {
                                Text("خلاصه خودکار:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(noteSummary, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (transcriptText.isNotBlank()) {
                                Text("متن کامل:", style = MaterialTheme.typography.labelLarge, color = BrandViolet)
                                Text(
                                    text = transcriptText,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = outputFontSizeSp.sp,
                                        lineHeight = (outputFontSizeSp * 1.65f).sp
                                    )
                                )
                            }

                            if (!isRecording && !isSummarizing && transcriptText.isNotBlank()) {
                                val fullShare = "$noteTitle\n\nخلاصه:\n$noteSummary\n\nمتن کامل:\n$transcriptText"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Shardy Note", fullShare))
                                            onShowMessage("یادداشت کپی شد.")
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("کپی")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, fullShare)
                                            }
                                            context.startActivity(Intent.createChooser(share, "اشتراک‌گذاری یادداشت"))
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("اشتراک")
                                    }
                                    OutlinedButton(
                                        onClick = { onSendToChat(transcriptText) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Forum, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("چت")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
