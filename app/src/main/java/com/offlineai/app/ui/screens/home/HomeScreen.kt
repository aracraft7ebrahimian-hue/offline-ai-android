package com.offlineai.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.R
import com.offlineai.app.core.i18n.shardyStrings
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.ShardyDesignStyle
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.model.ModelManager
import com.offlineai.app.ui.components.FloatingVoiceToggleCard
import com.offlineai.app.ui.components.ShardyAdaptivePrimaryControl
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning
import com.offlineai.app.ui.theme.expressiveClickable

private data class SecondaryTool(
    val title: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit
)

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
    onOpenMonitor: () -> Unit = {},
    onOpenTokenSetup: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    val strings = shardyStrings()
    val statuses by modelManager.statuses.collectAsState()
    val prefs by preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences())
    val isChatReady = modelManager.isOfflineChatReady()
    val isAsrReady = modelManager.isAnyAsrReady()
    val hasPersonalToken by tokenStore.hasTokenFlow.collectAsState()

    val secondaryTools = listOf(
        SecondaryTool(strings.featureFileTitle, Icons.Outlined.AudioFile, ext.sections.voice, onOpenFile),
        SecondaryTool(strings.featureNoteTitle, Icons.Outlined.EditNote, ext.sections.chat, onOpenSmartNote),
        SecondaryTool(strings.featureTtsTitle, Icons.Outlined.RecordVoiceOver, ext.sections.tts, onOpenTts),
        SecondaryTool(strings.featureSubtitleTitle, Icons.Outlined.Subtitles, ext.sections.translate, onOpenSubtitle),
        SecondaryTool(strings.featureSummaryTitle, Icons.Outlined.AutoFixHigh, ext.sections.ocr, onOpenTextTools),
        SecondaryTool(strings.featureMonitorTitle, Icons.Outlined.MonitorHeart, ext.sections.monitor, onOpenMonitor)
    )

    when (ext.designStyle) {
        ShardyDesignStyle.LIQUID_GLASS -> LiquidGlassHome(
            modelManager = modelManager,
            prefs = prefs,
            isChatReady = isChatReady,
            isAsrReady = isAsrReady,
            secondaryTools = secondaryTools,
            onOpenChatOffline = onOpenChatOffline,
            onOpenChatOnline = onOpenChatOnline,
            onOpenRecord = onOpenRecord,
            onOpenTranslate = onOpenTranslate,
            onOpenOcr = onOpenOcr,
            onOpenAgent = onOpenAgent,
            onOpenMinecraftSkin = onOpenMinecraftSkin,
            onOpenModels = onOpenModels,
            onOpenMonitor = onOpenMonitor,
            onShowMessage = onShowMessage
        )
        ShardyDesignStyle.PIXEL -> PixelHome(
            modelManager = modelManager,
            prefs = prefs,
            isChatReady = isChatReady,
            isAsrReady = isAsrReady,
            secondaryTools = secondaryTools,
            onOpenChatOffline = onOpenChatOffline,
            onOpenChatOnline = onOpenChatOnline,
            onOpenRecord = onOpenRecord,
            onOpenTranslate = onOpenTranslate,
            onOpenOcr = onOpenOcr,
            onOpenAgent = onOpenAgent,
            onOpenMinecraftSkin = onOpenMinecraftSkin,
            onOpenModels = onOpenModels,
            onOpenMonitor = onOpenMonitor,
            onShowMessage = onShowMessage
        )
        ShardyDesignStyle.BENTO -> BentoHome(
            modelManager = modelManager,
            prefs = prefs,
            isChatReady = isChatReady,
            isAsrReady = isAsrReady,
            secondaryTools = secondaryTools,
            onOpenChatOffline = onOpenChatOffline,
            onOpenChatOnline = onOpenChatOnline,
            onOpenRecord = onOpenRecord,
            onOpenTranslate = onOpenTranslate,
            onOpenOcr = onOpenOcr,
            onOpenAgent = onOpenAgent,
            onOpenMinecraftSkin = onOpenMinecraftSkin,
            onOpenModels = onOpenModels,
            onOpenMonitor = onOpenMonitor,
            onShowMessage = onShowMessage
        )
        ShardyDesignStyle.CLASSIC -> ClassicHome(
            modelManager = modelManager,
            prefs = prefs,
            isChatReady = isChatReady,
            isAsrReady = isAsrReady,
            hasPersonalToken = hasPersonalToken,
            secondaryTools = secondaryTools,
            onOpenChatOffline = onOpenChatOffline,
            onOpenChatOnline = onOpenChatOnline,
            onOpenRecord = onOpenRecord,
            onOpenTranslate = onOpenTranslate,
            onOpenOcr = onOpenOcr,
            onOpenAgent = onOpenAgent,
            onOpenMinecraftSkin = onOpenMinecraftSkin,
            onOpenModels = onOpenModels,
            onOpenMonitor = onOpenMonitor,
            onShowMessage = onShowMessage
        )
    }
    @Suppress("UNUSED_EXPRESSION")
    statuses
    @Suppress("UNUSED_EXPRESSION")
    onOpenSemanticSearch
    @Suppress("UNUSED_EXPRESSION")
    onOpenTokenSetup
}

// =============================================================================
// 1. LIQUID GLASS DESIGN (Matches Reference 1: Vivid colorful gradient cards,
//    bold Persian typography, Liquid Glass ONLY on floating bar & detached search)
// =============================================================================
@Composable
private fun LiquidGlassHome(
    modelManager: ModelManager,
    prefs: UserPreferences,
    isChatReady: Boolean,
    isAsrReady: Boolean,
    secondaryTools: List<SecondaryTool>,
    onOpenChatOffline: () -> Unit,
    onOpenChatOnline: () -> Unit,
    onOpenRecord: () -> Unit,
    onOpenTranslate: () -> Unit,
    onOpenOcr: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenMinecraftSkin: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenMonitor: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    val strings = shardyStrings()
    val dark = ext.isDark

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ShardyHomeTopHeader(
                onOpenModels = onOpenModels,
                onOpenMonitor = onOpenMonitor,
                sharpCorners = false
            )
        }

        // Bold expressive greeting (Ref 1)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (strings.language.id == "fa") "سلام،" else if (strings.language.id == "ar") "مرحباً،" else "Hello,",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (strings.language.id == "fa") "امروز چی بسازیم؟"
                    else if (strings.language.id == "ar") "ماذا نبدع اليوم؟"
                    else "What shall we build?",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        brush = ext.accentBrush
                    )
                )
                Text(
                    text = strings.heroChatSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Vivid Cosmic Hero Banner (NOT milky glass!)
        item {
            val heroBrush = if (dark) {
                Brush.linearGradient(listOf(Color(0xFF0E295E), Color(0xFF28195E), Color(0xFF0A3D5C)))
            } else {
                Brush.linearGradient(listOf(Color(0xFF0E7490), Color(0xFF4338CA), Color(0xFF7E22CE)))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(heroBrush)
                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(24.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(
                                text = if (isChatReady) strings.offlineReadyBadge else strings.onlineReadyBadge,
                                containerColor = Color.White.copy(alpha = 0.18f),
                                contentColor = Color.White
                            )
                            Text(
                                text = strings.heroChatTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                        }
                        Image(
                            painter = painterResource(R.drawable.shardy_logo_circle),
                            contentDescription = strings.appName,
                            modifier = Modifier.size(54.dp).clip(CircleShape)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShardyAdaptivePrimaryControl(
                            shapeMode = ext.actionControlShape,
                            label = strings.offlineChatBtn,
                            icon = Icons.Outlined.CloudOff,
                            active = isChatReady,
                            onTrigger = onOpenChatOffline,
                            modifier = Modifier.weight(1.2f)
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.85f)
                                .height(50.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White)
                                .expressiveClickable(onClick = onOpenChatOnline)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.onlineChatBtn,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0A1324),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 6 Vivid Colorful Gradient Feature Cards (EXACT Ref 1 2×3 Grid — each section its own color!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    VividGradientFeatureTile(
                        title = strings.navChat,
                        subtitle = strings.heroChatTitle,
                        icon = Icons.Outlined.ChatBubbleOutline,
                        colors = listOf(Color(0xFF06B6D4), Color(0xFF1D4ED8)),
                        onClick = onOpenChatOffline,
                        modifier = Modifier.weight(1f)
                    )
                    VividGradientFeatureTile(
                        title = strings.featureVoiceTitle,
                        subtitle = if (isAsrReady) strings.readyBadge else strings.downloadBadge,
                        icon = Icons.Outlined.Mic,
                        colors = listOf(Color(0xFF4338CA), Color(0xFF9333EA)),
                        onClick = onOpenRecord,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    VividGradientFeatureTile(
                        title = strings.featureOcrTitle,
                        subtitle = strings.featureOcrSub,
                        icon = Icons.Outlined.DocumentScanner,
                        colors = listOf(Color(0xFF0891B2), Color(0xFF059669)),
                        onClick = onOpenOcr,
                        modifier = Modifier.weight(1f)
                    )
                    VividGradientFeatureTile(
                        title = strings.featureTranslateTitle,
                        subtitle = strings.featureTranslateSub,
                        icon = Icons.Outlined.Translate,
                        colors = listOf(Color(0xFFEA580C), Color(0xFFE11D48)),
                        onClick = onOpenTranslate,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    VividGradientFeatureTile(
                        title = strings.featureSkinTitle,
                        subtitle = strings.featureSkinSub,
                        icon = Icons.Outlined.GridView,
                        colors = listOf(Color(0xFFDB2777), Color(0xFF7C3AED)),
                        onClick = onOpenMinecraftSkin,
                        modifier = Modifier.weight(1f)
                    )
                    VividGradientFeatureTile(
                        title = strings.featureAgentTitle,
                        subtitle = strings.featureAgentSub,
                        icon = Icons.Outlined.AutoAwesome,
                        colors = listOf(Color(0xFF7C3AED), Color(0xFF2563EB)),
                        onClick = onOpenAgent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Wispr Flow Floating Voice Toggle Card
        item {
            FloatingVoiceToggleCard(
                modelManager = modelManager,
                deliveryMode = prefs.floatingSettings.deliveryMode,
                visibilityMode = prefs.floatingSettings.visibilityMode,
                onOpenModels = onOpenModels,
                onShowMessage = onShowMessage
            )
        }

        // Quick Tools Strip (File, Note, Voice TTS, Subtitles, Summary, Live Monitor)
        item {
            SecondaryToolsCarousel(tools = secondaryTools, sharpCorners = false)
        }
    }
}

@Composable
private fun VividGradientFeatureTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .height(112.dp)
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .border(1.dp, Color.White.copy(alpha = 0.24f), shape)
            .expressiveClickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 1
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 2
                    )
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.22f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
    }
}

// =============================================================================
// 2. PIXEL DESIGN (Matches Reference 2: Sharp pixel corners, 3×2 neon-bordered
//    square tool cards, Cyan accent, crisp pixel grid)
// =============================================================================
@Composable
private fun PixelHome(
    modelManager: ModelManager,
    prefs: UserPreferences,
    isChatReady: Boolean,
    isAsrReady: Boolean,
    secondaryTools: List<SecondaryTool>,
    onOpenChatOffline: () -> Unit,
    onOpenChatOnline: () -> Unit,
    onOpenRecord: () -> Unit,
    onOpenTranslate: () -> Unit,
    onOpenOcr: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenMinecraftSkin: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenMonitor: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    val strings = shardyStrings()
    val dark = ext.isDark
    val pixelBg = if (dark) Color(0xFF0A1022) else Color(0xFFF3F8FA)
    val pixelCard = if (dark) Color(0xFF101933) else Color.White
    val cyan = if (dark) Color(0xFF22D3EE) else Color(0xFF0E7490)
    val pixelShape = RoundedCornerShape(4.dp)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(pixelBg),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ShardyHomeTopHeader(
                onOpenModels = onOpenModels,
                onOpenMonitor = onOpenMonitor,
                sharpCorners = true
            )
        }

        // Sharp Pixel Hero Banner (Ref 2)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pixelShape)
                    .background(if (dark) Color(0xFF0E1B3A) else Color(0xFFE6F6F9))
                    .border(2.dp, cyan, pixelShape)
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = strings.heroChatTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.heroChatSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = cyan
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(pixelShape)
                                .background(cyan.copy(alpha = 0.16f))
                                .border(2.dp, cyan, pixelShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(R.drawable.shardy_logo_circle),
                                contentDescription = null,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(pixelShape)
                                .background(cyan)
                                .expressiveClickable(onClick = onOpenChatOffline),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.offlineChatBtn,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (dark) Color(0xFF04121F) else Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(pixelShape)
                                .background(pixelCard)
                                .border(2.dp, ext.sections.chat, pixelShape)
                                .expressiveClickable(onClick = onOpenChatOnline),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.onlineChatBtn,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Exact 3×2 Square Pixel Tool Cards (Ref 2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PixelSquareCard(
                        title = strings.featureVoiceTitle,
                        subtitle = if (isAsrReady) strings.readyBadge else strings.downloadBadge,
                        icon = Icons.Outlined.Mic,
                        borderAccent = ext.sections.voice,
                        cardBg = pixelCard,
                        onClick = onOpenRecord,
                        modifier = Modifier.weight(1f)
                    )
                    PixelSquareCard(
                        title = strings.navChat,
                        subtitle = if (isChatReady) strings.readyBadge else strings.onlineReadyBadge,
                        icon = Icons.Outlined.ChatBubbleOutline,
                        borderAccent = ext.sections.chat,
                        cardBg = pixelCard,
                        onClick = onOpenChatOffline,
                        modifier = Modifier.weight(1f)
                    )
                    PixelSquareCard(
                        title = strings.featureTranslateTitle,
                        subtitle = "FA•EN•AR",
                        icon = Icons.Outlined.Translate,
                        borderAccent = ext.sections.tts,
                        cardBg = pixelCard,
                        onClick = onOpenTranslate,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PixelSquareCard(
                        title = strings.featureOcrTitle,
                        subtitle = strings.readyBadge,
                        icon = Icons.Outlined.DocumentScanner,
                        borderAccent = ext.sections.skin,
                        cardBg = pixelCard,
                        onClick = onOpenOcr,
                        modifier = Modifier.weight(1f)
                    )
                    PixelSquareCard(
                        title = strings.featureAgentTitle,
                        subtitle = strings.formatNumber(4),
                        icon = Icons.Outlined.AutoAwesome,
                        borderAccent = ext.sections.agent,
                        cardBg = pixelCard,
                        onClick = onOpenAgent,
                        modifier = Modifier.weight(1f)
                    )
                    PixelSquareCard(
                        title = strings.featureSkinTitle,
                        subtitle = "64×64",
                        icon = Icons.Outlined.GridView,
                        borderAccent = ext.sections.ocr,
                        cardBg = pixelCard,
                        onClick = onOpenMinecraftSkin,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            FloatingVoiceToggleCard(
                modelManager = modelManager,
                deliveryMode = prefs.floatingSettings.deliveryMode,
                visibilityMode = prefs.floatingSettings.visibilityMode,
                onOpenModels = onOpenModels,
                onShowMessage = onShowMessage
            )
        }

        item {
            SecondaryToolsCarousel(tools = secondaryTools, sharpCorners = true)
        }
    }
}

@Composable
private fun PixelSquareCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    borderAccent: Color,
    cardBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier = modifier
            .height(124.dp)
            .clip(shape)
            .background(cardBg)
            .border(2.dp, borderAccent, shape)
            .expressiveClickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(shape)
                .background(borderAccent.copy(alpha = 0.16f))
                .border(1.5.dp, borderAccent, shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = borderAccent, modifier = Modifier.size(24.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = borderAccent,
                maxLines = 1
            )
        }
    }
}

// =============================================================================
// 3. BENTO DESIGN (Matches Reference 3: Warm cream pastel light / deep tinted dark,
//    large asymmetric pastel cards: tall Lavender Chat + Mint Voice + Sky Translate
//    + Peach OCR + Blush Pink Agent + Full-width Teal Skin)
// =============================================================================
@Composable
private fun BentoHome(
    modelManager: ModelManager,
    prefs: UserPreferences,
    isChatReady: Boolean,
    isAsrReady: Boolean,
    secondaryTools: List<SecondaryTool>,
    onOpenChatOffline: () -> Unit,
    onOpenChatOnline: () -> Unit,
    onOpenRecord: () -> Unit,
    onOpenTranslate: () -> Unit,
    onOpenOcr: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenMinecraftSkin: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenMonitor: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    val strings = shardyStrings()
    val dark = ext.isDark
    val corner = ext.cardCornerDp
    val gap = ext.cardSpacingDp

    // Exact pastel palette from Ref 3 in Light, rich harmonized dark tones in Dark (≥4.5:1 text contrast!)
    val bentoBg = if (dark) MaterialTheme.colorScheme.background else Color(0xFFFAF6F0)
    val chatCardBg = if (dark) Color(0xFF2B214D) else Color(0xFFBFA8FF)
    val voiceCardBg = if (dark) Color(0xFF103629) else Color(0xFFA7F3D0)
    val translateCardBg = if (dark) Color(0xFF122C4A) else Color(0xFFBAE6FD)
    val ocrCardBg = if (dark) Color(0xFF422712) else Color(0xFFFED7AA)
    val agentCardBg = if (dark) Color(0xFF421933) else Color(0xFFFBCFE8)
    val skinCardBg = if (dark) Color(0xFF0E3B39) else Color(0xFF5EEAD4)
    val inkOnCard = if (dark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val subInkOnCard = if (dark) Color(0xFFCBD5E1) else Color(0xFF1E293B)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(bentoBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        item {
            ShardyHomeTopHeader(
                onOpenModels = onOpenModels,
                onOpenMonitor = onOpenMonitor,
                sharpCorners = false
            )
        }

        // Expressive greeting with soft yellow brush accent (Ref 3)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (strings.language.id == "fa") "سلام! می‌توانم کمکت کنم؟"
                    else if (strings.language.id == "ar") "مرحباً! كيف أساعدك؟"
                    else "Hi! How can I help?",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = strings.heroChatSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ASYMMETRIC ROW 1 (Ref 3): Tall Lavender Chat Card + Stacked Mint Voice & Sky Translate
        item {
            Row(
                modifier = Modifier.fillMaxWidth().height(256.dp),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                // Stacked column: Voice (Mint) + Translate (Sky)
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    // Mint Green Voice Card with waveform bars
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(corner))
                            .background(voiceCardBg)
                            .expressiveClickable(onClick = onOpenRecord)
                            .padding(14.dp)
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
                                Text(
                                    text = strings.featureVoiceTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = inkOnCard,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (dark) Color(0xFF10B981) else Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.Mic,
                                        contentDescription = null,
                                        tint = if (dark) Color.White else Color(0xFF047857),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            StylizedWaveBars(
                                modifier = Modifier.fillMaxWidth().height(24.dp),
                                tint = if (dark) Color(0xFF34D399) else Color(0xFF047857)
                            )
                        }
                    }

                    // Sky Blue Translate Card with language chips
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(corner))
                            .background(translateCardBg)
                            .expressiveClickable(onClick = onOpenTranslate)
                            .padding(14.dp)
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
                                Text(
                                    text = strings.featureTranslateTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = inkOnCard,
                                    maxLines = 1
                                )
                                Icon(
                                    Icons.Outlined.Translate,
                                    contentDescription = null,
                                    tint = if (dark) Color(0xFF60A5FA) else Color(0xFF1D4ED8),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BentoMiniPill("فارسی", dark)
                                Text("⇄", color = subInkOnCard, fontWeight = FontWeight.Bold)
                                BentoMiniPill("EN • عربي", dark)
                            }
                        }
                    }
                }

                // TALL Lavender Chat Hero Card (Ref 3)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(corner))
                        .background(chatCardBg)
                        .expressiveClickable(onClick = onOpenChatOffline)
                        .padding(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (dark) Color(0xFF4C3585) else Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.shardy_logo_circle),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp).clip(CircleShape)
                                )
                            }
                            Text(
                                text = strings.heroChatTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = inkOnCard
                            )
                            Text(
                                text = if (isChatReady) strings.offlineReadyBadge else strings.onlineReadyBadge,
                                style = MaterialTheme.typography.bodySmall,
                                color = subInkOnCard
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .expressiveClickable(onClick = onOpenChatOffline),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.offlineChatBtn,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF1E1B4B),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (dark) 0.16f else 0.55f))
                                    .expressiveClickable(onClick = onOpenChatOnline),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.onlineChatBtn,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = inkOnCard,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // ASYMMETRIC ROW 2 (Ref 3): Pastel Blush Pink Agent + Pastel Peach OCR
        item {
            Row(
                modifier = Modifier.fillMaxWidth().height(126.dp),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                BentoPastelTile(
                    title = strings.featureAgentTitle,
                    subtitle = strings.featureAgentSub,
                    icon = Icons.Outlined.AutoAwesome,
                    bg = agentCardBg,
                    ink = inkOnCard,
                    subInk = subInkOnCard,
                    corner = corner,
                    onClick = onOpenAgent,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                BentoPastelTile(
                    title = strings.featureOcrTitle,
                    subtitle = strings.featureOcrSub,
                    icon = Icons.Outlined.DocumentScanner,
                    bg = ocrCardBg,
                    ink = inkOnCard,
                    subInk = subInkOnCard,
                    corner = corner,
                    onClick = onOpenOcr,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // FULL-WIDTH TEAL SKIN BANNER (Ref 3)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(corner))
                    .background(skinCardBg)
                    .expressiveClickable(onClick = onOpenMinecraftSkin)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = strings.featureSkinTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = inkOnCard
                    )
                    Text(
                        text = strings.featureSkinSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = subInkOnCard
                    )
                }
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.openAction,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        item {
            FloatingVoiceToggleCard(
                modelManager = modelManager,
                deliveryMode = prefs.floatingSettings.deliveryMode,
                visibilityMode = prefs.floatingSettings.visibilityMode,
                onOpenModels = onOpenModels,
                onShowMessage = onShowMessage
            )
        }

        item {
            SecondaryToolsCarousel(tools = secondaryTools, sharpCorners = false)
        }
    }
    @Suppress("UNUSED_EXPRESSION")
    isAsrReady
}

@Composable
private fun BentoPastelTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    bg: Color,
    ink: Color,
    subInk: Color,
    corner: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .expressiveClickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFF0F172A), modifier = Modifier.size(19.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = ink,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = subInk,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BentoMiniPill(text: String, dark: Boolean) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (dark) Color.White else Color(0xFF0F172A),
            maxLines = 1
        )
    }
}

// =============================================================================
// 4. CLASSIC DESIGN (Grounded, calm traditional cards with crisp per-section color)
// =============================================================================
@Composable
private fun ClassicHome(
    modelManager: ModelManager,
    prefs: UserPreferences,
    isChatReady: Boolean,
    isAsrReady: Boolean,
    hasPersonalToken: Boolean,
    secondaryTools: List<SecondaryTool>,
    onOpenChatOffline: () -> Unit,
    onOpenChatOnline: () -> Unit,
    onOpenRecord: () -> Unit,
    onOpenTranslate: () -> Unit,
    onOpenOcr: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenMinecraftSkin: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenMonitor: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    val strings = shardyStrings()
    val shape = RoundedCornerShape(14.dp)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ShardyHomeTopHeader(
                onOpenModels = onOpenModels,
                onOpenMonitor = onOpenMonitor,
                sharpCorners = false
            )
        }

        item {
            Surface(
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.heroChatTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.heroChatSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ShardyAdaptivePrimaryControl(
                            shapeMode = ext.actionControlShape,
                            label = strings.offlineChatBtn,
                            icon = Icons.Outlined.CloudOff,
                            active = isChatReady,
                            onTrigger = onOpenChatOffline,
                            modifier = Modifier.weight(1.2f)
                        )
                        Surface(
                            shape = shape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .weight(0.85f)
                                .height(50.dp)
                                .clickable(onClick = onOpenChatOnline)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = strings.onlineChatBtn,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        val classicItems = listOf(
            Triple(strings.featureVoiceTitle, strings.featureVoiceSub, Triple(Icons.Outlined.Mic, ext.sections.voice, onOpenRecord)),
            Triple(strings.featureTranslateTitle, strings.featureTranslateSub, Triple(Icons.Outlined.Translate, ext.sections.translate, onOpenTranslate)),
            Triple(strings.featureOcrTitle, strings.featureOcrSub, Triple(Icons.Outlined.DocumentScanner, ext.sections.ocr, onOpenOcr)),
            Triple(strings.featureAgentTitle, strings.featureAgentSub, Triple(Icons.Outlined.AutoAwesome, ext.sections.agent, onOpenAgent)),
            Triple(strings.featureSkinTitle, strings.featureSkinSub, Triple(Icons.Outlined.GridView, ext.sections.skin, onOpenMinecraftSkin))
        )

        items(classicItems) { (title, sub, meta) ->
            val (icon, accent, action) = meta
            Surface(
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth().clickable(onClick = action)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
            }
        }

        item {
            FloatingVoiceToggleCard(
                modelManager = modelManager,
                deliveryMode = prefs.floatingSettings.deliveryMode,
                visibilityMode = prefs.floatingSettings.visibilityMode,
                onOpenModels = onOpenModels,
                onShowMessage = onShowMessage
            )
        }

        item {
            SecondaryToolsCarousel(tools = secondaryTools, sharpCorners = false)
        }
    }
    @Suppress("UNUSED_EXPRESSION")
    isAsrReady
    @Suppress("UNUSED_EXPRESSION")
    hasPersonalToken
}

// =============================================================================
// Shared Clean Header, Secondary Tools Carousel & Waveform
// =============================================================================
@Composable
private fun ShardyHomeTopHeader(
    onOpenModels: () -> Unit,
    onOpenMonitor: () -> Unit,
    sharpCorners: Boolean
) {
    val ext = LocalExtendedColors.current
    val strings = shardyStrings()
    val btnShape = if (sharpCorners) RoundedCornerShape(4.dp) else CircleShape

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.shardy_logo_circle),
                contentDescription = strings.appName,
                modifier = Modifier.size(44.dp).clip(CircleShape)
            )
            Column {
                Text(
                    text = strings.appName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(btnShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, ext.cardBorder, btnShape)
                    .clickable(onClick = onOpenMonitor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.MonitorHeart,
                    contentDescription = strings.featureMonitorTitle,
                    tint = ext.sections.monitor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(btnShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, ext.cardBorder, btnShape)
                    .clickable(onClick = onOpenModels),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Memory,
                    contentDescription = strings.modelsTitle,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun SecondaryToolsCarousel(
    tools: List<SecondaryTool>,
    sharpCorners: Boolean
) {
    val ext = LocalExtendedColors.current
    val chipShape = if (sharpCorners) RoundedCornerShape(4.dp) else RoundedCornerShape(16.dp)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(tools) { tool ->
            Surface(
                shape = chipShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, if (sharpCorners) tool.accent else ext.cardBorder),
                modifier = Modifier.height(48.dp).clickable(onClick = tool.onClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(tool.icon, contentDescription = null, tint = tool.accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun StylizedWaveBars(
    modifier: Modifier = Modifier,
    tint: Color
) {
    val heights = listOf(0.32f, 0.65f, 0.92f, 0.54f, 0.84f, 1.0f, 0.48f, 0.78f, 0.62f, 0.90f, 0.44f, 0.70f, 0.36f)
    Canvas(modifier = modifier) {
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (heights.size - 1)) / heights.size).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f
        heights.forEachIndexed { idx, factor ->
            val h = (size.height * factor).coerceAtLeast(4.dp.toPx())
            drawRoundRect(
                color = tint,
                topLeft = Offset(idx * (barWidth + gap), centerY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
