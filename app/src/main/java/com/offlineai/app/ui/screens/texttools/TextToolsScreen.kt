package com.offlineai.app.ui.screens.texttools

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
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.OfflineChatModelModule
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
fun TextToolsScreen(
    modelManager: ModelManager,
    llamaEngine: LlamaEngine,
    historyRepository: HistoryRepository,
    initialDraftText: String?,
    onDraftConsumed: () -> Unit,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onSendToChat: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val statuses by modelManager.statuses.collectAsState()
    val isReady = statuses[OfflineChatModelModule.id] is ModelStatus.Ready

    var inputText by remember { mutableStateOf("") }
    var shortSummary by remember { mutableStateOf("") }
    var detailedSummary by remember { mutableStateOf("") }
    var editedText by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeStepLabel by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var runJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(initialDraftText) {
        if (!initialDraftText.isNullOrBlank()) {
            inputText = initialDraftText
            onDraftConsumed()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            llamaEngine.requestStop()
            runJob?.cancel()
            llamaEngine.unloadAsync()
        }
    }

    val extended = LocalExtendedColors.current
    val tabLabels = listOf("خلاصه کوتاه", "خلاصه مفصل", "متن ویرایش‌شده")
    val activeOutput = when (selectedTab) {
        0 -> shortSummary
        1 -> detailedSummary
        else -> editedText
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "خلاصه‌سازی و اصلاح متن",
            subtitle = "سه خروجی مجزا بدون افزودن اطلاعات جعلی",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!isReady) {
                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("نیاز به دانلود هسته چت آفلاین شاردی", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "برای خلاصه‌سازی و ویرایش آفلاین متن، هسته آفلاین شاردی را از صفحه «مدل‌ها» دانلود کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            GradientActionButton("صفحه مدل‌ها", onClick = onOpenModels, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            label = { Text("متن فارسی خود را وارد کنید") },
                            minLines = 4,
                            maxLines = 10,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (activeStepLabel != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ShardyMorphLoadingIndicator(size = 20.dp)
                                Text(activeStepLabel ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            OutlinedButton(
                                onClick = {
                                    llamaEngine.requestStop()
                                    runJob?.cancel()
                                    activeStepLabel = null
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("توقف پردازش")
                            }
                        } else {
                            GradientActionButton(
                                text = "تولید هر ۳ خروجی (آفلاین)",
                                icon = Icons.Outlined.AutoFixHigh,
                                enabled = isReady && inputText.isNotBlank(),
                                onClick = {
                                    errorMessage = null
                                    shortSummary = ""
                                    detailedSummary = ""
                                    editedText = ""
                                    runJob = scope.launch {
                                        try {
                                            val strictRule =
                                                "فقط بر اساس متن ورودی بنویس و هیچ اطلاعات جعلی، حدس یا جزئیات خارج از متن اضافه نکن."
                                            activeStepLabel = "مرحله ۱ از ۳: تولید خلاصه کوتاه..."
                                            val (s1, _) = llamaEngine.runSinglePrompt(
                                                systemPrompt = "تو ویراستار فارسی هستی. $strictRule یک خلاصه بسیار کوتاه در ۲ تا ۳ جمله بنویس.",
                                                userPrompt = inputText.trim(),
                                                maxTokens = 220,
                                                temperature = 0.25f,
                                                onTokenChunk = { shortSummary += it }
                                            )
                                            shortSummary = s1

                                            activeStepLabel = "مرحله ۲ از ۳: تولید خلاصه مفصل..."
                                            val (s2, _) = llamaEngine.runSinglePrompt(
                                                systemPrompt = "تو تحلیل‌گر متن فارسی هستی. $strictRule خلاصه مفصل و نکته‌به‌نکته به فارسی بنویس.",
                                                userPrompt = inputText.trim(),
                                                maxTokens = 380,
                                                temperature = 0.25f,
                                                onTokenChunk = { detailedSummary += it }
                                            )
                                            detailedSummary = s2

                                            activeStepLabel = "مرحله ۳ از ۳: اصلاح نگارشی و املایی..."
                                            val (s3, _) = llamaEngine.runSinglePrompt(
                                                systemPrompt = "تو ویراستار دقیق فارسی هستی. $strictRule متن را بدون تغییر معنی، از نظر املا، نیم‌فاصله، نقطه‌گذاری و روانی اصلاح کن و فقط متن اصلاح‌شده را برگردان.",
                                                userPrompt = inputText.trim(),
                                                maxTokens = 480,
                                                temperature = 0.2f,
                                                onTokenChunk = { editedText += it }
                                            )
                                            editedText = s3

                                            val combined = "خلاصه کوتاه:\n$shortSummary\n\nخلاصه مفصل:\n$detailedSummary\n\nمتن ویرایش‌شده:\n$editedText"
                                            historyRepository.saveNew(
                                                title = "خلاصه و اصلاح: ${inputText.trim().take(26)}",
                                                text = combined,
                                                sourceType = "SUMMARY",
                                                tagLabel = "خلاصه و اصلاح متن",
                                                summaryText = shortSummary.take(160)
                                            )
                                            onShowMessage("هر سه خروجی آماده و در تاریخچه ذخیره شد.")
                                        } catch (_: CancellationException) {
                                        } catch (e: Exception) {
                                            errorMessage = e.message ?: "خطا در پردازش متن."
                                        } finally {
                                            activeStepLabel = null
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

            if (shortSummary.isNotBlank() || detailedSummary.isNotBlank() || editedText.isNotBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(extended.surfaceElevated)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tabLabels.forEachIndexed { idx, label ->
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
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.primary else extended.textMuted
                                )
                            }
                        }
                    }
                }

                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(tabLabels[selectedTab], style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = activeOutput.ifBlank { "در حال تولید این بخش..." },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = outputFontSizeSp.sp,
                                    lineHeight = (outputFontSizeSp * 1.65f).sp
                                )
                            )
                            if (activeOutput.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Shardy Text", activeOutput))
                                            onShowMessage("متن کپی شد.")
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
                                                putExtra(Intent.EXTRA_TEXT, activeOutput)
                                            }
                                            context.startActivity(Intent.createChooser(share, "اشتراک‌گذاری"))
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("اشتراک")
                                    }
                                    OutlinedButton(
                                        onClick = { onSendToChat(activeOutput) },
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
