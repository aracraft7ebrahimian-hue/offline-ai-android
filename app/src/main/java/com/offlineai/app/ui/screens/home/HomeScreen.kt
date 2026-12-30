package com.offlineai.app.ui.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlineai.app.R
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.UserPreferences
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

private val AccentEmerald = Color(0xFF10B981)
private val AccentSky = Color(0xFF0EA5E9)
private val AccentIndigo = Color(0xFF6366F1)
private val AccentAmber = Color(0xFFF59E0B)
private val AccentPink = Color(0xFFEC4899)
private val AccentTeal = Color(0xFF14B8A6)
private val AccentPurple = Color(0xFFA855F7)

@Composable
fun HomeScreen(
    modelManager: ModelManager,
    tokenStore: SecureTokenStore,
    preferencesRepository: PreferencesRepository,
    onOpenRecord: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenChatOffline: () -> Unit,
    onOpenChatOnline: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenMinecraftSkin: () -> Unit,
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
    val hasPersonalToken by tokenStore.hasTokenFlow.collectAsState()
    val prefs by preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences())

    val isAsrReady = statuses[PersianAsrModelModule.id] is ModelStatus.Ready &&
        statuses[SileroVadModelModule.id] is ModelStatus.Ready
    val isChatReady = statuses[OfflineChatModelModule.id] is ModelStatus.Ready
    val isOcrReady = statuses[OfflineOcrModelModule.id] is ModelStatus.Ready
    val isEmbReady = statuses[SemanticEmbeddingModelModule.id] is ModelStatus.Ready
    val readyModulesCount = statuses.values.count { it is ModelStatus.Ready }

    val extended = LocalExtendedColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Creative Brand Header with Logo, Tagline, Live Status & Quick Start
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                BrandTurquoise.copy(alpha = if (extended.isDark) 0.14f else 0.12f),
                                BrandViolet.copy(alpha = if (extended.isDark) 0.18f else 0.10f)
                            )
                        )
                    )
                    .border(1.dp, BrandCyan.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF051433))
                                .border(1.5.dp, BrandCyan.copy(alpha = 0.55f), CircleShape)
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(R.drawable.shardy_logo_circle),
                                contentDescription = "لوگوی Shardy",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppConfig.APP_BRAND_EN,
                                style = MaterialTheme.typography.headlineMedium.copy(brush = BrandGradientDiagonal),
                                maxLines = 1
                            )
                            Text(
                                text = AppConfig.APP_TAGLINE_FA,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        IconButton(
                            onClick = onOpenTokenSetup,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = "توکن شخصی",
                                tint = if (hasPersonalToken) StatusSuccess else BrandViolet,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onOpenModels,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Memory,
                                contentDescription = "مدیریت مدل‌ها",
                                tint = BrandCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = "${PersianFormat.number(readyModulesCount)} مدل آماده",
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            contentColor = if (readyModulesCount > 0) StatusSuccess else StatusWarning
                        )
                        StatusPill(
                            text = if (hasPersonalToken) "آنلاین (توکن شخصی)" else "آنلاین آماده",
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            contentColor = BrandViolet
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(BrandGradientDiagonal)
                                .clickable(onClick = if (isChatReady) onOpenChatOffline else onOpenChatOnline)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "گفتگوی سریع",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF04121F),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 2. Concise Privacy Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, extended.cardBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = BrandTurquoise, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "بخش آفلاین هیچ داده‌ای بیرون نمی‌فرستد؛ بخش آنلاین فقط هنگام استفاده از چت آنلاین فعال است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. HERO CARD A: Shardy Chat (Offline + Online)
        item {
            ModernCard(highlightBorder = true, contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FeatureIconBadge(Icons.Outlined.Forum, BrandViolet)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("چت هوشمند شاردی", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                            Text(
                                "پاسخ جریانی فارسی، ورودی صوتی و خوانش با صدا",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        ReadinessBadge(
                            ready = isChatReady,
                            readyText = "آفلاین آماده",
                            notReadyText = "آنلاین آماده"
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        GradientActionButton(
                            text = "شاردی آفلاین",
                            icon = Icons.Outlined.CloudOff,
                            onClick = onOpenChatOffline,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onOpenChatOnline,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Icon(Icons.Outlined.Language, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("شاردی آنلاین", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 4. HERO CARD B: Offline Persian Speech-to-Text with Visual Waveform Strip
        item {
            ModernCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FeatureIconBadge(Icons.Outlined.GraphicEq, BrandTurquoise)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تبدیل صدا به متن", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                            Text(
                                "ضبط زنده و فایل صوتی فارسی با تایم‌استمپ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        ReadinessBadge(ready = isAsrReady, readyText = "آماده", notReadyText = "دانلود")
                    }

                    // Decorative mini waveform bar ribbon giving signature visual identity
                    HomeDecorativeWaveStrip()

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        GradientActionButton(
                            text = "ضبط زنده",
                            icon = Icons.Outlined.Mic,
                            onClick = onOpenRecord,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onOpenFile,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Icon(Icons.Outlined.AudioFile, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("فایل صوتی", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 5. HERO CARD C: Floating Offline Voice-to-Text Icon
        item {
            FloatingVoiceToggleCard(
                modelManager = modelManager,
                deliveryMode = prefs.floatingSettings.deliveryMode,
                onOpenModels = onOpenModels,
                onShowMessage = onShowMessage
            )
        }

        // Section Header for Secondary Capabilities Grid
        item {
            Text(
                text = "ابزارها و قابلیت‌های هوشمند",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // Grid Row 1: Offline Agents & Minecraft Skin Generator (equal width & height!)
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
            ) {
                HomeGridTile(
                    title = "ایجنت آفلاین",
                    subtitle = "۴ ایجنت مرحله‌به‌مرحله",
                    icon = Icons.Outlined.AutoAwesome,
                    accent = BrandViolet,
                    ready = isChatReady,
                    readyLabel = "آماده",
                    notReadyLabel = "نیاز به مدل",
                    onClick = onOpenAgent,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                HomeGridTile(
                    title = "اسکین ماینکرفت",
                    subtitle = "ساخت PNG ۶۴×۶۴",
                    icon = Icons.Outlined.GridView,
                    accent = AccentEmerald,
                    ready = true,
                    readyLabel = "آفلاین",
                    notReadyLabel = "",
                    onClick = onOpenMinecraftSkin,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // Grid Row 2: Translate & Smart Voice Note
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
            ) {
                HomeGridTile(
                    title = "ترجمه آفلاین",
                    subtitle = "متن، صدا و عکس",
                    icon = Icons.Outlined.Translate,
                    accent = AccentSky,
                    ready = isChatReady,
                    readyLabel = "آماده",
                    notReadyLabel = "نیاز به مدل",
                    onClick = onOpenTranslate,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                HomeGridTile(
                    title = "یادداشت هوشمند",
                    subtitle = "صدا با عنوان و خلاصه",
                    icon = Icons.Outlined.EditNote,
                    accent = BrandTurquoise,
                    ready = isAsrReady,
                    readyLabel = "آماده",
                    notReadyLabel = "نیاز به صدا",
                    onClick = onOpenSmartNote,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // Grid Row 3: Video Subtitles & Photo OCR
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
            ) {
                HomeGridTile(
                    title = "زیرنویس ویدیو",
                    subtitle = "خروجی فایل SRT",
                    icon = Icons.Outlined.Subtitles,
                    accent = AccentIndigo,
                    ready = isAsrReady,
                    readyLabel = "آماده",
                    notReadyLabel = "نیاز به صدا",
                    onClick = onOpenSubtitle,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                HomeGridTile(
                    title = "عکس به متن",
                    subtitle = "OCR فارسی و انگلیسی",
                    icon = Icons.Outlined.DocumentScanner,
                    accent = AccentAmber,
                    ready = isOcrReady,
                    readyLabel = "آماده",
                    notReadyLabel = "۴٫۳ مگ",
                    onClick = onOpenOcr,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // Grid Row 4: Text Summary/Polish & Persian TTS
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
            ) {
                HomeGridTile(
                    title = "خلاصه و اصلاح",
                    subtitle = "سه خروجی مجزا",
                    icon = Icons.Outlined.AutoFixHigh,
                    accent = AccentPink,
                    ready = isChatReady,
                    readyLabel = "آماده",
                    notReadyLabel = "نیاز به مدل",
                    onClick = onOpenTextTools,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                HomeGridTile(
                    title = "متن به صدا",
                    subtitle = "خواندن فارسی + سرعت",
                    icon = Icons.Outlined.RecordVoiceOver,
                    accent = AccentTeal,
                    ready = true,
                    readyLabel = "آماده",
                    notReadyLabel = "",
                    onClick = onOpenTts,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // Compact Full-Width Semantic Search Row
        item {
            ModernCard(onClick = onOpenSemanticSearch, contentPadding = PaddingValues(15.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeatureIconBadge(Icons.Outlined.ManageSearch, AccentPurple)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("جستجوی معنایی در تاریخچه", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            "یافتن صداها، چت‌ها، یادداشت‌ها و عکس‌ها بر اساس معنی",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    ReadinessBadge(ready = isEmbReady, readyText = "عمیق", notReadyText = "آماده")
                }
            }
        }
    }
}

@Composable
private fun HomeDecorativeWaveStrip() {
    val heights = floatArrayOf(0.24f, 0.48f, 0.78f, 0.42f, 0.92f, 0.58f, 0.34f, 0.84f, 0.64f, 0.40f, 0.74f, 0.50f, 0.88f, 0.38f, 0.62f, 0.28f, 0.52f, 0.76f, 0.44f, 0.26f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
    ) {
        val gap = 4.dp.toPx()
        val barW = ((size.width - gap * (heights.size - 1)) / heights.size).coerceAtLeast(3.dp.toPx())
        val cy = size.height / 2f
        val brush = Brush.horizontalGradient(listOf(BrandTurquoise, BrandCyan, BrandViolet))
        heights.forEachIndexed { i, frac ->
            val bh = (size.height * frac).coerceAtLeast(barW)
            drawRoundRect(
                brush = brush,
                topLeft = Offset(i * (barW + gap), cy - bh / 2f),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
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
private fun HomeGridTile(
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
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FeatureIconBadge(icon, accent)
                Spacer(modifier = Modifier.width(6.dp))
                ReadinessBadge(ready, readyLabel, notReadyLabel)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
