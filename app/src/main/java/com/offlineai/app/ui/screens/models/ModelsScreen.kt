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
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    connectivityObserver: ConnectivityObserver
) {
    val statuses by modelManager.statuses.collectAsState()
    val totalOccupiedBytes by modelManager.totalOccupiedBytes.collectAsState()
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())
    var pendingDeleteModule by remember { mutableStateOf<AiModelModule?>(null) }

    val readyCount = statuses.values.count { it is ModelStatus.Ready }
    val allAsrReady = modelManager.isPersianAsrReady()

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "مدیریت مدل‌ها",
            subtitle = "دانلود، ادامه و حذف مدل‌های آفلاین هوش مصنوعی"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Storage Summary Card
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
                            Icon(
                                imageVector = Icons.Outlined.Storage,
                                contentDescription = null,
                                tint = BrandTurquoise,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "فضای اشغال‌شده مدل‌ها",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = PersianFormat.bytes(totalOccupiedBytes),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${PersianFormat.number(readyCount)} مدل آماده اجرا روی حافظه داخلی",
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
                            Icon(
                                imageVector = Icons.Outlined.WifiOff,
                                contentDescription = null,
                                tint = StatusWarning,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "اتصال اینترنت قطع است. مدل‌های دانلودشده بدون اینترنت کار می‌کنند؛ فقط برای دریافت مدل جدید به اینترنت نیاز است.",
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
                        text = "دانلود هم‌زمان مدل‌های گفتار فارسی (TinyASR + VAD)",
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
            text = {
                Text("فایل این مدل از حافظه داخلی گوشی پاک می‌شود. هر زمان بخواهید می‌توانید دوباره آن را دانلود کنید.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        modelManager.deleteModel(target.id)
                        pendingDeleteModule = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) {
                    Text("حذف مدل")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteModule = null }) {
                    Text("انصراف")
                }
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BrandCyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Memory,
                            contentDescription = null,
                            tint = BrandCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = module.nameFa,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = module.capability.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.textMuted
                        )
                    }
                }

                when (status) {
                    is ModelStatus.ComingSoon -> ComingSoonPill()
                    is ModelStatus.Ready -> StatusPill(
                        text = "آماده استفاده",
                        containerColor = StatusSuccess.copy(alpha = 0.16f),
                        contentColor = StatusSuccess
                    )
                    is ModelStatus.Downloading -> StatusPill(
                        text = "در حال دانلود",
                        containerColor = BrandCyan.copy(alpha = 0.18f),
                        contentColor = BrandCyan
                    )
                    is ModelStatus.Extracting -> StatusPill(
                        text = "در حال استخراج",
                        containerColor = BrandViolet.copy(alpha = 0.18f),
                        contentColor = BrandViolet
                    )
                    is ModelStatus.Paused -> StatusPill(
                        text = "متوقف‌شده",
                        containerColor = StatusWarning.copy(alpha = 0.18f),
                        contentColor = StatusWarning
                    )
                    is ModelStatus.Error -> StatusPill(
                        text = "خطا در دانلود",
                        containerColor = StatusError.copy(alpha = 0.16f),
                        contentColor = StatusError
                    )
                    ModelStatus.NotDownloaded -> StatusPill(
                        text = "دانلود نشده",
                        containerColor = extended.surfaceElevated,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = module.descriptionFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!module.isComingSoon) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "حجم دانلود: ${PersianFormat.bytes(module.downloadSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.textMuted
                    )
                    if (status is ModelStatus.Ready) {
                        Text(
                            text = "فضای اشغال‌شده: ${PersianFormat.bytes(status.diskBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusSuccess
                        )
                    }
                }
            }

            // Progress area for downloading / paused / extracting / error with partial bytes
            val progressInfo: Triple<Float, String, Boolean>? = when (status) {
                is ModelStatus.Downloading -> Triple(
                    status.progress,
                    "${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)}",
                    false
                )
                is ModelStatus.Paused -> Triple(
                    status.progress,
                    "ذخیره‌شده: ${PersianFormat.bytes(status.downloadedBytes)} از ${PersianFormat.bytes(status.totalBytes)} (ادامه از همین‌جا)",
                    false
                )
                is ModelStatus.Extracting -> Triple(
                    1f,
                    "در حال استخراج فایل فشرده به حافظه داخلی...",
                    true
                )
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
                                color = BrandCyan,
                                trackColor = extended.surfaceHighlight
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = caption,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!indeterminate) {
                                Text(
                                    text = PersianFormat.percent(pct),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = BrandCyan
                                )
                            }
                        }
                    }
                }
            }

            if (status is ModelStatus.Error) {
                Text(
                    text = status.messageFa,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusError
                )
            }

            // Action Buttons
            if (!module.isComingSoon) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (status) {
                        ModelStatus.NotDownloaded -> {
                            GradientActionButton(
                                text = "دانلود مدل",
                                icon = Icons.Outlined.CloudDownload,
                                onClick = onDownloadOrResume,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        is ModelStatus.Downloading -> {
                            OutlinedButton(
                                onClick = onPause,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("توقف موقت (با قابلیت ادامه)")
                            }
                        }
                        is ModelStatus.Paused, is ModelStatus.Error -> {
                            val hasPartial = (status is ModelStatus.Paused && status.downloadedBytes > 0L) ||
                                (status is ModelStatus.Error && status.downloadedBytes > 0L)
                            GradientActionButton(
                                text = if (hasPartial) "ادامه دانلود" else "تلاش مجدد",
                                icon = Icons.Outlined.PlayArrow,
                                onClick = onDownloadOrResume,
                                modifier = Modifier.weight(1f)
                            )
                            if (hasPartial) {
                                OutlinedButton(
                                    onClick = onRequestDelete,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف")
                                }
                            }
                        }
                        is ModelStatus.Extracting -> {
                            // Busy extracting; keep UI clean and non-blocking
                        }
                        is ModelStatus.Ready -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = StatusSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "نصب‌شده روی دستگاه",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StatusSuccess
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRequestDelete,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("حذف")
                                }
                            }
                        }
                        ModelStatus.ComingSoon -> Unit
                    }
                }
            }
        }
    }
}
