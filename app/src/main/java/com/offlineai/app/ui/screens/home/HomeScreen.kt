package com.offlineai.app.ui.screens.home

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
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import com.offlineai.app.ui.components.AsrModelsSetupCard
import com.offlineai.app.ui.components.ComingSoonPill
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModelsReadyChip
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PrivacyBanner
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandGradientDiagonal
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusSuccess

@Composable
fun HomeScreen(
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    onOpenRecord: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenModels: () -> Unit
) {
    val statuses by modelManager.statuses.collectAsState()
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())
    val isAsrReady = statuses[PersianAsrModelModule.id] is ModelStatus.Ready &&
        statuses[SileroVadModelModule.id] is ModelStatus.Ready
    val isChatReady = statuses[OfflineChatModelModule.id] is ModelStatus.Ready

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = AppConfig.APP_DISPLAY_NAME,
                        style = MaterialTheme.typography.displaySmall.copy(
                            brush = BrandGradientDiagonal
                        )
                    )
                    Text(
                        text = "هوش مصنوعی شخصی و آفلاین روی گوشی شما",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isAsrReady || isChatReady) {
                    ModelsReadyChip()
                }
            }
        }

        item {
            PrivacyBanner()
        }

        if (!isAsrReady) {
            item {
                AsrModelsSetupCard(
                    statuses = statuses,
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

        // Active Hero Capability Card 1: Speech to Text
        item {
            SpeechToTextHeroCard(
                isAsrReady = isAsrReady,
                onOpenRecord = onOpenRecord,
                onOpenFile = onOpenFile
            )
        }

        // Active Hero Capability Card 2: Offline Chat (Activated in v2.0!)
        item {
            OfflineChatHeroCard(
                isChatReady = isChatReady,
                onOpenChat = onOpenChat
            )
        }

        // Coming Soon Card: Text to Speech
        item {
            ComingSoonFeatureCard(
                title = "متن به صدا",
                description = "تبدیل متون فارسی به گفتار طبیعی با اجرای کامل مدل صوتی روی دستگاه شما.",
                icon = Icons.Outlined.RecordVoiceOver,
                accentColor = BrandTurquoise
            )
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun SpeechToTextHeroCard(
    isAsrReady: Boolean,
    onOpenRecord: () -> Unit,
    onOpenFile: () -> Unit
) {
    val extended = LocalExtendedColors.current
    ModernCard(
        highlightBorder = true,
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    BrandTurquoise.copy(alpha = 0.22f),
                                    BrandViolet.copy(alpha = 0.22f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = BrandTurquoise,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تبدیل صدا به متن",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "فارسی با نقطه‌گذاری و زمان‌بندی کلمات • موتور TinyASR",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "صدای خود را به‌صورت زنده ضبط کنید یا هر فایل صوتی از گوشی انتخاب کنید تا کاملاً آفلاین به متن فارسی دقیق تبدیل شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GradientActionButton(
                    text = "ضبط زنده",
                    icon = Icons.Outlined.Mic,
                    onClick = onOpenRecord,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(extended.surfaceElevated)
                        .border(1.dp, extended.cardBorder, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenFile)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.AudioFile,
                            contentDescription = null,
                            tint = BrandCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "فایل صوتی",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (!isAsrReady) {
                Text(
                    text = "نکته: برای شروع تبدیل صدا به متن، ابتدا مدل فارسی را از بخش بالا یا صفحه «مدل‌ها» دانلود کنید.",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textMuted
                )
            }
        }
    }
}

@Composable
private fun OfflineChatHeroCard(
    isChatReady: Boolean,
    onOpenChat: () -> Unit
) {
    ModernCard(
        highlightBorder = isChatReady,
        onClick = onOpenChat,
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    BrandViolet.copy(alpha = 0.24f),
                                    BrandCyan.copy(alpha = 0.22f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Forum,
                        contentDescription = null,
                        tint = BrandViolet,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "چت آفلاین",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = if (isChatReady) "آماده اجرا" else "جدید • Qwen3.5",
                            containerColor = if (isChatReady) StatusSuccess.copy(alpha = 0.16f) else BrandViolet.copy(alpha = 0.18f),
                            contentColor = if (isChatReady) StatusSuccess else BrandViolet
                        )
                    }
                    Text(
                        text = "مدل فارسی Qwen3.5-2B • موتور بومی llama.cpp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "گفتگوی هوشمند فارسی، خلاصه‌سازی و ویرایش متن کاملاً روی گوشی شما — با ورودی صوتی آفلاین و سازگار با گوشی‌های ۴ تا ۶ گیگابایت رم.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            GradientActionButton(
                text = if (isChatReady) "شروع چت آفلاین" else "راه‌اندازی و شروع چت",
                icon = Icons.Outlined.AutoAwesome,
                onClick = onOpenChat,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ComingSoonFeatureCard(
    title: String,
    description: String,
    icon: ImageVector,
    accentColor: Color
) {
    ModernCard(
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ComingSoonPill()
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
