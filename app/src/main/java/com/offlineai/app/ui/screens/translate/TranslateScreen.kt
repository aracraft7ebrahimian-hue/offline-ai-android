package com.offlineai.app.ui.screens.translate

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Translate
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.LiveAsrEvent
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.asr.WordTimestamp
import com.offlineai.app.engine.tts.ShardyTtsController
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.RecordCrimson
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class TranslationLang(val labelFa: String, val nativeName: String) {
    PERSIAN("فارسی", "فارسی"),
    ENGLISH("English", "English"),
    ARABIC("العربية", "العربية")
}

fun detectPersianOrEnglish(text: String): TranslationLang {
    var rtlCount = 0
    var enCount = 0
    var faSpecific = 0
    var arSpecific = 0
    for (ch in text) {
        when {
            ch in "پچژگک" || ch == '\u06CC' -> { rtlCount++; faSpecific++ }
            ch in "ةىئؤإأك" || ch == '\u064A' -> { rtlCount++; arSpecific++ }
            ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' -> rtlCount++
            ch in 'a'..'z' || ch in 'A'..'Z' -> enCount++
        }
    }
    if (enCount > rtlCount) return TranslationLang.ENGLISH
    return if (arSpecific > faSpecific) TranslationLang.ARABIC else TranslationLang.PERSIAN
}

@Composable
fun TranslateScreen(
    modelManager: ModelManager,
    llamaEngine: LlamaEngine,
    tinyAsrEngine: TinyAsrEngine,
    audioRecorder: AudioRecorder,
    ttsSpeaker: ShardyTtsController,
    historyRepository: HistoryRepository,
    initialDraftText: String?,
    onDraftConsumed: () -> Unit,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenOcrForTranslate: () -> Unit,
    onSendToChat: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelStatuses by modelManager.statuses.collectAsState()
    val isChatCoreReady = modelManager.isOfflineChatReady()

    var sourceLang by remember { mutableStateOf(TranslationLang.PERSIAN) }
    var targetLang by remember { mutableStateOf(TranslationLang.ENGLISH) }
    var autoDetect by remember { mutableStateOf(true) }
    var inputText by remember { mutableStateOf("") }
    var outputText by remember { mutableStateOf("") }
    var isTranslating by remember { mutableStateOf(false) }
    var isVoiceListening by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var translateJob by remember { mutableStateOf<Job?>(null) }
    var voiceJob by remember { mutableStateOf<Job?>(null) }
    var voiceSession by remember { mutableStateOf<TinyAsrEngine.LiveAsrSession?>(null) }

    LaunchedEffect(initialDraftText) {
        if (!initialDraftText.isNullOrBlank()) {
            inputText = initialDraftText
            val detected = detectPersianOrEnglish(initialDraftText)
            sourceLang = detected
            targetLang = if (detected == TranslationLang.PERSIAN) TranslationLang.ENGLISH else TranslationLang.PERSIAN
            onDraftConsumed()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            llamaEngine.requestStop()
            translateJob?.cancel()
            voiceJob?.cancel()
            voiceSession?.closeAsync()
            llamaEngine.unloadAsync()
            ttsSpeaker.stop()
        }
    }

    fun toggleVoiceInput() {
        if (isVoiceListening) {
            isVoiceListening = false
            val job = voiceJob
            voiceJob = null
            scope.launch {
                job?.cancel()
                job?.join()
                val s = voiceSession
                voiceSession = null
                if (s != null) {
                    val events = s.finish()
                    val words = events.filterIsInstance<LiveAsrEvent.Commit>().flatMap { it.words }
                    val txt = AsrJsonCodec.wordsToText(words)
                    if (txt.isNotBlank()) {
                        inputText = if (inputText.isBlank()) txt else "$inputText $txt"
                    }
                    s.close()
                }
            }
            return
        }

        if (!modelManager.isPersianAsrReady()) {
            errorMessage = "برای ورودی صوتی، ابتدا موتور تبدیل صدا به متن را از صفحه «مدل‌ها» دانلود کنید."
            return
        }
        isVoiceListening = true
        errorMessage = null
        val collected = ArrayList<WordTimestamp>()
        val prefix = inputText.trim()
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
                                is LiveAsrEvent.Partial -> {
                                    partial = AsrJsonCodec.wordsToText(e.open + e.tail)
                                }
                                is LiveAsrEvent.Eou -> Unit
                            }
                        }
                        val spoken = listOf(AsrJsonCodec.wordsToText(collected), partial)
                            .filter { it.isNotBlank() }.joinToString(" ")
                        if (spoken.isNotBlank()) {
                            inputText = if (prefix.isBlank()) spoken else "$prefix $spoken"
                            if (autoDetect) {
                                sourceLang = TranslationLang.PERSIAN
                                targetLang = TranslationLang.ENGLISH
                            }
                        }
                    }
                )
            } catch (_: CancellationException) {
            } catch (e: Exception) {
                isVoiceListening = false
                errorMessage = e.message ?: "خطا در ضبط صدا."
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) toggleVoiceInput() else onShowMessage("دسترسی میکروفون داده نشد.")
    }

    val extended = LocalExtendedColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "ترجمه آفلاین",
            subtitle = "ترجمه بین فارسی، English و العربية بدون اینترنت",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!isChatCoreReady) {
                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("برای ترجمه آفلاین، هسته چت آفلاین شاردی لازم است", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "پس از یک‌بار دانلود از صفحه مدل‌ها، ترجمه بین فارسی، انگلیسی و عربی بدون اینترنت انجام می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            GradientActionButton(
                                text = "رفتن به صفحه مدل‌ها",
                                onClick = onOpenModels,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // 3-Language Switcher Card (فارسی / English / العربية)
            item {
                ModernCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("زبان مبدأ", style = MaterialTheme.typography.labelSmall, color = extended.textMuted)
                                Text(
                                    text = if (autoDetect) "${sourceLang.nativeName} (خودکار)" else sourceLang.nativeName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(
                                onClick = {
                                    autoDetect = false
                                    val tmp = sourceLang
                                    sourceLang = targetLang
                                    targetLang = tmp
                                    if (outputText.isNotBlank()) {
                                        val prevOut = outputText
                                        outputText = ""
                                        inputText = prevOut
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SwapHoriz,
                                    contentDescription = "جابه‌جایی زبان‌ها",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("زبان مقصد", style = MaterialTheme.typography.labelSmall, color = extended.textMuted)
                                Text(
                                    text = targetLang.nativeName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BrandViolet
                                )
                            }
                        }

                        // Explicit Target Language Selector Chips (native names)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TranslationLang.entries.forEach { lang ->
                                val selected = targetLang == lang
                                OutlinedButton(
                                    onClick = {
                                        targetLang = lang
                                        if (sourceLang == lang) {
                                            sourceLang = TranslationLang.entries.first { it != lang }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = if (selected) androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ) else androidx.compose.material3.ButtonDefaults.outlinedButtonColors(),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(lang.nativeName, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Input Card with Text + Voice + Photo shortcuts
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("متن ورودی", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) toggleVoiceInput()
                                        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (isVoiceListening) RecordCrimson.copy(alpha = 0.2f) else extended.surfaceElevated)
                                ) {
                                    Icon(
                                        imageVector = if (isVoiceListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                                        contentDescription = "ورودی صوتی",
                                        tint = if (isVoiceListening) RecordCrimson else BrandCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onOpenOcrForTranslate,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(extended.surfaceElevated)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = "ورودی از عکس",
                                        tint = BrandViolet,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { txt ->
                                inputText = txt
                                if (autoDetect && txt.isNotBlank()) {
                                    val det = detectPersianOrEnglish(txt)
                                    sourceLang = det
                                    if (targetLang == det) {
                                        targetLang = if (det == TranslationLang.PERSIAN) TranslationLang.ENGLISH else TranslationLang.PERSIAN
                                    }
                                }
                            },
                            placeholder = { Text("متن فارسی، English یا العربية را بنویسید، با صدا بگویید یا از عکس بگیرید...") },
                            minLines = 3,
                            maxLines = 8,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = extended.cardBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isTranslating) {
                            OutlinedButton(
                                onClick = {
                                    llamaEngine.requestStop()
                                    translateJob?.cancel()
                                    isTranslating = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ShardyMorphLoadingIndicator(size = 18.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("توقف ترجمه")
                            }
                        } else {
                            GradientActionButton(
                                text = "ترجمه به ${targetLang.nativeName}",
                                icon = Icons.Outlined.Translate,
                                enabled = isChatCoreReady && inputText.isNotBlank(),
                                onClick = {
                                    errorMessage = null
                                    outputText = ""
                                    isTranslating = true
                                    translateJob = scope.launch {
                                        try {
                                            if (tinyAsrEngine.isLoaded) tinyAsrEngine.unload()
                                            val sysPrompt = when (targetLang) {
                                                TranslationLang.PERSIAN ->
                                                    "تو مترجم حرفه‌ای هستی. متن ورودی را دقیق و روان به فارسی ترجمه کن. فقط ترجمه فارسی را برگردان بدون توضیح اضافه."
                                                TranslationLang.ENGLISH ->
                                                    "You are a professional translator. Translate the input accurately into natural English. Return ONLY the English translation without explanations."
                                                TranslationLang.ARABIC ->
                                                    "أنت مترجم محترف. ترجم النص التالي إلى اللغة العربية الفصحى بدقة وسلاسة. أرجع الترجمة العربية فقط دون أي شرح."
                                            }
                                            val acc = StringBuilder()
                                            val (finalOut, _) = llamaEngine.runSinglePrompt(
                                                systemPrompt = sysPrompt,
                                                userPrompt = inputText.trim(),
                                                maxTokens = 512,
                                                temperature = 0.25f,
                                                onTokenChunk = { piece ->
                                                    acc.append(piece)
                                                    outputText = acc.toString()
                                                }
                                            )
                                            outputText = finalOut
                                            if (finalOut.isNotBlank()) {
                                                historyRepository.saveNew(
                                                    title = "ترجمه: ${inputText.trim().take(28)}",
                                                    text = finalOut,
                                                    sourceType = "TRANSLATION",
                                                    tagLabel = "ترجمه ${sourceLang.labelFa} به ${targetLang.labelFa}",
                                                    summaryText = inputText.trim().take(120)
                                                )
                                            }
                                        } catch (_: CancellationException) {
                                        } catch (e: Exception) {
                                            errorMessage = e.message ?: "خطا در انجام ترجمه آفلاین."
                                        } finally {
                                            isTranslating = false
                                        }
                                    }
                                },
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

            // Output Card
            if (outputText.isNotBlank()) {
                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("ترجمه (${targetLang.labelFa})", style = MaterialTheme.typography.titleMedium)
                                StatusPill("آفلاین", StatusSuccess.copy(alpha = 0.16f), StatusSuccess)
                            }
                            Text(
                                text = outputText,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = outputFontSizeSp.sp,
                                    lineHeight = (outputFontSizeSp * 1.65f).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Shardy Translation", outputText))
                                        onShowMessage("ترجمه کپی شد.")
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
                                            putExtra(Intent.EXTRA_TEXT, outputText)
                                        }
                                        context.startActivity(Intent.createChooser(share, "اشتراک‌گذاری ترجمه"))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("اشتراک")
                                }
                                IconButton(
                                    onClick = {
                                        ttsSpeaker.speak(9901L, outputText, saveToHistory = true, onModelMissing = onOpenModels, onError = onShowMessage)
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "خواندن", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onSendToChat(outputText) }) {
                                    Icon(Icons.Outlined.Forum, contentDescription = "ارسال به چت", tint = BrandViolet)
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
