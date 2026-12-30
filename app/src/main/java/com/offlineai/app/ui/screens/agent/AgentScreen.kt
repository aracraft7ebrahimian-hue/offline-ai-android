package com.offlineai.app.ui.screens.agent

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.automirrored.outlined.Subject
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.agent.AgentStepItem
import com.offlineai.app.engine.agent.AgentStepStatus
import com.offlineai.app.engine.agent.AgentStepTracker
import com.offlineai.app.engine.agent.OfflineAgentType
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.AudioFileDecoder
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.LiveAsrEvent
import com.offlineai.app.engine.asr.SrtGenerator
import com.offlineai.app.engine.asr.MultiModelFileAsr
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.asr.WordTimestamp
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.screens.translate.TranslationLang
import com.offlineai.app.ui.screens.translate.detectPersianOrEnglish
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.RecordCrimson
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val NO_EXTERNAL_ACTION_GUARD =
    "قانون مهم: تو کاملاً آفلاین روی گوشی کاربر کار می‌کنی و هیچ کاری بیرون از گوشی (مثل ارسال پیام، ثبت تقویم یا تماس) انجام نمی‌دهی؛ فقط متن را تحلیل کن و هیچ اطلاعات جعلی اضافه نکن."

@Composable
fun AgentScreen(
    modelManager: ModelManager,
    llamaEngine: LlamaEngine,
    tinyAsrEngine: TinyAsrEngine,
    fileAsr: MultiModelFileAsr? = null,
    audioRecorder: AudioRecorder,
    historyRepository: HistoryRepository,
    chatRepository: ChatRepository,
    initialAgentTextDraft: String?,
    onDraftConsumed: () -> Unit,
    outputFontSizeSp: Float,
    onOpenModels: () -> Unit,
    onSendToChat: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelStatuses by modelManager.statuses.collectAsState()
    val isChatReady = modelManager.isOfflineChatReady()
    val isAsrReady = modelManager.isAnyAsrReady()

    var selectedAgent by remember { mutableStateOf(OfflineAgentType.NOTE_AGENT) }
    var steps by remember { mutableStateOf(AgentStepTracker.initialSteps(OfflineAgentType.NOTE_AGENT)) }
    var selectedOutputTab by remember { mutableIntStateOf(0) }
    var isRunning by remember { mutableStateOf(false) }
    var wasStopped by remember { mutableStateOf(false) }
    var hasSavedCurrentRun by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Agent inputs
    var textInput by remember { mutableStateOf("") }
    var noteVoiceText by remember { mutableStateOf("") }
    var isRecordingNote by remember { mutableStateOf(false) }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }

    var runJob by remember { mutableStateOf<Job?>(null) }
    var voiceJob by remember { mutableStateOf<Job?>(null) }
    var voiceSession by remember { mutableStateOf<TinyAsrEngine.LiveAsrSession?>(null) }

    LaunchedEffect(initialAgentTextDraft) {
        if (!initialAgentTextDraft.isNullOrBlank()) {
            selectedAgent = OfflineAgentType.TEXT_AGENT
            steps = AgentStepTracker.initialSteps(OfflineAgentType.TEXT_AGENT)
            textInput = initialAgentTextDraft
            onDraftConsumed()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            llamaEngine.requestStop()
            runJob?.cancel()
            voiceJob?.cancel()
            voiceSession?.closeAsync()
            llamaEngine.unloadAsync()
        }
    }

    fun selectAgent(type: OfflineAgentType) {
        if (isRunning) return
        selectedAgent = type
        steps = AgentStepTracker.initialSteps(type)
        selectedOutputTab = 0
        wasStopped = false
        hasSavedCurrentRun = false
        errorMessage = null
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedFileUri = uri
            scope.launch {
                val meta = runCatching { AudioFileDecoder.inspectMetadata(context, uri) }.getOrNull()
                selectedFileName = meta?.displayName ?: "فایل انتخاب‌شده"
            }
        }
    }

    fun toggleNoteVoice() {
        if (isRecordingNote) {
            isRecordingNote = false
            val job = voiceJob
            voiceJob = null
            scope.launch {
                job?.cancel()
                job?.join()
                val s = voiceSession
                voiceSession = null
                if (s != null) {
                    val ev = s.finish()
                    val committed = ev.filterIsInstance<LiveAsrEvent.Commit>().flatMap { it.words }
                    val txt = AsrJsonCodec.wordsToText(committed)
                    if (txt.isNotBlank()) noteVoiceText = if (noteVoiceText.isBlank()) txt else "$noteVoiceText $txt"
                    s.close()
                }
            }
            return
        }
        if (!isAsrReady) {
            errorMessage = "برای ضبط صدای ایجنت یادداشت، ابتدا بسته تبدیل صدا به متن را از صفحه «مدل‌ها» دانلود کنید."
            return
        }
        isRecordingNote = true
        errorMessage = null
        val collected = ArrayList<WordTimestamp>()
        voiceJob = scope.launch {
            try {
                val s = tinyAsrEngine.openLiveSession()
                voiceSession = s
                audioRecorder.recordLoop(
                    isPaused = { false },
                    onAmplitude = {},
                    onAudioChunk = { pcm, len ->
                        val evs = s.push(pcm, len)
                        var partial = ""
                        for (e in evs) {
                            when (e) {
                                is LiveAsrEvent.Commit -> collected.addAll(e.words)
                                is LiveAsrEvent.Replace -> {
                                    collected.clear()
                                    collected.addAll(e.words)
                                }
                                is LiveAsrEvent.Partial -> partial = AsrJsonCodec.wordsToText(e.open + e.tail)
                                is LiveAsrEvent.Eou -> Unit
                            }
                        }
                        val full = listOf(AsrJsonCodec.wordsToText(collected), partial)
                            .filter { it.isNotBlank() }.joinToString(" ")
                        if (full.isNotBlank()) noteVoiceText = full
                    }
                )
            } catch (_: CancellationException) {
            } catch (e: Exception) {
                isRecordingNote = false
                errorMessage = e.message ?: "خطا در ضبط صدا."
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) toggleNoteVoice() else onShowMessage("دسترسی میکروفون داده نشد.")
    }

    fun saveReportToHistory(partial: Boolean) {
        val combined = AgentStepTracker.buildCombinedReport(selectedAgent, steps, wasStopped = partial)
        if (combined.isBlank()) return
        scope.launch {
            historyRepository.saveNew(
                title = "${selectedAgent.titleFa} • ${JalaliCalendar.formatDateOnly(System.currentTimeMillis())}",
                text = combined,
                sourceType = selectedAgent.sourceTypeKey,
                tagLabel = selectedAgent.titleFa,
                summaryText = steps.firstOrNull { it.output.isNotBlank() }?.output?.take(150).orEmpty()
            )
            hasSavedCurrentRun = true
            onShowMessage(
                if (partial) "نتیجه ناقص ${selectedAgent.titleFa} در تاریخچه ذخیره شد."
                else "نتیجه ${selectedAgent.titleFa} در تاریخچه ذخیره شد."
            )
        }
    }

    fun runSelectedAgent() {
        if (isRunning) return
        if (!isChatReady) {
            errorMessage = "برای اجرای ایجنت‌های آفلاین، هسته چت آفلاین شاردی را از صفحه «مدل‌ها» دانلود کنید."
            return
        }

        errorMessage = null
        wasStopped = false
        hasSavedCurrentRun = false
        steps = AgentStepTracker.initialSteps(selectedAgent)
        selectedOutputTab = 0
        isRunning = true

        var currentStepIdx = 0
        var partialBuf = StringBuilder()

        runJob = scope.launch {
            try {
                if (tinyAsrEngine.isLoaded) tinyAsrEngine.unload()

                when (selectedAgent) {
                    OfflineAgentType.NOTE_AGENT -> {
                        val rawNote = noteVoiceText.trim()
                        if (rawNote.isEmpty()) {
                            errorMessage = "ابتدا یادداشت صوتی را ضبط کنید یا متن یادداشت را وارد نمایید."
                            return@launch
                        }
                        currentStepIdx = 0
                        steps = AgentStepTracker.markRunning(steps, 0)
                        steps = AgentStepTracker.markDone(steps, 0, rawNote)

                        currentStepIdx = 1
                        steps = AgentStepTracker.markRunning(steps, 1)
                        partialBuf = StringBuilder()
                        val (summary, _) = llamaEngine.runSinglePrompt(
                            systemPrompt = "$NO_EXTERNAL_ACTION_GUARD خلاصه کوتاه و دقیق این یادداشت را در ۲ تا ۳ جمله فارسی بنویس.",
                            userPrompt = rawNote,
                            maxTokens = 220,
                            onTokenChunk = { partialBuf.append(it) }
                        )
                        steps = AgentStepTracker.markDone(steps, 1, summary)

                        currentStepIdx = 2
                        steps = AgentStepTracker.markRunning(steps, 2)
                        partialBuf = StringBuilder()
                        val (tasks, _) = llamaEngine.runSinglePrompt(
                            systemPrompt = "$NO_EXTERNAL_ACTION_GUARD کارهای لازم ذکرشده در یادداشت را به‌صورت چک‌لیست با «- [ ] » در هر خط استخراج کن. اگر کاری ذکر نشده بنویس: «کار مشخصی ذکر نشده است.»",
                            userPrompt = rawNote,
                            maxTokens = 240,
                            onTokenChunk = { partialBuf.append(it) }
                        )
                        steps = AgentStepTracker.markDone(steps, 2, tasks)

                        currentStepIdx = 3
                        steps = AgentStepTracker.markRunning(steps, 3)
                        partialBuf = StringBuilder()
                        val (times, _) = llamaEngine.runSinglePrompt(
                            systemPrompt = "$NO_EXTERNAL_ACTION_GUARD تمام زمان‌ها، ساعت‌ها، روزها و تاریخ‌های گفته‌شده در متن را فهرست کن. اگر زمانی گفته نشده بنویس: «زمان یا تاریخی ذکر نشده است.»",
                            userPrompt = rawNote,
                            maxTokens = 180,
                            onTokenChunk = { partialBuf.append(it) }
                        )
                        steps = AgentStepTracker.markDone(steps, 3, times)
                    }

                    OfflineAgentType.TEXT_AGENT -> {
                        val src = textInput.trim()
                        if (src.isEmpty()) {
                            errorMessage = "ابتدا متن مورد نظر را وارد کنید."
                            return@launch
                        }
                        val detected = detectPersianOrEnglish(src)
                        val trPrompt = if (detected == TranslationLang.PERSIAN) {
                            "$NO_EXTERNAL_ACTION_GUARD Translate the following Persian text into natural English only."
                        } else {
                            "$NO_EXTERNAL_ACTION_GUARD این متن انگلیسی را به فارسی روان و دقیق ترجمه کن. فقط ترجمه را بنویس."
                        }
                        currentStepIdx = 0
                        steps = AgentStepTracker.markRunning(steps, 0)
                        partialBuf = StringBuilder()
                        val (translated, _) = llamaEngine.runSinglePrompt(trPrompt, src, maxTokens = 360) {
                            partialBuf.append(it)
                        }
                        steps = AgentStepTracker.markDone(steps, 0, translated)

                        currentStepIdx = 1
                        steps = AgentStepTracker.markRunning(steps, 1)
                        partialBuf = StringBuilder()
                        val (summary, _) = llamaEngine.runSinglePrompt(
                            "$NO_EXTERNAL_ACTION_GUARD خلاصه کوتاه و دقیق متن ورودی را به فارسی در چند نکته بنویس.",
                            src,
                            maxTokens = 260
                        ) { partialBuf.append(it) }
                        steps = AgentStepTracker.markDone(steps, 1, summary)

                        currentStepIdx = 2
                        steps = AgentStepTracker.markRunning(steps, 2)
                        partialBuf = StringBuilder()
                        val (polished, _) = llamaEngine.runSinglePrompt(
                            "$NO_EXTERNAL_ACTION_GUARD متن را از نظر نگارشی و املایی بدون تغییر معنی اصلاح و روان کن و فقط متن اصلاح‌شده را برگردان.",
                            src,
                            maxTokens = 380
                        ) { partialBuf.append(it) }
                        steps = AgentStepTracker.markDone(steps, 2, polished)
                    }

                    OfflineAgentType.FILE_AGENT -> {
                        val uri = selectedFileUri
                        if (uri == null) {
                            errorMessage = "ابتدا یک فایل صوتی یا ویدیویی انتخاب کنید."
                            return@launch
                        }
                        if (!isAsrReady) {
                            errorMessage = "برای تبدیل فایل در ایجنت فایل، بسته تبدیل صدا به متن را از صفحه «مدل‌ها» دانلود کنید."
                            return@launch
                        }
                        currentStepIdx = 0
                        steps = AgentStepTracker.markRunning(steps, 0)
                        val meta = AudioFileDecoder.inspectMetadata(context, uri)
                        val (segments, _) = if (fileAsr != null) {
                            fileAsr.transcribeAudioFile(
                                uri = uri,
                                knownDurationSec = meta.durationSeconds,
                                onProgress = { _, _ -> },
                                onSegment = {}
                            )
                        } else {
                            tinyAsrEngine.transcribeAudioFile(
                                uri = uri,
                                knownDurationSec = meta.durationSeconds,
                                onProgress = { _, _ -> },
                                onSegment = {}
                            )
                        }
                        val fullText = segments.joinToString("\n") { it.text }.trim()
                        if (fullText.isBlank()) {
                            errorMessage = "گفتاری در فایل انتخاب‌شده تشخیص داده نشد."
                            return@launch
                        }
                        steps = AgentStepTracker.markDone(steps, 0, fullText)

                        currentStepIdx = 1
                        steps = AgentStepTracker.markRunning(steps, 1)
                        val srt = SrtGenerator.generateSrt(segments)
                        steps = AgentStepTracker.markDone(steps, 1, srt)

                        currentStepIdx = 2
                        steps = AgentStepTracker.markRunning(steps, 2)
                        if (tinyAsrEngine.isLoaded) tinyAsrEngine.unload()
                        partialBuf = StringBuilder()
                        val (summary, _) = llamaEngine.runSinglePrompt(
                            "$NO_EXTERNAL_ACTION_GUARD نکات اصلی و خلاصه این متن را به فارسی روشن و کوتاه بنویس.",
                            fullText,
                            maxTokens = 300
                        ) { partialBuf.append(it) }
                        steps = AgentStepTracker.markDone(steps, 2, summary)
                    }

                    OfflineAgentType.DAILY_AGENT -> {
                        currentStepIdx = 0
                        steps = AgentStepTracker.markRunning(steps, 0)
                        val now = System.currentTimeMillis()
                        val todayRecords = historyRepository.getAllOnce()
                            .filter { JalaliCalendar.isSameLocalDay(it.createdAtMillis, now) }
                        val todayChats = chatRepository.getAllSessionsOnce()
                            .filter { JalaliCalendar.isSameLocalDay(it.updatedAtMillis, now) }

                        val digestBuilder = StringBuilder()
                        for (rec in todayRecords) {
                            digestBuilder.append("- [").append(rec.tagLabel.ifBlank { rec.sourceType }).append("] ")
                            digestBuilder.append(rec.title).append(": ")
                            digestBuilder.append(rec.summaryText.ifBlank { rec.text }.take(240)).append('\n')
                        }
                        for (chat in todayChats) {
                            val msgs = chatRepository.getMessagesOnce(chat.id)
                            val preview = msgs.take(4).joinToString(" | ") { it.content.take(80) }
                            digestBuilder.append("- [گفتگو] ").append(chat.title).append(": ").append(preview).append('\n')
                        }
                        val todayCorpus = digestBuilder.toString().trim()
                        if (todayCorpus.isEmpty()) {
                            steps = AgentStepTracker.markDone(steps, 0, "امروز هنوز موردی در تاریخچه ثبت نشده است.")
                            errorMessage = "برای اجرای ایجنت روزانه، حداقل یک صدا، یادداشت، عکس یا گفتگو در تاریخچه امروز لازم است."
                            return@launch
                        }
                        steps = AgentStepTracker.markDone(steps, 0, todayCorpus)

                        currentStepIdx = 1
                        steps = AgentStepTracker.markRunning(steps, 1)
                        partialBuf = StringBuilder()
                        val (daySummary, _) = llamaEngine.runSinglePrompt(
                            "$NO_EXTERNAL_ACTION_GUARD بر اساس فعالیت‌های امروز کاربر در زیر، یک خلاصه منظم و کوتاه از روز بنویس.",
                            todayCorpus,
                            maxTokens = 260
                        ) { partialBuf.append(it) }
                        steps = AgentStepTracker.markDone(steps, 1, daySummary)

                        currentStepIdx = 2
                        steps = AgentStepTracker.markRunning(steps, 2)
                        partialBuf = StringBuilder()
                        val (doneVsOpen, _) = llamaEngine.runSinglePrompt(
                            "$NO_EXTERNAL_ACTION_GUARD بر اساس گزارش امروز، در دو بخش جداگانه بنویس:\n«کارهای انجام‌شده:»\n«کارهای باز و باقی‌مانده:»\nهیچ کار تخیلی اضافه نکن.",
                            todayCorpus,
                            maxTokens = 260
                        ) { partialBuf.append(it) }
                        steps = AgentStepTracker.markDone(steps, 2, doneVsOpen)
                    }
                }

                // Auto-save completed agent output
                saveReportToHistory(partial = false)
            } catch (_: CancellationException) {
                wasStopped = true
                steps = AgentStepTracker.markStoppedFrom(steps, currentStepIdx, partialBuf.toString())
            } catch (e: Exception) {
                errorMessage = e.message ?: "خطا در اجرای ${selectedAgent.titleFa}."
            } finally {
                isRunning = false
                llamaEngine.unloadAsync()
            }
        }
    }

    val extended = LocalExtendedColors.current
    val completedStepsWithOutput = steps.filter { it.output.isNotBlank() }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "ایجنت آفلاین شاردی",
            subtitle = "اجرای مرحله‌به‌مرحله و شفاف روی خود گوشی بدون اینترنت"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 4 Agent Selector Cards (2x2 Grid)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        AgentSelectorTile(
                            type = OfflineAgentType.NOTE_AGENT,
                            icon = Icons.Outlined.Mic,
                            selected = selectedAgent == OfflineAgentType.NOTE_AGENT,
                            onClick = { selectAgent(OfflineAgentType.NOTE_AGENT) },
                            modifier = Modifier.weight(1f)
                        )
                        AgentSelectorTile(
                            type = OfflineAgentType.TEXT_AGENT,
                            icon = Icons.AutoMirrored.Outlined.Subject,
                            selected = selectedAgent == OfflineAgentType.TEXT_AGENT,
                            onClick = { selectAgent(OfflineAgentType.TEXT_AGENT) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        AgentSelectorTile(
                            type = OfflineAgentType.FILE_AGENT,
                            icon = Icons.Outlined.AudioFile,
                            selected = selectedAgent == OfflineAgentType.FILE_AGENT,
                            onClick = { selectAgent(OfflineAgentType.FILE_AGENT) },
                            modifier = Modifier.weight(1f)
                        )
                        AgentSelectorTile(
                            type = OfflineAgentType.DAILY_AGENT,
                            icon = Icons.Outlined.CalendarToday,
                            selected = selectedAgent == OfflineAgentType.DAILY_AGENT,
                            onClick = { selectAgent(OfflineAgentType.DAILY_AGENT) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!isChatReady) {
                item {
                    ModernCard(highlightBorder = true, contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("برای اجرای ایجنت‌ها، هسته آفلاین شاردی لازم است", style = MaterialTheme.typography.titleSmall)
                            GradientActionButton("رفتن به صفحه مدل‌ها", onClick = onOpenModels, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Active Agent Input Card
            item {
                ModernCard(highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(selectedAgent.titleFa, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = selectedAgent.subtitleFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        when (selectedAgent) {
                            OfflineAgentType.NOTE_AGENT -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) toggleNoteVoice()
                                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = if (isRecordingNote) Icons.Outlined.Stop else Icons.Outlined.Mic,
                                            contentDescription = null,
                                            tint = if (isRecordingNote) RecordCrimson else BrandCyan
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isRecordingNote) "توقف ضبط یادداشت" else "ضبط صدای یادداشت (آفلاین)")
                                    }
                                }
                                OutlinedTextField(
                                    value = noteVoiceText,
                                    onValueChange = { noteVoiceText = it },
                                    label = { Text("متن یادداشت صوتی (قابل ویرایش)") },
                                    minLines = 3,
                                    maxLines = 6,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            OfflineAgentType.TEXT_AGENT -> {
                                OutlinedTextField(
                                    value = textInput,
                                    onValueChange = { textInput = it },
                                    label = { Text("متن فارسی یا انگلیسی ورودی") },
                                    minLines = 3,
                                    maxLines = 7,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            OfflineAgentType.FILE_AGENT -> {
                                OutlinedButton(
                                    onClick = { filePicker.launch(arrayOf("audio/*", "video/*")) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.AudioFile, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(selectedFileName ?: "انتخاب فایل صوتی یا ویدیویی")
                                }
                            }

                            OfflineAgentType.DAILY_AGENT -> {
                                Text(
                                    text = "این ایجنت تمام صداها، یادداشت‌ها، متن‌های عکس و گفتگوهای ثبت‌شده امروز (${JalaliCalendar.formatDateOnly(System.currentTimeMillis())}) را به‌صورت کاملاً محلی تحلیل می‌کند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (isRunning) {
                            OutlinedButton(
                                onClick = {
                                    llamaEngine.requestStop()
                                    runJob?.cancel()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Stop, contentDescription = null, tint = RecordCrimson)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("توقف ایجنت", color = RecordCrimson)
                            }
                        } else {
                            GradientActionButton(
                                text = "اجرای ${selectedAgent.titleFa}",
                                icon = Icons.Outlined.PlayArrow,
                                enabled = isChatReady && !isRecordingNote,
                                onClick = { runSelectedAgent() },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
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

            // Transparent Step-by-Step Progress Card
            item {
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("مراحل اجرای شفاف", style = MaterialTheme.typography.titleMedium)
                        steps.forEach { step ->
                            AgentStepRow(step)
                        }
                        if (wasStopped && completedStepsWithOutput.isNotEmpty() && !hasSavedCurrentRun) {
                            OutlinedButton(
                                onClick = { saveReportToHistory(partial = true) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ذخیره نتیجه ناقص در تاریخچه")
                            }
                        }
                    }
                }
            }

            // Tabbed Outputs View
            if (completedStepsWithOutput.isNotEmpty()) {
                item {
                    val safeIdx = selectedOutputTab.coerceIn(0, completedStepsWithOutput.lastIndex)
                    val activeStep = completedStepsWithOutput[safeIdx]

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(extended.surfaceElevated)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            completedStepsWithOutput.forEachIndexed { idx, stepItem ->
                                val selected = idx == safeIdx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                                        .clickable { selectedOutputTab = idx }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stepItem.titleFa.substringBefore('(').trim().take(16),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.primary else extended.textMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        ModernCard(highlightBorder = true) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(activeStep.titleFa, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = activeStep.output,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = outputFontSizeSp.sp,
                                        lineHeight = (outputFontSizeSp * 1.65f).sp
                                    )
                                )

                                val fullCombined = AgentStepTracker.buildCombinedReport(selectedAgent, steps, wasStopped)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText(selectedAgent.titleFa, fullCombined))
                                            onShowMessage("خروجی ایجنت کپی شد.")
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
                                                putExtra(Intent.EXTRA_TEXT, fullCombined)
                                            }
                                            context.startActivity(Intent.createChooser(share, "اشتراک‌گذاری نتیجه ایجنت"))
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("اشتراک")
                                    }
                                    OutlinedButton(
                                        onClick = { onSendToChat(fullCombined) },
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

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun AgentSelectorTile(
    type: OfflineAgentType,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else extended.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else extended.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else extended.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = type.titleFa,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AgentStepRow(step: AgentStepItem) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            when (step.status) {
                AgentStepStatus.RUNNING -> ShardyMorphLoadingIndicator(
                    size = 18.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                AgentStepStatus.DONE -> Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = StatusSuccess,
                    modifier = Modifier.size(18.dp)
                )
                AgentStepStatus.STOPPED -> Icon(
                    Icons.Outlined.PauseCircleOutline,
                    contentDescription = null,
                    tint = StatusWarning,
                    modifier = Modifier.size(18.dp)
                )
                else -> Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = LocalExtendedColors.current.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = step.titleFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        StatusPill(
            text = step.status.labelFa,
            containerColor = when (step.status) {
                AgentStepStatus.DONE -> StatusSuccess.copy(alpha = 0.16f)
                AgentStepStatus.RUNNING -> BrandTurquoise.copy(alpha = 0.18f)
                AgentStepStatus.STOPPED -> StatusWarning.copy(alpha = 0.16f)
                else -> LocalExtendedColors.current.surfaceElevated
            },
            contentColor = when (step.status) {
                AgentStepStatus.DONE -> StatusSuccess
                AgentStepStatus.RUNNING -> BrandCyan
                AgentStepStatus.STOPPED -> StatusWarning
                else -> LocalExtendedColors.current.textMuted
            }
        )
    }
}
