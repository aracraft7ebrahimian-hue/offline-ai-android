package com.offlineai.app.ui.screens.tts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.engine.chat.TtsPlaybackState
import com.offlineai.app.engine.tts.ShardyTtsController
import com.offlineai.app.engine.tts.ShardyWavWriter
import com.offlineai.app.engine.tts.TtsHistoryEntry
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.PersianTtsModelModule
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.ShardyTextButton
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val SAMPLE_PROMPTS = listOf(
    "سلام! این یک نمونه واقعی از صدای شاردی است که کاملاً آفلاین روی گوشی شما اجرا می‌شود.",
    "جلسه تیم محصول روز ۱۴۰۵/۱۰/۰۹ ساعت ۱۴:۳۰ با پیشرفت ۷۵٪ و امتیاز ۴٫۸ برگزار می‌شود.",
    "اپ Shardy متن‌های فارسی همراه با کلمات انگلیسی مثل Android و API را روان و طبیعی می‌خواند."
)

@Composable
fun TtsScreen(
    ttsSpeaker: ShardyTtsController,
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    preferencesRepository: PreferencesRepository,
    initialText: String?,
    autoPlayPending: Boolean = false,
    onTextConsumed: () -> Unit,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = LocalExtendedColors.current

    val prefs by preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences())
    val modelStatuses by modelManager.statuses.collectAsState()
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())
    val playbackState by ttsSpeaker.playbackState.collectAsState()
    val isSynthesizing by ttsSpeaker.isSynthesizing.collectAsState()
    val progress by ttsSpeaker.progressFraction.collectAsState()
    val statusLabel by ttsSpeaker.statusLabel.collectAsState()
    val speakingId by ttsSpeaker.speakingMessageId.collectAsState()
    val lastWavFile by ttsSpeaker.lastWavFile.collectAsState()
    val lastSpokenText by ttsSpeaker.lastSpokenText.collectAsState()
    val history by ttsSpeaker.historyRepository.entries.collectAsState()

    val activeTtsLang = prefs.activeTtsLanguage
    val activeTtsModuleId = when (activeTtsLang) {
        com.offlineai.app.core.storage.ShardyUiLanguage.FA -> PersianTtsModelModule.id
        com.offlineai.app.core.storage.ShardyUiLanguage.EN -> com.offlineai.app.model.modules.EnglishTtsModelModule.id
        com.offlineai.app.core.storage.ShardyUiLanguage.AR -> com.offlineai.app.model.modules.ArabicTtsModelModule.id
    }
    val ttsStatus = modelStatuses[activeTtsModuleId] ?: ModelStatus.NotDownloaded
    val isModelReady = ttsStatus is ModelStatus.Ready || modelManager.isTtsReadyFor(activeTtsLang)

    var inputText by remember { mutableStateOf("") }
    var isExporting by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialText, autoPlayPending) {
        if (!initialText.isNullOrBlank()) {
            inputText = initialText
            onTextConsumed()
            if (autoPlayPending) {
                ttsSpeaker.speak(
                    messageId = 7777L,
                    text = initialText,
                    rate = prefs.ttsSpeed,
                    saveToHistory = true,
                    language = activeTtsLang,
                    onModelMissing = {
                        onShowMessage("برای خواندن متن، ابتدا بسته صدای «${activeTtsLang.nativeName}» را از صفحه مدل‌ها دانلود کنید.")
                    },
                    onError = onShowMessage
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Stop only if we were playing the TTS screen utterance
            if (ttsSpeaker.speakingMessageId.value == 7777L || (ttsSpeaker.speakingMessageId.value ?: 0L) >= 100_000L) {
                ttsSpeaker.stop()
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("پاک کردن تاریخچه صدا") },
            text = { Text("همه متن‌ها و فایل‌های صوتی ذخیره‌شده در تاریخچه «صدای شاردی» حذف شوند؟") },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        ttsSpeaker.stop()
                        ttsSpeaker.historyRepository.clearAll()
                        onShowMessage("تاریخچه صدای شاردی پاک شد.")
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.statusErrorText)
                ) {
                    Text("حذف همه", color = extended.statusErrorText)
                }
            },
            dismissButton = {
                ShardyTextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "صدای شاردی",
            subtitle = "تبدیل متن به گفتار آفلاین (فارسی، English، العربية)",
            onBack = onBack,
            actions = {
                StatusPill(
                    text = if (isModelReady) "آماده" else "دانلود",
                    containerColor = (if (isModelReady) extended.statusSuccessText else extended.statusWarningText).copy(alpha = 0.14f),
                    contentColor = if (isModelReady) extended.statusSuccessText else extended.statusWarningText
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 3-Language Voice Selector (فارسی / English / العربية)
            item {
                ModernCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.offlineai.app.core.storage.ShardyUiLanguage.entries.forEach { lang ->
                            val selected = activeTtsLang == lang
                            OutlinedButton(
                                onClick = {
                                    scope.launch { preferencesRepository.setActiveTtsLanguage(lang) }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = if (selected) ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) else ButtonDefaults.outlinedButtonColors(),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(lang.nativeName, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (!isModelReady) {
                item {
                    ShardyVoiceDownloadGuideCard(
                        status = ttsStatus,
                        isOnline = isOnline,
                        onDownload = { modelManager.startDownload(activeTtsModuleId) },
                        onPause = { modelManager.pauseDownload(activeTtsModuleId) },
                        onOpenModels = onOpenModels
                    )
                }
            }

            // Main composer card
            item {
                ModernCard(highlightBorder = playbackState == TtsPlaybackState.PLAYING) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            label = { Text("متن برای خواندن (${activeTtsLang.nativeName})") },
                            placeholder = { Text("متن مورد نظر را بنویسید یا از کلیپ‌بورد بچسبانید...") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = outputFontSizeSp.coerceAtLeast(15f).sp,
                                lineHeight = (outputFontSizeSp.coerceAtLeast(15f) * 1.6f).sp
                            ),
                            minLines = 4,
                            maxLines = 12,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Character counter + Paste + Clear row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${PersianFormat.number(inputText.length)} نویسه",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val pasted = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                        if (pasted.isNotBlank()) {
                                            inputText = pasted
                                            onShowMessage("متن از کلیپ‌بورد چسبانده شد.")
                                        } else {
                                            onShowMessage("کلیپ‌بورد خالی است.")
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("چسباندن", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        inputText = ""
                                        if (speakingId == 7777L) ttsSpeaker.stop()
                                    },
                                    enabled = inputText.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Outlined.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("پاک کردن", maxLines = 1)
                                }
                            }
                        }

                        // Speed Control (0.5x to 2.0x, proper RTL direction)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Outlined.Speed,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("سرعت خواندن", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                }
                                StatusPill(
                                    text = "${PersianFormat.toPersianDigits(String.format(Locale.US, "%.1f", prefs.ttsSpeed))}×",
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = prefs.ttsSpeed,
                                onValueChange = { rate ->
                                    ttsSpeaker.setSpeechRate(rate)
                                    scope.launch { preferencesRepository.setTtsSpeed(rate) }
                                },
                                valueRange = 0.5f..2.0f,
                                steps = 14
                            )
                        }

                        // Streaming progress / synthesizing indicator
                        if (playbackState != TtsPlaybackState.IDLE || isSynthesizing) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isSynthesizing) {
                                        ShardyMorphLoadingIndicator(size = 20.dp, color = MaterialTheme.colorScheme.primary)
                                    } else {
                                        Icon(
                                            Icons.Outlined.GraphicEq,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = statusLabel.ifBlank { "در حال پخش..." },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = extended.surfaceHighlight,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }

                        // Primary Playback Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (playbackState) {
                                TtsPlaybackState.IDLE -> {
                                    GradientActionButton(
                                        text = if (isModelReady) "پخش صدا" else "دانلود و پخش صدا",
                                        icon = Icons.Outlined.PlayArrow,
                                        enabled = inputText.isNotBlank() && !isExporting,
                                        onClick = {
                                            if (!isModelReady) {
                                                onShowMessage("«صدای شاردی» دانلود نشده است. از بخش بالا یا صفحه مدل‌ها دانلود کنید.")
                                                onOpenModels()
                                            } else {
                                                ttsSpeaker.speak(
                                                    messageId = 7777L,
                                                    text = inputText,
                                                    rate = prefs.ttsSpeed,
                                                    saveToHistory = true,
                                                    language = activeTtsLang,
                                                    onModelMissing = onOpenModels,
                                                    onError = onShowMessage
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                TtsPlaybackState.PLAYING -> {
                                    OutlinedButton(
                                        onClick = { ttsSpeaker.pause() },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                    ) {
                                        Icon(Icons.Outlined.Pause, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("توقف موقت", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { ttsSpeaker.stop() },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, extended.statusErrorText.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                    ) {
                                        Icon(Icons.Outlined.Stop, contentDescription = null, tint = extended.statusErrorText)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("پایان", color = extended.statusErrorText, maxLines = 1)
                                    }
                                }
                                TtsPlaybackState.PAUSED -> {
                                    GradientActionButton(
                                        text = "ادامه خواندن",
                                        icon = Icons.Outlined.PlayArrow,
                                        onClick = { ttsSpeaker.resume() },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { ttsSpeaker.stop() },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, extended.statusErrorText.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                    ) {
                                        Icon(Icons.Outlined.Stop, contentDescription = null, tint = extended.statusErrorText)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("توقف", color = extended.statusErrorText, maxLines = 1)
                                    }
                                }
                            }
                        }

                        // Export & Share WAV row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!isModelReady) {
                                        onShowMessage("برای ذخیره فایل صوتی، ابتدا «صدای شاردی» را دانلود کنید.")
                                        onOpenModels()
                                        return@OutlinedButton
                                    }
                                    val textToSave = inputText.trim()
                                    if (textToSave.isEmpty()) {
                                        onShowMessage("ابتدا متنی برای ذخیره وارد کنید.")
                                        return@OutlinedButton
                                    }
                                    scope.launch {
                                        isExporting = true
                                        try {
                                            val reusable = lastWavFile?.takeIf {
                                                it.exists() && lastSpokenText.trim() == textToSave
                                            }
                                            val wav = reusable ?: ttsSpeaker.synthesizeToWavFile(textToSave, prefs.ttsSpeed).getOrThrow()
                                            val savedPath = withContext(Dispatchers.IO) {
                                                ShardyWavWriter.saveToDownloads(context, wav, "shardy_${System.currentTimeMillis()}").getOrThrow()
                                            }
                                            onShowMessage("فایل صوتی ذخیره شد: $savedPath")
                                        } catch (e: Exception) {
                                            onShowMessage(e.message ?: "ذخیره فایل صوتی ناموفق بود.")
                                        } finally {
                                            isExporting = false
                                        }
                                    }
                                },
                                enabled = inputText.isNotBlank() && !isExporting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                if (isExporting) {
                                    ShardyMorphLoadingIndicator(size = 18.dp, color = MaterialTheme.colorScheme.primary)
                                } else {
                                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ذخیره صوت", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = {
                                    if (!isModelReady) {
                                        onShowMessage("برای اشتراک‌گذاری صدا، ابتدا «صدای شاردی» را دانلود کنید.")
                                        onOpenModels()
                                        return@OutlinedButton
                                    }
                                    val textToShare = inputText.trim()
                                    if (textToShare.isEmpty()) {
                                        onShowMessage("ابتدا متنی وارد کنید.")
                                        return@OutlinedButton
                                    }
                                    scope.launch {
                                        isExporting = true
                                        try {
                                            val reusable = lastWavFile?.takeIf {
                                                it.exists() && lastSpokenText.trim() == textToShare
                                            }
                                            val wav = reusable ?: ttsSpeaker.synthesizeToWavFile(textToShare, prefs.ttsSpeed).getOrThrow()
                                            val intent = ShardyWavWriter.buildShareIntent(context, wav)
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            onShowMessage(e.message ?: "اشتراک‌گذاری فایل صوتی ناموفق بود.")
                                        } finally {
                                            isExporting = false
                                        }
                                    }
                                },
                                enabled = inputText.isNotBlank() && !isExporting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("اشتراک‌گذاری", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Empty-state onboarding with 3 sample texts
            if (inputText.isBlank()) {
                item {
                    ModernCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text("متن‌های نمونه آماده", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            }
                            Text(
                                text = "یکی از نمونه‌های زیر را لمس کنید تا سریع صدای شاردی را آزمایش کنید:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SAMPLE_PROMPTS.forEach { sample ->
                                Surface(
                                    onClick = { inputText = sample },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, extended.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = sample,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // History header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (history.isEmpty()) "تاریخچه متن‌های خوانده‌شده"
                        else "تاریخچه (${PersianFormat.number(history.size)} مورد)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    if (history.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showClearHistoryDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, extended.statusErrorText.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = extended.statusErrorText, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف همه", color = extended.statusErrorText, maxLines = 1)
                        }
                    }
                }
            }

            if (history.isEmpty()) {
                item {
                    ModernCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "هنوز متنی با صدای شاردی خوانده نشده است. پس از پخش یا ذخیره، متن‌ها با قابلیت پخش دوباره اینجا نمایش داده می‌شوند.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(history, key = { it.id }) { entry ->
                    TtsHistoryCard(
                        entry = entry,
                        isPlayingThis = speakingId == (100_000L + (entry.id.hashCode().toLong() and 0x7FFF_FFFFL)),
                        onReplay = {
                            val replayId = 100_000L + (entry.id.hashCode().toLong() and 0x7FFF_FFFFL)
                            val wav = entry.wavFilePath?.let { File(it) }
                            if (wav != null && wav.exists()) {
                                ttsSpeaker.replayWavFile(replayId, wav, entry.text, onShowMessage)
                            } else {
                                ttsSpeaker.speak(
                                    messageId = replayId,
                                    text = entry.text,
                                    rate = prefs.ttsSpeed,
                                    saveToHistory = false,
                                    onModelMissing = onOpenModels,
                                    onError = onShowMessage
                                )
                            }
                        },
                        onLoadToEditor = { inputText = entry.text },
                        onDelete = { ttsSpeaker.historyRepository.deleteEntry(entry.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ShardyVoiceDownloadGuideCard(
    status: ModelStatus,
    isOnline: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onOpenModels: () -> Unit
) {
    val extended = LocalExtendedColors.current
    ModernCard(highlightBorder = true) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("نیاز به دانلود «صدای شاردی»", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(
                        text = "حجم بسته حدود ۶۰ مگابایت — فقط یک‌بار دانلود می‌شود و بعد کاملاً آفلاین روی گوشی کار می‌کند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (status) {
                is ModelStatus.Downloading -> {
                    LinearProgressIndicator(
                        progress = { status.progress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = extended.surfaceHighlight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            PersianFormat.percent(status.progress),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = onPause,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Pause, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("توقف موقت دانلود")
                    }
                }
                is ModelStatus.Paused -> {
                    Text(
                        text = "دانلود متوقف شده است (${PersianFormat.percent(status.progress)}). می‌توانید از همین نقطه ادامه دهید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.statusWarningText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onDownload,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("ادامه دانلود", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenModels,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("صفحه مدل‌ها", maxLines = 1)
                        }
                    }
                }
                is ModelStatus.Error -> {
                    Text(
                        text = status.messageFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.statusErrorText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onDownload,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("تلاش دوباره", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenModels,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("صفحه مدل‌ها", maxLines = 1)
                        }
                    }
                }
                else -> {
                    if (!isOnline) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = extended.statusWarningText, modifier = Modifier.size(16.dp))
                            Text(
                                text = "اینترنت متصل نیست. برای دانلود اولیه به اینترنت وصل شوید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.statusWarningText
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradientActionButton(
                            text = "دانلود بسته",
                            icon = Icons.Outlined.CloudDownload,
                            onClick = onDownload,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onOpenModels,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("صفحه مدل‌ها", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TtsHistoryCard(
    entry: TtsHistoryEntry,
    isPlayingThis: Boolean,
    onReplay: () -> Unit,
    onLoadToEditor: () -> Unit,
    onDelete: () -> Unit
) {
    val extended = LocalExtendedColors.current
    ModernCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = entry.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${JalaliCalendar.formatDateTime(entry.createdAtMs)} • ${PersianFormat.number(entry.charCount)} نویسه • ${PersianFormat.durationSeconds(entry.durationSec)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onReplay, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (isPlayingThis) Icons.Outlined.Stop else Icons.Outlined.Replay,
                            contentDescription = if (isPlayingThis) "توقف" else "پخش دوباره",
                            tint = if (isPlayingThis) extended.statusErrorText else MaterialTheme.colorScheme.primary
                        )
                    }
                    ShardyTextButton(
                        onClick = onLoadToEditor,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("ویرایش", maxLines = 1)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف",
                            tint = extended.statusErrorText
                        )
                    }
                }
            }
        }
    }
}
