package com.offlineai.app.ui.screens.models

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.i18n.shardyStrings
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.model.AiModelModule
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.TinyAsrCatalogItem
import com.offlineai.app.model.TinyCatalogLoadState
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.ShardyTextButton
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import com.offlineai.app.ui.theme.ShardySectionAccents
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning
import kotlinx.coroutines.launch

@Composable
fun ModelsScreen(
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val statuses by modelManager.statuses.collectAsState()
    val totalBytes by modelManager.totalOccupiedBytes.collectAsState()
    val freeDeviceBytes by modelManager.availableDeviceBytes.collectAsState()
    val activeAsrId by modelManager.selectedAsrModelId.collectAsState()
    val activeChatId by modelManager.selectedChatModelId.collectAsState()
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())

    val tinyCatalog by modelManager.tinyAsrCatalog.catalog.collectAsState()
    val tinyStatuses by modelManager.tinyAsrCatalog.statuses.collectAsState()
    val tinyLoadState by modelManager.tinyAsrCatalog.loadState.collectAsState()
    val activeTinyId by modelManager.tinyAsrCatalog.activeTinyId.collectAsState()

    val extended = LocalExtendedColors.current
    val strings = shardyStrings()
    val scope = rememberCoroutineScope()

    var pendingDeleteModule by remember { mutableStateOf<AiModelModule?>(null) }
    var pendingDeleteTiny by remember { mutableStateOf<TinyAsrCatalogItem?>(null) }
    var pendingWarningModule by remember { mutableStateOf<AiModelModule?>(null) }
    var tinySearchQuery by remember { mutableStateOf("") }
    var showAllTinyModels by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        modelManager.refreshDiskStates()
        modelManager.tinyAsrCatalog.fetchLiveCatalog()
    }

    val filteredTiny = remember(tinyCatalog, tinySearchQuery) {
        val q = tinySearchQuery.trim().lowercase()
        if (q.isEmpty()) tinyCatalog else tinyCatalog.filter { it.searchTags.lowercase().contains(q) }
    }
    val visibleTiny = remember(filteredTiny, showAllTinyModels, tinySearchQuery) {
        if (showAllTinyModels || tinySearchQuery.isNotBlank()) filteredTiny else filteredTiny.take(6)
    }

    val readyCount = statuses.values.count { it is ModelStatus.Ready } +
        tinyStatuses.values.count { it is ModelStatus.Ready }
    val nonTtsUtilities = remember(modelManager) {
        modelManager.utilityModules.filterNot { mod -> modelManager.ttsModules.any { it.id == mod.id } }
    }

    fun requestDownload(module: AiModelModule) {
        val current = statuses[module.id]
        val isResuming = current is ModelStatus.Paused || (current is ModelStatus.Error && current.downloadedBytes > 0L)
        if (module.requiresHighRamWarning && !isResuming) {
            pendingWarningModule = module
        } else {
            modelManager.startDownload(module.id)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = strings.modelsTitle,
            subtitle = strings.modelsSub,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 114.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Storage & Free Space Summary Card
            item {
                ModernCard(highlightBorder = true, contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.Storage,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = when (strings.language) {
                                            com.offlineai.app.core.storage.ShardyUiLanguage.EN -> "Models storage used"
                                            com.offlineai.app.core.storage.ShardyUiLanguage.AR -> "المساحة المستخدمة للنماذج"
                                            com.offlineai.app.core.storage.ShardyUiLanguage.FA -> "فضای اشغال‌شده مدل‌ها"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = strings.formatDigits(
                                            if (strings.language == com.offlineai.app.core.storage.ShardyUiLanguage.EN)
                                                String.format(java.util.Locale.US, "%.1f MB", (totalBytes + modelManager.tinyAsrCatalog.totalOccupiedBytes()) / 1_048_576.0)
                                            else PersianFormat.bytes(totalBytes + modelManager.tinyAsrCatalog.totalOccupiedBytes())
                                        ),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                            StatusPill(
                                text = if (isOnline) strings.modeOnline else strings.modeOffline,
                                containerColor = if (isOnline) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.16f),
                                contentColor = if (isOnline) extended.statusSuccessText else extended.statusWarningText
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StorageStatChip(
                                label = when (strings.language) {
                                    com.offlineai.app.core.storage.ShardyUiLanguage.EN -> "Free device storage"
                                    com.offlineai.app.core.storage.ShardyUiLanguage.AR -> "المساحة الفارغة"
                                    com.offlineai.app.core.storage.ShardyUiLanguage.FA -> "فضای خالی گوشی"
                                },
                                value = if (freeDeviceBytes > 0L) PersianFormat.bytes(freeDeviceBytes) else "—",
                                modifier = Modifier.weight(1f)
                            )
                            StorageStatChip(
                                label = when (strings.language) {
                                    com.offlineai.app.core.storage.ShardyUiLanguage.EN -> "Ready packs"
                                    com.offlineai.app.core.storage.ShardyUiLanguage.AR -> "الحزم الجاهزة"
                                    com.offlineai.app.core.storage.ShardyUiLanguage.FA -> "بسته‌های آماده"
                                },
                                value = strings.formatNumber(readyCount),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (!isOnline) {
                item {
                    ModernCard(contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.WifiOff,
                                contentDescription = null,
                                tint = extended.statusWarningText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when (strings.language) {
                                    com.offlineai.app.core.storage.ShardyUiLanguage.EN ->
                                        "Offline mode. Downloaded models keep working completely offline."
                                    com.offlineai.app.core.storage.ShardyUiLanguage.AR ->
                                        "الاتصال مقطوع. النماذج المحمّلة تعمل بالكامل دون إنترنت."
                                    com.offlineai.app.core.storage.ShardyUiLanguage.FA ->
                                        "اینترنت قطع است. مدل‌های دانلودشده کاملاً آفلاین کار می‌کنند."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // =================================================================
            // SECTION 1: SPEECH-TO-TEXT (صوت به متن فارسی)
            // =================================================================
            item {
                ModelSectionHeader(
                    icon = Icons.Outlined.Mic,
                    accent = extended.sections.voice,
                    title = strings.modelsSecAsr,
                    subtitle = "بسته سریع برای حباب و ضبط زنده؛ دقیق و سنگین برای فایل و زیرنویس."
                )
            }

            items(modelManager.asrModules, key = { it.id }) { module ->
                val status = statuses[module.id] ?: ModelStatus.NotDownloaded
                val isSelected = activeTinyId.isBlank() && activeAsrId == module.id && status is ModelStatus.Ready
                ModelModuleCard(
                    module = module,
                    status = status,
                    accentColor = extended.sections.voice,
                    isSelectableGroup = true,
                    isActiveSelected = isSelected,
                    onSelectActive = {
                        modelManager.tinyAsrCatalog.clearActiveTinySelection()
                        if (modelManager.selectAsrModel(module.id)) {
                            onShowMessage("بسته «${module.nameFa}» به‌عنوان مدل فعال صوت انتخاب شد.")
                        }
                    },
                    onDownload = { requestDownload(module) },
                    onPause = { modelManager.pauseDownload(module.id) },
                    onVerify = {
                        val ok = modelManager.verifyModelIntegrity(module.id)
                        onShowMessage(
                            if (ok) "فایل‌های «${module.nameFa}» سالم هستند."
                            else "فایل ناقص است؛ لطفاً حذف و دوباره دانلود کنید."
                        )
                    },
                    onDeleteRequest = { pendingDeleteModule = module }
                )
            }

            // =================================================================
            // SECTION 2: MULTILINGUAL TINYASR CATALOG (مدل‌های تاینی)
            // =================================================================
            item {
                Spacer(modifier = Modifier.height(4.dp))
                ModelSectionHeader(
                    icon = Icons.Outlined.Language,
                    accent = extended.sections.translate,
                    title = strings.modelsSecTinyAsr,
                    subtitle = "دانلود مدل‌های سبک زبان‌های دیگر؛ با لمس کارت جزئیات باز می‌شود."
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tinySearchQuery,
                        onValueChange = { tinySearchQuery = it },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        placeholder = { Text(strings.tinyAsrSearchHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (tinyLoadState is TinyCatalogLoadState.OfflineOrError) {
                        val errMsg = (tinyLoadState as TinyCatalogLoadState.OfflineOrError).messageFa
                        ModernCard(contentPadding = PaddingValues(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = errMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.statusWarningText,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { scope.launch { modelManager.tinyAsrCatalog.fetchLiveCatalog() } },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(strings.retryBtn, maxLines = 1)
                                }
                            }
                        }
                    }

                    if (activeTinyId.isNotBlank()) {
                        val activeName = modelManager.tinyAsrCatalog.activeTinyItem()?.nativeName ?: activeTinyId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "مدل صوتی فعال: $activeName",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        modelManager.tinyAsrCatalog.clearActiveTinySelection()
                                        onShowMessage("مدل صوتی به بسته پیش‌فرض فارسی برگشت.")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text("بازگشت به فارسی", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            items(visibleTiny, key = { it.id }) { item ->
                val status = tinyStatuses[item.id] ?: ModelStatus.NotDownloaded
                val isSelected = activeTinyId == item.id && status is ModelStatus.Ready
                TinyCatalogCard(
                    item = item,
                    status = status,
                    isActiveSelected = isSelected,
                    onSelectActive = {
                        if (modelManager.tinyAsrCatalog.selectActiveTinyModel(item.id)) {
                            onShowMessage("مدل صوتی «${item.nativeName}» برای حباب و فایل فعال شد.")
                        }
                    },
                    onDownload = { modelManager.tinyAsrCatalog.startDownload(item.id) },
                    onPause = { modelManager.tinyAsrCatalog.pauseDownload(item.id) },
                    onDeleteRequest = { pendingDeleteTiny = item }
                )
            }

            if (filteredTiny.size > 6 && tinySearchQuery.isBlank()) {
                item {
                    OutlinedButton(
                        onClick = { showAllTinyModels = !showAllTinyModels },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (showAllTinyModels) "نمایش فهرست کوتاه"
                            else "نمایش همه زبان‌ها (${strings.formatNumber(filteredTiny.size)})",
                            maxLines = 1
                        )
                    }
                }
            }

            // =================================================================
            // SECTION 3: OFFLINE CHAT (مدل‌های چت آفلاین)
            // =================================================================
            item {
                Spacer(modifier = Modifier.height(4.dp))
                ModelSectionHeader(
                    icon = Icons.Outlined.Forum,
                    accent = extended.sections.chat,
                    title = strings.modelsSecChat,
                    subtitle = "برای گفتگوی آفلاین، ترجمه سه‌زبانه، خلاصه و ایجنت‌ها."
                )
            }

            items(modelManager.chatModules, key = { it.id }) { module ->
                val status = statuses[module.id] ?: ModelStatus.NotDownloaded
                ModelModuleCard(
                    module = module,
                    status = status,
                    accentColor = extended.sections.chat,
                    isSelectableGroup = true,
                    isActiveSelected = activeChatId == module.id && status is ModelStatus.Ready,
                    onSelectActive = {
                        if (modelManager.selectChatModel(module.id)) {
                            onShowMessage("بسته «${module.nameFa}» به‌عنوان مدل فعال چت انتخاب شد.")
                        }
                    },
                    onDownload = { requestDownload(module) },
                    onPause = { modelManager.pauseDownload(module.id) },
                    onVerify = {
                        val ok = modelManager.verifyModelIntegrity(module.id)
                        onShowMessage(
                            if (ok) "فایل «${module.nameFa}» سالم است."
                            else "فایل ناقص است؛ لطفاً حذف و دوباره دانلود کنید."
                        )
                    },
                    onDeleteRequest = { pendingDeleteModule = module }
                )
            }

            // =================================================================
            // SECTION 4: 3-LANGUAGE TEXT-TO-SPEECH (صدای شاردی: فارسی، انگلیسی، عربی)
            // =================================================================
            item {
                Spacer(modifier = Modifier.height(4.dp))
                ModelSectionHeader(
                    icon = Icons.Outlined.RecordVoiceOver,
                    accent = extended.sections.tts,
                    title = strings.modelsSecTts,
                    subtitle = "بسته‌های جداگانه خواندن متن برای فارسی، English و العربية."
                )
            }

            items(modelManager.ttsModules, key = { it.id }) { module ->
                val status = statuses[module.id] ?: ModelStatus.NotDownloaded
                ModelModuleCard(
                    module = module,
                    status = status,
                    accentColor = extended.sections.tts,
                    isSelectableGroup = false,
                    isActiveSelected = false,
                    onSelectActive = {},
                    onDownload = { requestDownload(module) },
                    onPause = { modelManager.pauseDownload(module.id) },
                    onVerify = {
                        val ok = modelManager.verifyModelIntegrity(module.id)
                        onShowMessage(
                            if (ok) "فایل «${module.nameFa}» سالم است."
                            else "فایل ناقص است؛ لطفاً حذف و دوباره دانلود کنید."
                        )
                    },
                    onDeleteRequest = { pendingDeleteModule = module }
                )
            }

            // =================================================================
            // SECTION 5: AUXILIARY OFFLINE TOOLS (OCR & Semantic Search)
            // =================================================================
            item {
                Spacer(modifier = Modifier.height(4.dp))
                ModelSectionHeader(
                    icon = Icons.Outlined.Tune,
                    accent = extended.sections.ocr,
                    title = strings.modelsSecTools,
                    subtitle = "خواندن عکس به متن و جست‌وجوی معنایی کاملاً روی گوشی."
                )
            }

            items(nonTtsUtilities, key = { it.id }) { module ->
                val status = statuses[module.id] ?: ModelStatus.NotDownloaded
                ModelModuleCard(
                    module = module,
                    status = status,
                    accentColor = extended.sections.ocr,
                    isSelectableGroup = false,
                    isActiveSelected = false,
                    onSelectActive = {},
                    onDownload = { requestDownload(module) },
                    onPause = { modelManager.pauseDownload(module.id) },
                    onVerify = {
                        val ok = modelManager.verifyModelIntegrity(module.id)
                        onShowMessage(
                            if (ok) "فایل «${module.nameFa}» سالم است."
                            else "فایل ناقص است؛ لطفاً حذف و دوباره دانلود کنید."
                        )
                    },
                    onDeleteRequest = { pendingDeleteModule = module }
                )
            }
        }
    }

    // High-RAM Warning Dialog
    pendingWarningModule?.let { heavyMod ->
        AlertDialog(
            onDismissRequest = { pendingWarningModule = null },
            icon = {
                Icon(
                    Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = extended.statusWarningText,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = { Text("هشدار حجم و رم مورد نیاز") },
            text = { Text(heavyMod.highRamWarningFa) },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        val target = heavyMod
                        pendingWarningModule = null
                        modelManager.startDownload(target.id)
                    }
                ) { Text("شروع دانلود") }
            },
            dismissButton = {
                ShardyTextButton(onClick = { pendingWarningModule = null }) { Text("انصراف") }
            }
        )
    }

    // Delete Built-in Module Dialog
    pendingDeleteModule?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteModule = null },
            title = { Text("حذف ${target.nameFa}") },
            text = {
                Text("فایل‌های این بسته از گوشی پاک می‌شوند و در صورت فعال بودن، بسته جایگزین خودکار انتخاب می‌شود.")
            },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        modelManager.deleteModel(target.id)
                        pendingDeleteModule = null
                        onShowMessage("بسته «${target.nameFa}» از گوشی حذف شد.")
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.statusErrorText)
                ) { Text("حذف فایل‌ها", color = extended.statusErrorText) }
            },
            dismissButton = {
                ShardyTextButton(onClick = { pendingDeleteModule = null }) { Text("انصراف") }
            }
        )
    }

    // Delete TinyASR Language Model Dialog
    pendingDeleteTiny?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTiny = null },
            title = { Text("حذف ${target.nativeName}") },
            text = {
                Text("مدل صوتی این زبان از گوشی حذف می‌شود. اگر این مدل فعال بود، شاردی خودکار به مدل پیش‌فرض برمی‌گردد.")
            },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        modelManager.tinyAsrCatalog.deleteModel(target.id)
                        pendingDeleteTiny = null
                        onShowMessage("مدل «${target.nativeName}» حذف شد.")
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.statusErrorText)
                ) { Text("حذف", color = extended.statusErrorText) }
            },
            dismissButton = {
                ShardyTextButton(onClick = { pendingDeleteTiny = null }) { Text("انصراف") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TinyCatalogCard(
    item: TinyAsrCatalogItem,
    status: ModelStatus,
    isActiveSelected: Boolean,
    onSelectActive: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val extended = LocalExtendedColors.current
    val strings = shardyStrings()
    var expanded by remember { mutableStateOf(false) }
    val isReady = status is ModelStatus.Ready
    val isBusy = status is ModelStatus.Downloading || status is ModelStatus.Extracting

    ModernCard(highlightBorder = isActiveSelected || isBusy) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.nativeName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "مدل صوتی سبک برای حباب و فایل صوتی",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                when {
                    isActiveSelected -> StatusPill(
                        text = strings.activeBadge,
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    isReady -> StatusPill(
                        text = strings.downloadedBadge,
                        containerColor = StatusSuccess.copy(alpha = 0.16f),
                        contentColor = extended.statusSuccessText
                    )
                    status is ModelStatus.Downloading -> StatusPill(
                        text = PersianFormat.percent(status.progress),
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    status is ModelStatus.Paused -> StatusPill(
                        text = "متوقف",
                        containerColor = StatusWarning.copy(alpha = 0.16f),
                        contentColor = extended.statusWarningText
                    )
                    else -> Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Compact spec badges (no ellipsis truncation)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpecTag("حجم: ${PersianFormat.bytes(item.downloadSizeBytes)}")
                SpecTag("رم: ${strings.formatNumber(item.requiredRamGb)} گیگ")
                SpecTag("سرعت: ${item.speedLabelFa}")
                SpecTag("دقت: ${item.accuracyLabelFa}")
            }

            AnimatedVisibility(visible = expanded) {
                Text(
                    text = "کد زبان: ${item.primaryLangCode.uppercase()} • قابل استفاده آفلاین پس از دانلود و بازگشایی خودکار روی گوشی.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (status) {
                is ModelStatus.Downloading -> {
                    LinearProgressIndicator(
                        progress = { status.progress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = extended.surfaceHighlight,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp))
                    )
                    OutlinedButton(
                        onClick = onPause,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.pauseBtn, maxLines = 1)
                    }
                }
                is ModelStatus.Extracting -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShardyMorphLoadingIndicator(size = 18.dp, color = MaterialTheme.colorScheme.primary)
                        Text("در حال باز کردن و بررسی سلامت فایل...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                is ModelStatus.Paused -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onDownload,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.resumeBtn, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onDeleteRequest,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteBtn, tint = extended.statusErrorText)
                        }
                    }
                }
                is ModelStatus.Error -> {
                    Text(status.messageFa, style = MaterialTheme.typography.bodySmall, color = extended.statusErrorText)
                    FilledTonalButton(
                        onClick = onDownload,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.retryBtn, maxLines = 1)
                    }
                }
                is ModelStatus.Ready -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isActiveSelected) {
                            FilledTonalButton(
                                onClick = onSelectActive,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.selectActiveBtn, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onDeleteRequest,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, extended.statusErrorText.copy(alpha = 0.55f)),
                            modifier = if (isActiveSelected) Modifier.fillMaxWidth().heightIn(min = 48.dp) else Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = extended.statusErrorText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.deleteBtn, color = extended.statusErrorText, maxLines = 1)
                        }
                    }
                }
                else -> {
                    FilledTonalButton(
                        onClick = onDownload,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${strings.downloadBtn} (${PersianFormat.bytes(item.downloadSizeBytes)})", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, LocalExtendedColors.current.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ModelSectionHeader(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelModuleCard(
    module: AiModelModule,
    status: ModelStatus,
    accentColor: Color,
    isSelectableGroup: Boolean,
    isActiveSelected: Boolean,
    onSelectActive: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onVerify: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val extended = LocalExtendedColors.current
    val strings = shardyStrings()
    var expanded by remember { mutableStateOf(false) }
    val isReady = status is ModelStatus.Ready
    val isDownloading = status is ModelStatus.Downloading || status is ModelStatus.Extracting

    ModernCard(highlightBorder = isActiveSelected || isDownloading) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Concise header: Icon + Short Title + 1-line Subtitle + Status Badge (NO ellipsis truncation)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                (if (isActiveSelected) accentColor
                                else if (isReady) StatusSuccess
                                else accentColor).copy(alpha = 0.16f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isActiveSelected) Icons.Outlined.CheckCircle
                            else if (module.requiresHighRamWarning) Icons.Outlined.Memory
                            else Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = if (isActiveSelected) accentColor
                            else if (isReady) extended.statusSuccessText
                            else accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = module.nameFa,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = module.subtitleFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))

                when {
                    isActiveSelected -> StatusPill(
                        text = strings.activeBadge,
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    status is ModelStatus.Ready -> StatusPill(
                        text = strings.downloadedBadge,
                        containerColor = StatusSuccess.copy(alpha = 0.16f),
                        contentColor = extended.statusSuccessText
                    )
                    status is ModelStatus.Downloading -> StatusPill(
                        text = PersianFormat.percent(status.progress),
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    status is ModelStatus.Paused -> StatusPill(
                        text = "متوقف",
                        containerColor = StatusWarning.copy(alpha = 0.16f),
                        contentColor = extended.statusWarningText
                    )
                    status is ModelStatus.Extracting -> StatusPill(
                        text = "آماده‌سازی",
                        containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.tertiary
                    )
                    status is ModelStatus.Error -> StatusPill(
                        text = "خطا",
                        containerColor = StatusError.copy(alpha = 0.16f),
                        contentColor = extended.statusErrorText
                    )
                    else -> StatusPill(
                        text = if (module.isDefaultInGroup) "پیش‌فرض" else module.shortTierFa.ifBlank { strings.downloadBtn },
                        containerColor = extended.surfaceHighlight,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Compact Spec Badges: Size, RAM, Speed, Accuracy
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpecTag("حجم: ${PersianFormat.bytes(module.downloadSizeBytes)}")
                SpecTag(
                    text = "رم: ${module.ramRequiredFa}",
                    highlightWarning = module.requiresHighRamWarning
                )
                SpecTag("سرعت: ${module.speedLabelFa}")
                SpecTag("دقت: ${module.accuracyLabelFa}")
            }

            // Details expand cleanly on tap (keeps default cards super clean & glanceable!)
            AnimatedVisibility(visible = expanded) {
                Text(
                    text = module.descriptionFa,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (status) {
                is ModelStatus.Ready -> {
                    Text(
                        text = "روی گوشی: ${PersianFormat.bytes(status.diskBytes)} • سالم",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.statusSuccessText
                    )
                }
                is ModelStatus.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { status.progress },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = extended.surfaceHighlight,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val speedPart = if (status.bytesPerSecond > 0L) " • ${PersianFormat.speed(status.bytesPerSecond)}" else ""
                            Text(
                                text = "${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)}$speedPart",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = PersianFormat.percent(status.progress),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                is ModelStatus.Paused -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { status.progress },
                            color = extended.statusWarningText,
                            trackColor = extended.surfaceHighlight,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "متوقف‌شده در ${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.statusWarningText
                        )
                    }
                }
                is ModelStatus.Extracting -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShardyMorphLoadingIndicator(size = 20.dp, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "در حال بررسی سلامت فایل...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                is ModelStatus.Error -> {
                    Text(
                        text = status.messageFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.statusErrorText
                    )
                }
                else -> Unit
            }

            // Action Buttons (all framed, >= 48dp touch targets)
            when (status) {
                ModelStatus.NotDownloaded -> {
                    GradientActionButton(
                        text = "${strings.downloadBtn} (${PersianFormat.bytes(module.downloadSizeBytes)})",
                        icon = Icons.Outlined.CloudDownload,
                        onClick = onDownload,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is ModelStatus.Downloading -> {
                    OutlinedButton(
                        onClick = onPause,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.pauseBtn, maxLines = 1)
                    }
                }
                is ModelStatus.Paused -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradientActionButton(
                            text = strings.resumeBtn,
                            icon = Icons.Outlined.PlayArrow,
                            onClick = onDownload,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onDeleteRequest,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, extended.statusErrorText.copy(alpha = 0.55f)),
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteBtn, tint = extended.statusErrorText)
                        }
                    }
                }
                is ModelStatus.Error -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradientActionButton(
                            text = if (status.downloadedBytes > 0L) strings.resumeBtn else strings.retryBtn,
                            icon = Icons.Outlined.Refresh,
                            onClick = onDownload,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onDeleteRequest,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, extended.statusErrorText.copy(alpha = 0.55f)),
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteBtn, tint = extended.statusErrorText)
                        }
                    }
                }
                is ModelStatus.Ready -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isSelectableGroup && !isActiveSelected) {
                            FilledTonalButton(
                                onClick = onSelectActive,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.selectActiveBtn, maxLines = 1)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onVerify,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("بررسی سلامت", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onDeleteRequest,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, extended.statusErrorText.copy(alpha = 0.55f)),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = extended.statusErrorText, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.deleteBtn, color = extended.statusErrorText, maxLines = 1)
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun SpecTag(
    text: String,
    highlightWarning: Boolean = false
) {
    val extended = LocalExtendedColors.current
    val bg = if (highlightWarning) StatusWarning.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (highlightWarning) extended.statusWarningText else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(0.75.dp, if (highlightWarning) extended.statusWarningText.copy(alpha = 0.4f) else extended.cardBorder)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
