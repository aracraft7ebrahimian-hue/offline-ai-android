package com.offlineai.app.ui.screens.home

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlineai.app.R
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.model.modules.OfflineOcrModelModule
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.SemanticEmbeddingModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import com.offlineai.app.ui.components.FloatingVoiceToggleCard
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandGradientDiagonal
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning

@Composable
fun HomeScreen(
    modelManager: ModelManager,
    tokenStore: SecureTokenStore,
    onOpenRecord: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenChatOffline: () -> Unit,
    onOpenChatOnline: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenTranslate: () -> Unit,
    onOpenSmartNote: () -> Unit,
    onOpenSubtitle: () -> Unit,
    onOpenOcr: () -> Unit,
    onOpenTextTools: () -> Unit,
    onOpenTts: () -> Unit,
    onOpenSemanticSearch: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenTokenSetup: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val statuses by modelManager.statuses.collectAsState()
    val hasToken by tokenStore.hasTokenFlow.collectAsState()

    val isAsrReady = statuses[PersianAsrModelModule.id] is ModelStatus.Ready &&
        statuses[SileroVadModelModule.id] is ModelStatus.Ready
    val isChatReady = statuses[OfflineChatModelModule.id] is ModelStatus.Ready
    val isOcrReady = statuses[OfflineOcrModelModule.id] is ModelStatus.Ready
    val isEmbReady = statuses[SemanticEmbeddingModelModule.id] is ModelStatus.Ready

    val extended = LocalExtendedColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header with Official Shardy Logo + Quick Models & Token buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.shardy_logo),
                    contentDescription = "لوگوی Shardy",
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(15.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppConfig.APP_BRAND_EN,
                        style = MaterialTheme.typography.headlineMedium.copy(brush = BrandGradientDiagonal)
                    )
                    Text(
                        text = AppConfig.APP_TAGLINE_FA,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenTokenSetup,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(extended.surfaceElevated)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = "توکن شاردی",
                        tint = if (hasToken) StatusSuccess else BrandViolet,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = onOpenModels,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(extended.surfaceElevated)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Memory,
                        contentDescription = "مدیریت مدل‌ها",
                        tint = BrandCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Concise Transparent Privacy Banner
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                BrandTurquoise.copy(alpha = if (extended.isDark) 0.12f else 0.14f),
                                BrandViolet.copy(alpha = if (extended.isDark) 0.12f else 0.10f)
                            )
                        )
                    )
                    .border(1.dp, BrandCyan.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = BrandTurquoise, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "بخش آفلاین شاردی هیچ داده‌ای بیرون نمی‌فرستد؛ بخش آنلاین فقط با توکن خودتان و با اطلاع شما کار می‌کند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // 1. Speech-to-Text Card (Live Record + Audio File)
        item {
            ModernCard(highlightBorder = true, contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FeatureIconBadge(Icons.Outlined.GraphicEq, BrandTurquoise)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("تبدیل صدا به متن", style = MaterialTheme.typography.titleLarge)
                                Text("ضبط زنده و فایل صوتی فارسی با تایم‌استمپ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        ReadinessBadge(ready = isAsrReady, readyText = "آماده", notReadyText = "نیاز به دانلود")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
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
                                .clickable(onClick = onOpenFile),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.AudioFile, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فایل صوتی", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }
        }

        // 1B. Floating Offline Voice-to-Text Icon Toggle
        item {
            FloatingVoiceToggleCard(
                modelManager = modelManager,
                onOpenModels = onOpenModels,
                onShowMessage = onShowMessage
            )
        }

        // 2 & 3. Offline Chat & Online Chat Cards
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                HomeCapabilityTile(
                    title = "شاردی آفلاین",
                    subtitle = "چت فارسی روی گوشی",
                    icon = Icons.Outlined.CloudOff,
                    accent = BrandTurquoise,
                    ready = isChatReady,
                    readyLabel = "مدل آماده",
                    notReadyLabel = "دانلود مدل",
                    onClick = onOpenChatOffline,
                    modifier = Modifier.weight(1f)
                )
                HomeCapabilityTile(
                    title = "شاردی آنلاین",
                    subtitle = "چت با توکن شخصی",
                    icon = Icons.Outlined.Language,
                    accent = BrandViolet,
                    ready = hasToken,
                    readyLabel = "توکن فعال",
                    notReadyLabel = "ورود توکن",
                    onClick = onOpenChatOnline,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Offline Agents Hero Card
        item {
            HomeWideCapabilityCard(
                title = "ایجنت آفلاین شاردی",
                subtitle = "ایجنت یادداشت، ایجنت متن، ایجنت فایل و گزارش روزانه به‌صورت مرحله‌به‌مرحله",
                icon = Icons.Outlined.AutoAwesome,
                accent = BrandViolet,
                ready = isChatReady,
                readyLabel = "۴ ایجنت آماده",
                notReadyLabel = "نیاز به هسته آفلاین",
                onClick = onOpenAgent
            )
        }

        // 5 & 6. Translate & Smart Voice Note
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                HomeCapabilityTile(
                    title = "ترجمه آفلاین",
                    subtitle = "فارسی ↔ انگلیسی",
                    icon = Icons.Outlined.Translate,
                    accent = BrandCyan,
                    ready = isChatReady,
                    readyLabel = "آماده",
                    notReadyLabel = "نیاز به مدل",
                    onClick = onOpenTranslate,
                    modifier = Modifier.weight(1f)
                )
                HomeCapabilityTile(
                    title = "یادداشت هوشمند",
                    subtitle = "صدا + عنوان و خلاصه",
                    icon = Icons.Outlined.EditNote,
                    accent = BrandTurquoise,
                    ready = isAsrReady,
                    readyLabel = "آماده",
                    notReadyLabel = "نیاز به صدا",
                    onClick = onOpenSmartNote,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 7 & 8. Video Subtitles & Photo OCR
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                HomeCapabilityTile(
                    title = "زیرنویس ویدیو",
                    subtitle = "خروجی فایل SRT",
                    icon = Icons.Outlined.Subtitles,
                    accent = BrandViolet,
                    ready = isAsrReady,
                    readyLabel = "آماده",
                    notReadyLabel = "نیاز به صدا",
                    onClick = onOpenSubtitle,
                    modifier = Modifier.weight(1f)
                )
                HomeCapabilityTile(
                    title = "عکس به متن (OCR)",
                    subtitle = "فارسی و انگلیسی",
                    icon = Icons.Outlined.DocumentScanner,
                    accent = BrandCyan,
                    ready = isOcrReady,
                    readyLabel = "آماده",
                    notReadyLabel = "۴٫۳ مگابایت",
                    onClick = onOpenOcr,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 9. Text Summary/Polish + TTS + Semantic Search quick row
        item {
            HomeWideCapabilityCard(
                title = "خلاصه‌سازی و اصلاح متن",
                subtitle = "خلاصه کوتاه، خلاصه مفصل و متن ویرایش‌شده بدون اطلاعات جعلی",
                icon = Icons.Outlined.AutoFixHigh,
                accent = BrandCyan,
                ready = isChatReady,
                readyLabel = "آماده",
                notReadyLabel = "نیاز به هسته آفلاین",
                onClick = onOpenTextTools
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                HomeCapabilityTile(
                    title = "متن به صدا",
                    subtitle = "خواندن فارسی + سرعت",
                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    accent = BrandTurquoise,
                    ready = true,
                    readyLabel = "آماده",
                    notReadyLabel = "",
                    onClick = onOpenTts,
                    modifier = Modifier.weight(1f)
                )
                HomeCapabilityTile(
                    title = "جستجوی معنایی",
                    subtitle = "جستجو در کل تاریخچه",
                    icon = Icons.Outlined.Search,
                    accent = BrandViolet,
                    ready = isEmbReady,
                    readyLabel = "هوشمند عمیق",
                    notReadyLabel = "آماده / ۱۲۵ مگ",
                    onClick = onOpenSemanticSearch,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun FeatureIconBadge(icon: ImageVector, color: Color) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(23.dp))
    }
}

@Composable
private fun ReadinessBadge(ready: Boolean, readyText: String, notReadyText: String) {
    StatusPill(
        text = if (ready) readyText else notReadyText,
        containerColor = if (ready) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.16f),
        contentColor = if (ready) StatusSuccess else StatusWarning
    )
}

@Composable
private fun HomeCapabilityTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    ready: Boolean,
    readyLabel: String,
    notReadyLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModernCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(15.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                FeatureIconBadge(icon, accent)
                ReadinessBadge(ready, readyLabel, notReadyLabel)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeWideCapabilityCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    ready: Boolean,
    readyLabel: String,
    notReadyLabel: String,
    onClick: () -> Unit
) {
    ModernCard(onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeatureIconBadge(icon, accent)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    ReadinessBadge(ready, readyLabel, notReadyLabel)
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
