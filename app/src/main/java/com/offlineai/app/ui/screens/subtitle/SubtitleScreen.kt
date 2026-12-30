package com.offlineai.app.ui.screens.subtitle

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.AudioFileDecoder
import com.offlineai.app.engine.asr.AudioFileMetadata
import com.offlineai.app.engine.asr.SrtGenerator
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import com.offlineai.app.ui.components.AsrModelsSetupCard
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun SubtitleScreen(
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    tinyAsrEngine: TinyAsrEngine,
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

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var metadata by remember { mutableStateOf<AudioFileMetadata?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var stepLabel by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }
    var fullText by remember { mutableStateOf("") }
    var srtContent by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = SRT, 1 = Full text
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            errorMessage = null
            fullText = ""
            srtContent = ""
            scope.launch {
                try {
                    metadata = AudioFileDecoder.inspectMetadata(context, uri)
                } catch (e: Exception) {
                    selectedUri = null
                    metadata = null
                    errorMessage = e.message ?: "فایل ویدیو یا صوت انتخاب‌شده معتبر نیست."
                }
            }
        }
    }

    val srtSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { outUri ->
        if (outUri != null && srtContent.isNotBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(outUri)?.use { os ->
                    os.write(srtContent.toByteArray(Charsets.UTF_8))
                }
                onShowMessage("فایل زیرنویس SRT با موفقیت ذخیره شد.")
            }.onFailure {
                onShowMessage("خطا در ذخیره فایل SRT.")
            }
        }
    }

    val extended = LocalExtendedColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "زیرنویس ویدیو",
            subtitle = "استخراج صدای ویدیو، تبدیل آفلاین و ساخت فایل SRT",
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

            item {
                ModernCard(highlightBorder = metadata != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (metadata == null) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(44.dp))
                                Text("یک فایل ویدیو از گوشی انتخاب کنید", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "پشتیبانی از MP4، MKV، MOV، WebM و فایل‌های صوتی — خروجی متن کامل و فایل استاندارد SRT",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                GradientActionButton(
                                    text = "انتخاب ویدیو",
                                    icon = Icons.Outlined.Subtitles,
                                    onClick = { videoPicker.launch(arrayOf("video/*", "audio/*")) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            val meta = metadata!!
                            Text(meta.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "مدت: ${PersianFormat.durationSeconds(meta.durationSeconds)} • حجم: ${PersianFormat.bytes(meta.sizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.textMuted
                            )

                            if (isProcessing) {
                                Text(stepLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("پیشرفت تبدیل", style = MaterialTheme.typography.labelSmall, color = extended.textMuted)
                                    Text(PersianFormat.percent(progress), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                }
                                OutlinedButton(
                                    onClick = {
                                        activeJob?.cancel()
                                        isProcessing = false
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("توقف ساخت زیرنویس")
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GradientActionButton(
                                        text = "ساخت زیرنویس آفلاین",
                                        icon = Icons.Outlined.Subtitles,
                                        enabled = isAsrReady,
                                        onClick = {
                                            val uri = selectedUri ?: return@GradientActionButton
                                            errorMessage = null
                                            isProcessing = true
                                            progress = 0.05f
                                            stepLabel = "مرحله ۱ از ۳: استخراج مسیر صوتی ویدیو..."
                                            activeJob = scope.launch {
                                                try {
                                                    stepLabel = "مرحله ۲ از ۳: تبدیل آفلاین گفتار با زمان‌بندی..."
                                                    val (segments, actualDur) = tinyAsrEngine.transcribeAudioFile(
                                                        uri = uri,
                                                        knownDurationSec = meta.durationSeconds,
                                                        onProgress = { pct, _ -> progress = pct },
                                                        onSegment = {}
                                                    )
                                                    stepLabel = "مرحله ۳ از ۳: تولید فایل استاندارد SRT..."
                                                    val textOut = segments.joinToString("\n") { it.text }.trim()
                                                    val srtOut = SrtGenerator.generateSrt(segments)
                                                    if (textOut.isBlank()) {
                                                        errorMessage = "گفتاری در این ویدیو شناسایی نشد."
                                                    } else {
                                                        fullText = textOut
                                                        srtContent = srtOut
                                                        val baseName = meta.displayName.substringBeforeLast('.').ifBlank { "زیرنویس ویدیو" }
                                                        historyRepository.saveNew(
                                                            title = "زیرنویس: $baseName",
                                                            text = textOut,
                                                            segmentsJson = AsrJsonCodec.segmentsToJson(segments),
                                                            sourceType = "SUBTITLE",
                                                            durationSeconds = actualDur,
                                                            tagLabel = "زیرنویس ویدیو",
                                                            summaryText = srtOut.take(220)
                                                        )
                                                        onShowMessage("زیرنویس SRT آماده و در تاریخچه ذخیره شد.")
                                                    }
                                                } catch (_: CancellationException) {
                                                    errorMessage = "ساخت زیرنویس متوقف شد."
                                                } catch (e: Exception) {
                                                    errorMessage = e.message ?: "خطا در استخراج زیرنویس ویدیو."
                                                } finally {
                                                    isProcessing = false
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { videoPicker.launch(arrayOf("video/*", "audio/*")) },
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

            if (errorMessage != null) {
                item {
                    ModernCard(contentPadding = PaddingValues(14.dp)) {
                        Text(errorMessage ?: "", style = MaterialTheme.typography.bodySmall, color = LocalExtendedColors.current.statusErrorText)
                    }
                }
            }

            if (srtContent.isNotBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(extended.surfaceElevated)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("فایل SRT زمان‌بندی‌شده", "متن کامل").forEachIndexed { idx, label ->
                            val selected = selectedTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                                    .border(
                                        width = if (selected) 1.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { selectedTab = idx }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.primary else extended.textMuted)
                            }
                        }
                    }
                }

                item {
                    val activeText = if (selectedTab == 0) srtContent else fullText
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = activeText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = outputFontSizeSp.coerceAtMost(18f).sp,
                                    lineHeight = (outputFontSizeSp.coerceAtMost(18f) * 1.6f).sp
                                )
                            )
                            GradientActionButton(
                                text = "ذخیره فایل SRT در گوشی",
                                icon = Icons.Outlined.Download,
                                onClick = {
                                    val base = metadata?.displayName?.substringBeforeLast('.')?.ifBlank { "shardy_subtitle" } ?: "shardy_subtitle"
                                    srtSaver.launch("$base.srt")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Shardy SRT", activeText))
                                        onShowMessage("کپی شد.")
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
                                            putExtra(Intent.EXTRA_TEXT, activeText)
                                        }
                                        context.startActivity(Intent.createChooser(share, "اشتراک‌گذاری زیرنویس"))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("اشتراک")
                                }
                                OutlinedButton(
                                    onClick = { onSendToChat(fullText) },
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

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
