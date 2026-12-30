package com.offlineai.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.Dp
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
import com.offlineai.app.model.modules.PersianTtsModelModule
import com.offlineai.app.model.modules.SemanticEmbeddingModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import com.offlineai.app.ui.components.FloatingVoiceToggleCard
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ShardyGlassHeroCard
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandBlue
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandGradientDiagonal
import com.offlineai.app.ui.theme.BrandMagenta
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning
import com.offlineai.app.ui.theme.expressiveClickable

private val AccentEmerald = Color(0xFF10B981)
private val AccentAmber = Color(0xFFF59E0B)

/**
 * Material 3 Expressive Bento Grid HomeScreen (DESIGN.md):
 * - Calm brand top bar over Dark Aurora backdrop (or clean daylight white/cream)
 * - 1 Glassmorphic Hero Tile for Shardy Chat (Offline + Online)
 * - Asymmetric Bento Grid tiles of varied sizes, radii, M3 surface container levels, and emphasis
 * - Zero uniform repetitive rectangles, zero emoji icons, zero wrapping badges, >=48dp touch targets
 */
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
    val isChatReady = modelManager.isOfflineChatReady()
    val isOcrReady = statuses[OfflineOcrModelModule.id] is ModelStatus.Ready
    val isEmbReady = statuses[SemanticEmbeddingModelModule.id] is ModelStatus.Ready
    val isTtsReady = statuses[PersianTtsModelModule.id] is ModelStatus.Ready
    val readyModulesCount = statuses.values.count { it is ModelStatus.Ready }

    val extended = LocalExtendedColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Calm Brand Header (No heavy box — lets Aurora backdrop shine)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, BrandCyan.copy(alpha = if (extended.isDark) 0.65f else 0.45f), CircleShape),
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
                        style = MaterialTheme.typography.headlineLarge.copy(
                            brush = if (extended.isDark) extended.accentBrush else Brush.horizontalGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.tertiary)
                            )
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "هوش مصنوعی آفلاین و آنلاین",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                // 48x48dp touch target rounded-square quick buttons
                IconButton(
                    onClick = onOpenModels,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Memory,
                        contentDescription = "مدیریت مدل‌ها",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = onOpenTokenSetup,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = "توکن شخصی",
                        tint = if (hasPersonalToken) extended.statusSuccessText else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 2. BENTO HERO TILE — Glassmorphic Shardy Chat (Offline + Online)
        item {
            ShardyGlassHeroCard(
                cornerRadius = 30.dp,
                contentPadding = PaddingValues(20.dp),
                onClick = if (isChatReady) onOpenChatOffline else onOpenChatOnline
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "گفتگو با شاردی",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "دستیار فارسی‌زبان، روان روی گوشی و آماده پاسخ‌گویی",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = if (isChatReady) "آفلاین آماده" else "آفلاین نیاز به دانلود",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = if (isChatReady) extended.statusSuccessText else extended.statusWarningText
                        )
                        StatusPill(
                            text = if (hasPersonalToken) "آنلاین (شخصی)" else "آنلاین آماده",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.secondary
                        )
                        if (readyModulesCount > 0) {
                            StatusPill(
                                text = "${PersianFormat.number(readyModulesCount)} بسته فعال",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GradientActionButton(
                            text = "شاردی آفلاین",
                            icon = Icons.Outlined.CloudOff,
                            onClick = onOpenChatOffline,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = onOpenChatOnline,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                        ) {
                            Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "شاردی آنلاین",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 3. ASYMMETRIC BENTO ROW 1: Tall Speech-to-Text Tile (1.28f) + Stacked Audio File & Smart Note (1f)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Tall Featured Voice Bento Tile
                BentoSurfaceTile(
                    modifier = Modifier
                        .weight(1.28f)
                        .fillMaxHeight(),
                    cornerRadius = 28.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                    onClick = onOpenRecord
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
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            StatusPill(
                                text = if (isAsrReady) "آماده" else "دانلود",
                                containerColor = if (isAsrReady) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.16f),
                                contentColor = if (isAsrReady) extended.statusSuccessText else extended.statusWarningText
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "صدا به متن",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "ضبط زنده فارسی با نقطه‌گذاری و زمان‌بندی",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        StylizedWaveBars(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp),
                            isDark = extended.isDark
                        )
                    }
                }

                // Stacked Pair Column: Smart Note + Audio File
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BentoCompactHorizontalTile(
                        title = "یادداشت",
                        subtitle = "صوتی و خلاصه",
                        icon = Icons.Outlined.EditNote,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        iconBg = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = onOpenSmartNote,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    BentoCompactHorizontalTile(
                        title = "فایل صوتی",
                        subtitle = "تبدیل فایل به متن",
                        icon = Icons.Outlined.AudioFile,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = onOpenFile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }

        // 4. BENTO WIDE INTERACTIVE TILE: Floating Voice-to-Text Overlay
        item {
            FloatingVoiceToggleCard(
                modelManager = modelManager,
                deliveryMode = prefs.floatingSettings.deliveryMode,
                visibilityMode = prefs.floatingSettings.visibilityMode,
                onOpenModels = onOpenModels,
                onShowMessage = onShowMessage
            )
        }

        // 5. ASYMMETRIC BENTO ROW 2: Wide Agents Tile (1.35f) + Featured Minecraft Skin Tile (1f)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoSurfaceTile(
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight(),
                    cornerRadius = 26.dp,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (extended.isDark) 0.55f else 0.72f),
                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.38f),
                    onClick = onOpenAgent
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
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.75f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            StatusPill(
                                text = "۴ ایجنت",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "ایجنت آفلاین",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "یادداشت، متن، فایل و گزارش روزانه مرحله‌به‌مرحله",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.86f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                BentoSurfaceTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    cornerRadius = 26.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    borderColor = AccentEmerald.copy(alpha = 0.42f),
                    onClick = onOpenMinecraftSkin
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
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AccentEmerald.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GridView,
                                    contentDescription = null,
                                    tint = extended.statusSuccessText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            StatusPill(
                                text = "۶۴×۶۴",
                                containerColor = AccentEmerald.copy(alpha = 0.16f),
                                contentColor = extended.statusSuccessText
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "اسکین ماینکرفت",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "توصیف و خروجی PNG",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 6. ASYMMETRIC BENTO ROW 3: Translation (1f) + Summarize & Subtitles Split (1.35f)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoSurfaceTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    cornerRadius = 24.dp,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (extended.isDark) 0.45f else 0.65f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                    onClick = onOpenTranslate
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.8f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "ترجمه آفلاین",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "فارسی و انگلیسی از متن، صدا و عکس",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BentoCompactHorizontalTile(
                        title = "خلاصه و اصلاح متن",
                        subtitle = "خلاصه کوتاه، مفصل و ویرایش‌شده",
                        icon = Icons.Outlined.AutoFixHigh,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        iconBg = AccentAmber.copy(alpha = 0.16f),
                        iconTint = extended.statusWarningText,
                        onClick = onOpenTextTools,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    BentoCompactHorizontalTile(
                        title = "زیرنویس ویدیو",
                        subtitle = "تبدیل آفلاین و خروجی SRT",
                        icon = Icons.Outlined.Subtitles,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        iconBg = BrandMagenta.copy(alpha = 0.16f),
                        iconTint = if (extended.isDark) BrandMagenta else MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenSubtitle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }

        // 7. BENTO DOCK ROW 4: 3-Column Utility Strip (OCR, TTS, Semantic Search)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BentoMiniDockTile(
                    title = "عکس به متن",
                    badge = if (isOcrReady) "آماده" else "دانلود",
                    badgeColor = if (isOcrReady) extended.statusSuccessText else extended.statusWarningText,
                    icon = Icons.Outlined.DocumentScanner,
                    iconTint = MaterialTheme.colorScheme.primary,
                    onClick = onOpenOcr,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                BentoMiniDockTile(
                    title = "صدای شاردی",
                    badge = if (isTtsReady) "آماده" else "دانلود",
                    badgeColor = if (isTtsReady) extended.statusSuccessText else extended.statusWarningText,
                    icon = Icons.Outlined.RecordVoiceOver,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    onClick = onOpenTts,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                BentoMiniDockTile(
                    title = "جستجو معنایی",
                    badge = if (isEmbReady) "پیشرفته" else "آماده",
                    badgeColor = MaterialTheme.colorScheme.tertiary,
                    icon = Icons.AutoMirrored.Outlined.ManageSearch,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    onClick = onOpenSemanticSearch,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // 8. Quiet Privacy Footer Strip
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, extended.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = extended.statusSuccessText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "بخش آفلاین شاردی هیچ داده‌ای از گوشی خارج نمی‌کند و در حالت هواپیما کامل کار می‌کند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoSurfaceTile(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    containerColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .clip(shape)
            .expressiveClickable(onClick = onClick),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun BentoCompactHorizontalTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .expressiveClickable(onClick = onClick),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BentoMiniDockTile(
    title: String,
    badge: String,
    badgeColor: Color,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .expressiveClickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            StatusPill(
                text = badge,
                containerColor = badgeColor.copy(alpha = 0.14f),
                contentColor = badgeColor
            )
        }
    }
}

@Composable
private fun StylizedWaveBars(
    modifier: Modifier = Modifier,
    isDark: Boolean
) {
    val startColor = MaterialTheme.colorScheme.primary
    val midColor = MaterialTheme.colorScheme.secondary
    val endColor = MaterialTheme.colorScheme.tertiary
    val heights = listOf(0.32f, 0.65f, 0.92f, 0.54f, 0.84f, 1.0f, 0.48f, 0.78f, 0.62f, 0.90f, 0.44f, 0.70f, 0.36f)
    Canvas(modifier = modifier) {
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (heights.size - 1)) / heights.size).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f
        val brush = Brush.horizontalGradient(
            if (isDark) listOf(startColor, midColor, endColor)
            else listOf(startColor, midColor, startColor.copy(alpha = 0.85f))
        )
        heights.forEachIndexed { idx, factor ->
            val h = (size.height * factor).coerceAtLeast(4.dp.toPx())
            drawRoundRect(
                brush = brush,
                topLeft = Offset(idx * (barWidth + gap), centerY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
