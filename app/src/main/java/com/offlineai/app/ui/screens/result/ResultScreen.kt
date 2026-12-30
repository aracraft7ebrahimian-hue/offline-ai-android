package com.offlineai.app.ui.screens.result

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.core.storage.history.TranscriptionEntity
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.TranscriptSegment
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusSuccess
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultScreen(
    transcriptionId: Long,
    historyRepository: HistoryRepository,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onSendToChat: (String) -> Unit,
    onSendToTranslate: (String) -> Unit,
    onSendToSummary: (String) -> Unit,
    onSendToAgent: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var entity by remember { mutableStateOf<TranscriptionEntity?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var titleText by remember { mutableStateOf("") }
    var bodyText by remember { mutableStateOf("") }
    var segments by remember { mutableStateOf<List<TranscriptSegment>>(emptyList()) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var showTimestampsTab by remember { mutableStateOf(false) }

    LaunchedEffect(transcriptionId) {
        isLoading = true
        val loaded = historyRepository.getById(transcriptionId)
        entity = loaded
        if (loaded != null) {
            titleText = loaded.title
            bodyText = loaded.text
            segments = AsrJsonCodec.segmentsFromJson(loaded.segmentsJson)
            hasUnsavedChanges = false
        }
        isLoading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "نتیجه تبدیل",
            subtitle = entity?.let {
                val src = if (it.sourceType == "FILE") "فایل صوتی" else "ضبط زنده"
                "$src • ${JalaliCalendar.formatDateTime(it.createdAtMillis)}"
            },
            onBack = onBack
        )

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ShardyMorphLoadingIndicator(size = 32.dp, color = BrandCyan)
            }
            return@Column
        }

        if (entity == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "این مورد در تاریخچه یافت نشد.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        val extended = LocalExtendedColors.current

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode Switch: Editable Text vs Word/Segment Timestamps
            if (segments.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(extended.surfaceElevated)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SegmentTabButton(
                        text = "متن کامل (قابل ویرایش)",
                        selected = !showTimestampsTab,
                        onClick = { showTimestampsTab = false },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentTabButton(
                        text = "تایم‌استمپ‌ها (${PersianFormat.number(segments.size)})",
                        selected = showTimestampsTab,
                        onClick = { showTimestampsTab = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!showTimestampsTab) {
                // Editable Title
                OutlinedTextField(
                    value = titleText,
                    onValueChange = {
                        titleText = it
                        hasUnsavedChanges = true
                    },
                    label = { Text("عنوان") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = extended.cardBorder,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Full Editable Body Text
                OutlinedTextField(
                    value = bodyText,
                    onValueChange = {
                        bodyText = it
                        hasUnsavedChanges = true
                    },
                    label = { Text("متن فارسی (قابل ویرایش)") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = outputFontSizeSp.sp,
                        lineHeight = (outputFontSizeSp * 1.7f).sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = extended.cardBorder,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(segments) { seg ->
                        ModernCard(contentPadding = PaddingValues(14.dp)) {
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
                                        text = PersianFormat.timestampRange(seg.startSec, seg.endSec),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = BrandViolet
                                    )
                                }

                                if (seg.words.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        seg.words.forEach { word ->
                                            if (word.text.isNotBlank()) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(extended.surfaceElevated)
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(
                                                            text = word.text,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                fontSize = outputFontSizeSp.coerceAtMost(20f).sp
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = PersianFormat.durationSeconds(word.startSec),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = extended.textMuted
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = seg.text,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = outputFontSizeSp.sp,
                                            lineHeight = (outputFontSizeSp * 1.65f).sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Stats Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val wordCount = bodyText.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                Text(
                    text = "${PersianFormat.number(wordCount)} کلمه • مدت: ${PersianFormat.durationSeconds(entity?.durationSeconds ?: 0f)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textMuted
                )
                StatusPill(
                    text = if (hasUnsavedChanges) "تغییرات ذخیره نشده" else "ذخیره‌شده در تاریخچه",
                    containerColor = if (hasUnsavedChanges) BrandViolet.copy(alpha = 0.16f) else StatusSuccess.copy(alpha = 0.16f),
                    contentColor = if (hasUnsavedChanges) BrandViolet else StatusSuccess
                )
            }

            // Interconnected 1-tap handoffs: Chat, Translate, Summary, Text Agent
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onSendToChat(bodyText) },
                    enabled = bodyText.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Forum, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("چت", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onSendToTranslate(bodyText) },
                    enabled = bodyText.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Translate, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ترجمه", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onSendToSummary(bodyText) },
                    enabled = bodyText.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("خلاصه", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onSendToAgent(bodyText) },
                    enabled = bodyText.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ایجنت", style = MaterialTheme.typography.labelSmall)
                }
            }

            // Bottom Actions: Copy, Share, Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Shardy", bodyText))
                        onShowMessage("متن در حافظه کپی شد.")
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("کپی")
                }

                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, titleText)
                            putExtra(Intent.EXTRA_TEXT, bodyText)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "اشتراک‌گذاری متن"))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اشتراک")
                }

                GradientActionButton(
                    text = if (hasUnsavedChanges) "ذخیره" else "ذخیره شد",
                    icon = if (hasUnsavedChanges) Icons.Outlined.Save else Icons.Outlined.BookmarkAdded,
                    onClick = {
                        scope.launch {
                            val cleanTitle = titleText.trim().ifEmpty { "متن ذخیره‌شده" }
                            val previousText = entity?.text.orEmpty()
                            val ok = historyRepository.updateText(transcriptionId, cleanTitle, bodyText)
                            if (ok) {
                                hasUnsavedChanges = false
                                val learned = com.offlineai.app.floating.SmartSpeechCleaner.learnCorrectionsFromEdit(previousText, bodyText)
                                if (learned.isNotEmpty()) {
                                    val appContainer = (context.applicationContext as? com.offlineai.app.OfflineAiApp)?.container
                                    for ((spoken, preferred) in learned) {
                                        appContainer?.floatingLexiconRepository?.addDictionaryEntry(spoken, preferred, learned = true)
                                    }
                                    onShowMessage("ذخیره شد و اصلاح شما در دیکشنری شخصی یاد گرفته شد.")
                                } else {
                                    onShowMessage("تغییرات در تاریخچه ذخیره شد.")
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1.1f)
                )
            }
        }
    }
}

@Composable
private fun SegmentTabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) BrandCyan.copy(alpha = 0.5f) else androidx.compose.ui.graphics.Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) BrandCyan else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
