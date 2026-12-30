package com.offlineai.app.ui.screens.models

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import com.offlineai.app.ui.components.ShardyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.model.AiModelModule
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.ui.components.ComingSoonPill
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
import com.offlineai.app.ui.theme.StatusWarning

@Composable
fun ModelsScreen(
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val statuses by modelManager.statuses.collectAsState()
    val totalOccupiedBytes by modelManager.totalOccupiedBytes.collectAsState()
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())
    var pendingDeleteModule by remember { mutableStateOf<AiModelModule?>(null) }

    val readyCount = statuses.values.count { it is ModelStatus.Ready }
    val allAsrReady = modelManager.isPersianAsrReady()

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "مدیریت مدل‌های آفلاین",
            subtitle = "دانلود قابل ادامه و فضای اشغال‌شده",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ModernCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            BrandTurquoise.copy(alpha = 0.2f),
                                            BrandViolet.copy(alpha = 0.2f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Storage, contentDescription = null, tint = BrandTurquoise, modifier = Modifier.size(26.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("مجموع فضای اشغال‌شده مدل‌ها", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(PersianFormat.bytes(totalOccupiedBytes), style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "${PersianFormat.number(readyCount)} از ${PersianFormat.number(modelManager.modules.size)} بسته روی گوشی آماده است",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalExtendedColors.current.textMuted
                            )
                        }
                        StatusPill(
                            text = if (isOnline) "آنلاین" else "آفلاین",
                            containerColor = if (isOnline) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.16f),
                            contentColor = if (isOnline) StatusSuccess else StatusWarning
                        )
                    }
                }
            }

            if (!isOnline) {
                item {
                    ModernCard(contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "اینترنت قطع است. بسته‌های دانلودشده بدون اینترنت کار می‌کنند؛ فقط برای دریافت بسته جدید اینترنت لازم است.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (!allAsrReady) {
                item {
                    GradientActionButton(
                        text = "دانلود بسته صدای فارسی (~۳۶ مگابایت)",
                        icon = Icons.Outlined.CloudDownload,
                        onClick = { modelManager.downloadAllAsrModels() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            items(modelManager.modules, key = { it.id }) { module ->
                val status = statuses[module.id] ?: ModelStatus.NotDownloaded
                ModelModuleCard(
                    module = module,
                    status = status,
                    onDownloadOrResume = { modelManager.startDownload(module.id) },
                    onPause = { modelManager.pauseDownload(module.id) },
                    onVerify = {
                        val ok = modelManager.verifyModelIntegrity(module.id)
                        onShowMessage(
                            if (ok) "فایل‌های «${module.nameFa}» سالم و آماده اجرا هستند."
                            else "فایل این مدل ناقص یا آسیب‌دیده است؛ لطفاً حذف و دوباره دانلود کنید."
                        )
                    },
                    onRequestDelete = { pendingDeleteModule = module }
                )
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }

    pendingDeleteModule?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteModule = null },
            title = { Text("حذف ${target.nameFa}؟") },
            text = { Text("فایل این بسته از حافظه داخلی گوشی پاک می‌شود. هر زمان بخواهید می‌توانید دوباره دانلود کنید.") },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        modelManager.deleteModel(target.id)
                        pendingDeleteModule = null
                        onShowMessage("بسته انتخاب‌شده حذف شد.")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) { Text("حذف") }
            },
            dismissButton = {
                ShardyTextButton(onClick = { pendingDeleteModule = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun ModelModuleCard(
    module: AiModelModule,
    status: ModelStatus,
    onDownloadOrResume: () -> Unit,
    onPause: () -> Unit,
    onVerify: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val extended = LocalExtendedColors.current

    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BrandCyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Memory, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(module.nameFa, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(module.capability.titleFa, style = MaterialTheme.typography.labelSmall, color = extended.textMuted, maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))

                when (status) {
                    is ModelStatus.ComingSoon -> ComingSoonPill()
                    is ModelStatus.Ready -> StatusPill("آماده", StatusSuccess.copy(alpha = 0.16f), StatusSuccess)
                    is ModelStatus.Downloading -> StatusPill("در حال دانلود", BrandCyan.copy(alpha = 0.18f), BrandCyan)
                    is ModelStatus.Extracting -> StatusPill("استخراج", BrandViolet.copy(alpha = 0.18f), BrandViolet)
                    is ModelStatus.Paused -> StatusPill("متوقف", StatusWarning.copy(alpha = 0.18f), StatusWarning)
                    is ModelStatus.Error -> StatusPill("نیاز به بررسی", StatusError.copy(alpha = 0.16f), StatusError)
                    ModelStatus.NotDownloaded -> StatusPill("دانلود نشده", extended.surfaceElevated, MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Text(module.descriptionFa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("حجم دانلود: ${PersianFormat.bytes(module.downloadSizeBytes)}", style = MaterialTheme.typography.labelSmall, color = extended.textMuted)
                if (status is ModelStatus.Ready) {
                    Text("فضای اشغال‌شده: ${PersianFormat.bytes(status.diskBytes)}", style = MaterialTheme.typography.labelSmall, color = LocalExtendedColors.current.statusSuccessText)
                }
            }

            val progressInfo: Triple<Float, String, Boolean>? = when (status) {
                is ModelStatus.Downloading -> Triple(
                    status.progress,
                    buildString {
                        append("${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)}")
                        if (status.bytesPerSecond > 0L) append(" • ${PersianFormat.speed(status.bytesPerSecond)}")
                    },
                    false
                )
                is ModelStatus.Paused -> Triple(
                    status.progress,
                    "ذخیره‌شده: ${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)} (ادامه از همین نقطه)",
                    false
                )
                is ModelStatus.Extracting -> Triple(1f, "در حال استخراج و بررسی سلامت فایل...", true)
                is ModelStatus.Error -> if (status.downloadedBytes > 0L && status.totalBytes > 0L) {
                    Triple(
                        (status.downloadedBytes.toFloat() / status.totalBytes).coerceIn(0f, 1f),
                        "دانلود شده: ${PersianFormat.bytes(status.downloadedBytes)} — از همین‌جا ادامه می‌یابد",
                        false
                    )
                } else null
                else -> null
            }

            AnimatedVisibility(visible = progressInfo != null) {
                progressInfo?.let { (pct, caption, indeterminate) ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (indeterminate) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                color = BrandViolet,
                                trackColor = extended.surfaceHighlight
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = extended.surfaceHighlight
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!indeterminate) {
                                Text(PersianFormat.percent(pct), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            if (status is ModelStatus.Error) {
                Text(status.messageFa, style = MaterialTheme.typography.bodySmall, color = LocalExtendedColors.current.statusErrorText)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (status) {
                    ModelStatus.NotDownloaded -> {
                        GradientActionButton(
                            text = "دانلود بسته",
                            icon = Icons.Outlined.CloudDownload,
                            onClick = onDownloadOrResume,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    is ModelStatus.Downloading -> {
                        OutlinedButton(onClick = onPause, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("توقف موقت (با قابلیت ادامه)")
                        }
                    }
                    is ModelStatus.Paused, is ModelStatus.Error -> {
                        val hasPartial = (status is ModelStatus.Paused && status.downloadedBytes > 0L) ||
                            (status is ModelStatus.Error && status.downloadedBytes > 0L)
                        GradientActionButton(
                            text = if (hasPartial) "ادامه دانلود" else "دانلود مجدد",
                            icon = Icons.Outlined.PlayArrow,
                            onClick = onDownloadOrResume,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onRequestDelete,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف")
                        }
                    }
                    is ModelStatus.Extracting -> Unit
                    is ModelStatus.Ready -> {
                        OutlinedButton(
                            onClick = onVerify,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("بررسی سلامت")
                        }
                        OutlinedButton(
                            onClick = onRequestDelete,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف")
                        }
                    }
                    ModelStatus.ComingSoon -> Unit
                }
            }
        }
    }
}
