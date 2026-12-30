package com.offlineai.app.ui.screens.models

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.model.AiModelModule
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.ShardyTextButton
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning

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
    val extended = LocalExtendedColors.current

    var pendingDeleteModule by remember { mutableStateOf<AiModelModule?>(null) }
    var pendingWarningModule by remember { mutableStateOf<AiModelModule?>(null) }

    LaunchedEffect(Unit) {
        modelManager.refreshDiskStates()
    }

    val readyCount = statuses.values.count { it is ModelStatus.Ready }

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
            title = "مدیریت مدل‌های آفلاین",
            subtitle = "دانلود قابل ادامه، انتخاب مدل فعال و فضای ذخیره‌سازی",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 32.dp),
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
                                        text = "فضای اشغال‌شده مدل‌ها",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = PersianFormat.bytes(totalBytes),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                            StatusPill(
                                text = if (isOnline) "آنلاین" else "آفلاین",
                                containerColor = if (isOnline) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.16f),
                                contentColor = if (isOnline) extended.statusSuccessText else extended.statusWarningText
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StorageStatChip(
                                label = "فضای خالی گوشی",
                                value = if (freeDeviceBytes > 0L) PersianFormat.bytes(freeDeviceBytes) else "—",
                                modifier = Modifier.weight(1f)
                            )
                            StorageStatChip(
                                label = "بسته‌های آماده",
                                value = "${PersianFormat.number(readyCount)} از ${PersianFormat.number(modelManager.modules.size)}",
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
                                text = "اینترنت قطع است. بسته‌های دانلودشده کاملاً آفلاین کار می‌کنند؛ دانلودهای ناتمام با وصل شدن اینترنت خودکار ادامه می‌یابند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // =================================================================
            // SECTION 1: SPEECH-TO-TEXT (صوت به متن: سریع، دقیق، سنگین)
            // =================================================================
            item {
                ModelSectionHeader(
                    icon = Icons.Outlined.Mic,
                    title = "صوت به متن",
                    subtitle = "آیکون شناور و ضبط زنده همیشه با بسته «سریع» کار می‌کنند؛ «دقیق» و «سنگین» برای فایل صوتی و زیرنویس."
                )
            }

            items(modelManager.asrModules, key = { it.id }) { module ->
                val status = statuses[module.id] ?: ModelStatus.NotDownloaded
                ModelModuleCard(
                    module = module,
                    status = status,
                    isSelectableGroup = true,
                    isActiveSelected = activeAsrId == module.id && status is ModelStatus.Ready,
                    onSelectActive = {
                        if (modelManager.selectAsrModel(module.id)) {
                            onShowMessage("بسته «${module.nameFa}» به‌عنوان مدل فعال صوت انتخاب شد.")
                        }
                    },
                    onDownload = { requestDownload(module) },
                    onPause = { modelManager.pauseDownload(module.id) },
                    onVerify = {
                        val ok = modelManager.verifyModelIntegrity(module.id)
                        onShowMessage(
                            if (ok) "فایل‌های «${module.nameFa}» سالم و تاییدشده هستند."
                            else "فایل ناقص یا آسیب‌دیده است؛ لطفاً حذف و دوباره دانلود کنید."
                        )
                    },
                    onDeleteRequest = { pendingDeleteModule = module }
                )
            }

            // =================================================================
            // SECTION 2: OFFLINE CHAT (چت آفلاین: سریع، استدلال، دقیق)
            // =================================================================
            item {
                Spacer(modifier = Modifier.height(4.dp))
                ModelSectionHeader(
                    icon = Icons.Outlined.Forum,
                    title = "چت آفلاین",
                    subtitle = "انتخاب بسته فعال برای گفتگوی آفلاین، ترجمه، خلاصه‌سازی و ایجنت‌های شاردی."
                )
            }

            items(modelManager.chatModules, key = { it.id }) { module ->
                val status = statuses[module.id] ?: ModelStatus.NotDownloaded
                ModelModuleCard(
                    module = module,
                    status = status,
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
                            if (ok) "فایل «${module.nameFa}» سالم و تاییدشده است."
                            else "فایل ناقص یا آسیب‌دیده است؛ لطفاً حذف و دوباره دانلود کنید."
                        )
                    },
                    onDeleteRequest = { pendingDeleteModule = module }
                )
            }

            // =================================================================
            // SECTION 3: AUXILIARY OFFLINE TOOLS (صدای شاردی، OCR، جستجوی معنایی)
            // =================================================================
            item {
                Spacer(modifier = Modifier.height(4.dp))
                ModelSectionHeader(
                    icon = Icons.Outlined.Tune,
                    title = "سایر ابزارهای آفلاین",
                    subtitle = "صدای شاردی (متن به گفتار)، خواندن عکس و جستجوی معنایی روی گوشی."
                )
            }

            items(modelManager.utilityModules, key = { it.id }) { module ->
                val status = statuses[module.id] ?: ModelStatus.NotDownloaded
                ModelModuleCard(
                    module = module,
                    status = status,
                    isSelectableGroup = false,
                    isActiveSelected = false,
                    onSelectActive = {},
                    onDownload = { requestDownload(module) },
                    onPause = { modelManager.pauseDownload(module.id) },
                    onVerify = {
                        val ok = modelManager.verifyModelIntegrity(module.id)
                        onShowMessage(
                            if (ok) "فایل «${module.nameFa}» سالم و تاییدشده است."
                            else "فایل ناقص یا آسیب‌دیده است؛ لطفاً حذف و دوباره دانلود کنید."
                        )
                    },
                    onDeleteRequest = { pendingDeleteModule = module }
                )
            }
        }
    }

    // High-RAM Warning Dialog (for Heavy 574 MB ASR and Accurate 2.4 GB Chat)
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
                ) {
                    Text("شروع دانلود")
                }
            },
            dismissButton = {
                ShardyTextButton(onClick = { pendingWarningModule = null }) {
                    Text("انصراف")
                }
            }
        )
    }

    // Delete Confirmation Dialog
    pendingDeleteModule?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteModule = null },
            title = { Text("حذف ${target.nameFa}") },
            text = {
                Text("فایل‌های ذخیره‌شده این بسته از حافظه گوشی پاک می‌شوند. در صورت نیاز هر زمان می‌توانید دوباره آن را دانلود کنید.")
            },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        modelManager.deleteModel(target.id)
                        pendingDeleteModule = null
                        onShowMessage("بسته «${target.nameFa}» از گوشی حذف شد.")
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.statusErrorText)
                ) {
                    Text("حذف فایل‌ها", color = extended.statusErrorText)
                }
            },
            dismissButton = {
                ShardyTextButton(onClick = { pendingDeleteModule = null }) { Text("انصراف") }
            }
        )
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ModelSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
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
    isSelectableGroup: Boolean,
    isActiveSelected: Boolean,
    onSelectActive: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onVerify: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val extended = LocalExtendedColors.current
    val isReady = status is ModelStatus.Ready
    val isDownloading = status is ModelStatus.Downloading || status is ModelStatus.Extracting

    ModernCard(highlightBorder = isActiveSelected || isDownloading) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header: Icon + Name + Status badge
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
                                (if (isActiveSelected) MaterialTheme.colorScheme.primary
                                else if (isReady) StatusSuccess
                                else MaterialTheme.colorScheme.secondary).copy(alpha = 0.14f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isActiveSelected) Icons.Outlined.CheckCircle
                            else if (module.requiresHighRamWarning) Icons.Outlined.Memory
                            else Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = if (isActiveSelected) MaterialTheme.colorScheme.primary
                            else if (isReady) extended.statusSuccessText
                            else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = module.nameFa,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = module.subtitleFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))

                when {
                    isActiveSelected -> StatusPill(
                        text = "فعال",
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    status is ModelStatus.Ready -> StatusPill(
                        text = "دانلودشده",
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
                        text = if (module.isDefaultInGroup) "پیش‌فرض" else module.shortTierFa.ifBlank { "دانلود" },
                        containerColor = extended.surfaceHighlight,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // One-sentence Persian usage description
            Text(
                text = module.descriptionFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Compact Spec Chips: Size, RAM, Speed, Accuracy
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

            // Status-specific progress / error / disk usage
            when (status) {
                is ModelStatus.Ready -> {
                    Text(
                        text = "فضای اشغال‌شده: ${PersianFormat.bytes(status.diskBytes)} • سالم و آماده اجرا",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.statusSuccessText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                is ModelStatus.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            val speedPart = if (status.bytesPerSecond > 0L) {
                                " • ${PersianFormat.speed(status.bytesPerSecond)}"
                            } else ""
                            Text(
                                text = "${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)}$speedPart",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "متوقف‌شده در ${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)} — ادامه از همین نقطه",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.statusWarningText
                        )
                    }
                }
                is ModelStatus.Extracting -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShardyMorphLoadingIndicator(size = 20.dp, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "در حال بررسی سلامت و آماده‌سازی فایل...",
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
                        text = "دانلود بسته (${PersianFormat.bytes(module.downloadSizeBytes)})",
                        icon = Icons.Outlined.CloudDownload,
                        onClick = onDownload,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is ModelStatus.Downloading -> {
                    OutlinedButton(
                        onClick = onPause,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("توقف موقت", maxLines = 1)
                    }
                }
                is ModelStatus.Paused -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GradientActionButton(
                            text = "ادامه دانلود",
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
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = extended.statusErrorText)
                        }
                    }
                }
                is ModelStatus.Error -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GradientActionButton(
                            text = if (status.downloadedBytes > 0L) "ادامه دانلود" else "تلاش دوباره",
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
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = extended.statusErrorText)
                        }
                    }
                }
                is ModelStatus.Ready -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isSelectableGroup && !isActiveSelected) {
                            FilledTonalButton(
                                onClick = onSelectActive,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("انتخاب به‌عنوان مدل فعال", maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onVerify,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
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
                                Text("حذف", color = extended.statusErrorText, maxLines = 1)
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
