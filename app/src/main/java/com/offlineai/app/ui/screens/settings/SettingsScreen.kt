package com.offlineai.app.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.LinearProgressIndicator
import com.offlineai.app.ui.components.LiquidGlassSurface
import com.offlineai.app.ui.components.rememberShardyBackdropState
import com.offlineai.app.ui.components.shardyGlassBackdropSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.offlineai.app.R
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.i18n.shardyStrings
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.storage.ActionControlShape
import com.offlineai.app.core.storage.BentoCornerStyle
import com.offlineai.app.core.storage.BentoDensityMode
import com.offlineai.app.core.storage.GlassMaterialMode
import com.offlineai.app.core.storage.OnlineSttProvider
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.ShardyColorPalette
import com.offlineai.app.core.storage.ShardyDesignStyle
import com.offlineai.app.core.storage.ShardyThemeMode
import com.offlineai.app.core.storage.ShardyUiLanguage
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.core.storage.search.EmbeddingCacheDao
import com.offlineai.app.engine.asr.OnlineSttClient
import com.offlineai.app.engine.asr.OnlineSttTestResult
import com.offlineai.app.floating.FloatingBubbleSettings
import com.offlineai.app.floating.FloatingDeliveryMode
import com.offlineai.app.floating.FloatingDockSide
import com.offlineai.app.floating.FloatingVisibilityMode
import com.offlineai.app.floating.FloatingVoiceService
import com.offlineai.app.floating.ShardyTextInsertAccessibilityService
import com.offlineai.app.model.ModelManager
import com.offlineai.app.ui.components.FloatingVoiceToggleCard
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.PersianSliderRow
import com.offlineai.app.ui.components.ShardyAdaptivePrimaryControl
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.AmoledBackground
import com.offlineai.app.ui.theme.AmoledSurface
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.CleanLightBackground
import com.offlineai.app.ui.theme.CleanLightSurface
import com.offlineai.app.ui.theme.CreamBackground
import com.offlineai.app.ui.theme.CreamSurface
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.ShardySectionAccents
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning
import com.offlineai.app.widget.ShardyWidgetHelper
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferencesRepository: PreferencesRepository,
    historyRepository: HistoryRepository,
    chatRepository: ChatRepository,
    embeddingCacheDao: EmbeddingCacheDao,
    modelManager: ModelManager,
    tokenStore: SecureTokenStore,
    onOpenModels: () -> Unit,
    onOpenTokenSetup: () -> Unit,
    onOpenVoiceLexicon: () -> Unit = {},
    onOpenAbout: () -> Unit,
    onShowMessage: (String) -> Unit,
    onlineSttClient: OnlineSttClient? = null,
    onOpenMonitor: () -> Unit = {}
) {
    val context = LocalContext.current
    val extended = LocalExtendedColors.current
    val strings = shardyStrings()
    val prefs by preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences())
    val historyItems by historyRepository.observeAll().collectAsState(initial = emptyList())
    val chatSessions by chatRepository.observeSessions().collectAsState(initial = emptyList())
    val totalOccupiedBytes by modelManager.totalOccupiedBytes.collectAsState()
    val hasPersonalToken by tokenStore.hasTokenFlow.collectAsState()
    val hasOnlineSttKey by tokenStore.hasOnlineSttKeyFlow.collectAsState()
    val isA11yConnected by ShardyTextInsertAccessibilityService.isConnectedFlow.collectAsState()

    val hasOverlayPerm = remember(prefs) {
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    }
    val hasMicPerm = remember(prefs) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    val totalHistoryCount = historyItems.size + chatSessions.size
    val scope = rememberCoroutineScope()
    var showClearDialog by remember { mutableStateOf(false) }
    var showDeleteTokenDialog by remember { mutableStateOf(false) }
    var previewControlActive by remember { mutableStateOf(true) }

    // Online STT local editor state (API key never logged or revealed unless user taps Show)
    var sttKeyDraft by remember { mutableStateOf("") }
    var showSttKeyText by remember { mutableStateOf(false) }
    var sttEndpointDraft by remember { mutableStateOf(prefs.onlineSttSettings.customEndpoint) }
    var sttModelDraft by remember { mutableStateOf(prefs.onlineSttSettings.customModel) }
    var sttTesting by remember { mutableStateOf(false) }
    var sttTestBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    LaunchedEffect(prefs.onlineSttSettings.customEndpoint, prefs.onlineSttSettings.customModel) {
        if (sttEndpointDraft.isEmpty() && prefs.onlineSttSettings.customEndpoint.isNotEmpty()) {
            sttEndpointDraft = prefs.onlineSttSettings.customEndpoint
        }
        if (sttModelDraft.isEmpty() && prefs.onlineSttSettings.customModel.isNotEmpty()) {
            sttModelDraft = prefs.onlineSttSettings.customModel
        }
    }

    val isDarkSelected = prefs.themeMode.isDark
    val activePalette = prefs.colorPalette
    val activeDesign = prefs.designStyle
    val uiLang = prefs.uiLanguage

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = strings.settingsTitle,
            subtitle = strings.settingsSub
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 114.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // =====================================================================
            // GROUP 1: DESIGN ARCHITECTURE, DARK/LIGHT, CONDITIONAL SETTINGS, BUTTON SHAPE & 13 ACCENTS
            // =====================================================================
            item { SettingsSectionTitle(strings.secDesign) }

            item {
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // 1.1 4 Design Styles (ZedSecure-derived: Liquid Glass, Bento, Pixel, Classic)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.designStyleLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            StatusPill(
                                text = activeDesign.label(uiLang),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShardyDesignStyle.entries.take(2).forEach { style ->
                                DesignStylePickerCard(
                                    style = style,
                                    label = style.label(uiLang),
                                    selected = activeDesign == style,
                                    onClick = {
                                        scope.launch { preferencesRepository.setDesignStyle(style) }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShardyDesignStyle.entries.drop(2).forEach { style ->
                                DesignStylePickerCard(
                                    style = style,
                                    label = style.label(uiLang),
                                    selected = activeDesign == style,
                                    onClick = {
                                        scope.launch { preferencesRepository.setDesignStyle(style) }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // 1.2 Conditional per-design settings (ONLY visible for the currently active design!)
                        when (activeDesign) {
                            ShardyDesignStyle.LIQUID_GLASS -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(extended.surfaceElevated)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(strings.glassMaterialLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    SegmentedTwoOptionRow(
                                        leftLabel = strings.glassTransparent,
                                        rightLabel = strings.glassFrosted,
                                        leftSelected = prefs.glassMaterial == GlassMaterialMode.TRANSPARENT,
                                        onSelectLeft = { scope.launch { preferencesRepository.setGlassMaterial(GlassMaterialMode.TRANSPARENT) } },
                                        onSelectRight = { scope.launch { preferencesRepository.setGlassMaterial(GlassMaterialMode.FROSTED) } }
                                    )
                                    if (extended.isLowRamDevice) {
                                        Text(
                                            text = "حالت سبک شیشه‌ای به‌طور خودکار برای گوشی ۴ گیگابایت رم فعال است.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            ShardyDesignStyle.BENTO -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(extended.surfaceElevated)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("تنظیمات طراحی بنتو", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        BentoCornerStyle.entries.forEach { corner ->
                                            ChoicePillButton(
                                                label = corner.label(uiLang),
                                                selected = prefs.bentoCornerStyle == corner,
                                                onClick = { scope.launch { preferencesRepository.setBentoCornerStyle(corner) } },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    SegmentedTwoOptionRow(
                                        leftLabel = BentoDensityMode.COMFORTABLE.label(uiLang),
                                        rightLabel = BentoDensityMode.COMPACT.label(uiLang),
                                        leftSelected = prefs.bentoDensityMode == BentoDensityMode.COMFORTABLE,
                                        onSelectLeft = { scope.launch { preferencesRepository.setBentoDensityMode(BentoDensityMode.COMFORTABLE) } },
                                        onSelectRight = { scope.launch { preferencesRepository.setBentoDensityMode(BentoDensityMode.COMPACT) } }
                                    )
                                }
                            }
                            ShardyDesignStyle.PIXEL -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = extended.surfaceElevated,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "طراحی پیکسل با لبه‌های تیز، قاب نئونی رنگی برای هر ابزار و آیکون‌های پیکسلی فعال است.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            ShardyDesignStyle.CLASSIC -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = extended.surfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "طراحی قدیمی با نوار ناوبری کلاسیک چسبیده به پایین صفحه و کارت‌های استاندارد فعال است.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = extended.cardBorder)

                        // 1.3 Primary 2-mode toggle: تاریک | روشن + 2 sub-variants of selected mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(extended.surfaceElevated)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PrimaryModeTab(
                                label = strings.darkLabel,
                                icon = Icons.Outlined.DarkMode,
                                selected = isDarkSelected,
                                onClick = {
                                    if (!isDarkSelected) {
                                        scope.launch {
                                            val darkTarget = if (activePalette.isPureBlackDark) {
                                                ShardyThemeMode.AMOLED_DARK
                                            } else {
                                                ShardyThemeMode.NAVY_DARK
                                            }
                                            preferencesRepository.setThemeMode(darkTarget)
                                            ShardyWidgetHelper.updateAllWidgets(context)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            PrimaryModeTab(
                                label = strings.lightLabel,
                                icon = Icons.Outlined.LightMode,
                                selected = !isDarkSelected,
                                onClick = {
                                    if (isDarkSelected) {
                                        scope.launch {
                                            preferencesRepository.setThemeMode(
                                                if (activeDesign == ShardyDesignStyle.BENTO) ShardyThemeMode.WARM_CREAM
                                                else ShardyThemeMode.CLEAN_LIGHT
                                            )
                                            ShardyWidgetHelper.updateAllWidgets(context)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            val accentNow = MaterialTheme.colorScheme.primary
                            val secondaryNow = MaterialTheme.colorScheme.tertiary
                            if (isDarkSelected) {
                                CompactThemeStyleCard(
                                    mode = ShardyThemeMode.NAVY_DARK,
                                    selected = prefs.themeMode == ShardyThemeMode.NAVY_DARK,
                                    bg = Color(activePalette.darkBgArgb),
                                    surface = MaterialTheme.colorScheme.surface,
                                    accent = accentNow,
                                    secondary = secondaryNow,
                                    onClick = {
                                        scope.launch {
                                            preferencesRepository.setThemeMode(ShardyThemeMode.NAVY_DARK)
                                            ShardyWidgetHelper.updateAllWidgets(context)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                CompactThemeStyleCard(
                                    mode = ShardyThemeMode.AMOLED_DARK,
                                    selected = prefs.themeMode == ShardyThemeMode.AMOLED_DARK,
                                    bg = AmoledBackground,
                                    surface = AmoledSurface,
                                    accent = accentNow,
                                    secondary = secondaryNow,
                                    onClick = {
                                        scope.launch {
                                            preferencesRepository.setThemeMode(ShardyThemeMode.AMOLED_DARK)
                                            ShardyWidgetHelper.updateAllWidgets(context)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                CompactThemeStyleCard(
                                    mode = ShardyThemeMode.CLEAN_LIGHT,
                                    selected = prefs.themeMode == ShardyThemeMode.CLEAN_LIGHT,
                                    bg = CleanLightBackground,
                                    surface = CleanLightSurface,
                                    accent = accentNow,
                                    secondary = secondaryNow,
                                    onClick = {
                                        scope.launch {
                                            preferencesRepository.setThemeMode(ShardyThemeMode.CLEAN_LIGHT)
                                            ShardyWidgetHelper.updateAllWidgets(context)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                CompactThemeStyleCard(
                                    mode = ShardyThemeMode.WARM_CREAM,
                                    selected = prefs.themeMode == ShardyThemeMode.WARM_CREAM,
                                    bg = CreamBackground,
                                    surface = CreamSurface,
                                    accent = accentNow,
                                    secondary = secondaryNow,
                                    onClick = {
                                        scope.launch {
                                            preferencesRepository.setThemeMode(ShardyThemeMode.WARM_CREAM)
                                            ShardyWidgetHelper.updateAllWidgets(context)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(color = extended.cardBorder)

                        // 1.4 Primary Action Control Shape: دکمه / کلید / کشویی
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strings.buttonShapeLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionControlShape.entries.forEach { shape ->
                                    ChoicePillButton(
                                        label = shape.label(uiLang),
                                        selected = prefs.actionControlShape == shape,
                                        onClick = { scope.launch { preferencesRepository.setActionControlShape(shape) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            ShardyAdaptivePrimaryControl(
                                shapeMode = prefs.actionControlShape,
                                label = "${strings.livePreviewLabel}: ${if (previewControlActive) strings.floatingOn else strings.floatingOff}",
                                icon = Icons.Outlined.TouchApp,
                                active = previewControlActive,
                                onTrigger = { previewControlActive = !previewControlActive }
                            )
                        }

                        HorizontalDivider(color = extended.cardBorder)

                        // 1.5 13 Accent Color Swatches (≥ 12 accents, ZedSecure palette + Shardy Pure Black)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.accentPaletteLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                StatusPill(
                                    text = activePalette.label(uiLang),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ShardyColorPalette.entries.forEach { palette ->
                                    AccentSwatchCircleChip(
                                        palette = palette,
                                        label = palette.label(uiLang),
                                        selected = activePalette == palette,
                                        onClick = {
                                            scope.launch {
                                                preferencesRepository.setColorPalette(palette)
                                                ShardyWidgetHelper.updateAllWidgets(context)
                                            }
                                        }
                                    )
                                }
                            }

                            LiveThemePreviewStrip(
                                palette = activePalette,
                                themeMode = prefs.themeMode
                            )
                        }

                        HorizontalDivider(color = extended.cardBorder)

                        // 1.6 Output Font Size Slider + Live Preview
                        PersianSliderRow(
                            title = "اندازه فونت متن خروجی",
                            valueText = "${strings.formatNumber(prefs.outputFontSizeSp.roundToInt())} واحد",
                            value = prefs.outputFontSizeSp,
                            valueRange = 13f..26f,
                            snapStep = 1f,
                            onValueChange = { v -> scope.launch { preferencesRepository.setOutputFontSize(v) } }
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(extended.surfaceElevated)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = when (uiLang) {
                                    ShardyUiLanguage.EN -> "Live Preview: Hello! Shardy renders crisp typography across all four designs."
                                    ShardyUiLanguage.AR -> "معاينة مباشرة: مرحباً! يعرض شاردي النصوص بوضوح كامل في جميع التصاميم."
                                    ShardyUiLanguage.FA -> "پیش‌نمایش زنده: سلام! شاردی متن فارسی را با فونت وزیرمتن خوانا نمایش می‌دهد."
                                },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = prefs.outputFontSizeSp.sp,
                                    lineHeight = (prefs.outputFontSizeSp * 1.6f).sp
                                )
                            )
                        }
                    }
                }
            }

            // =====================================================================
            // GROUP 2: UI LANGUAGE (فارسی / English / العربية — instant RTL/LTR)
            // =====================================================================
            item { SettingsSectionTitle(strings.secLanguage) }

            item {
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Translate,
                                contentDescription = null,
                                tint = extended.sections.translate,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(strings.uiLanguageLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShardyUiLanguage.entries.forEach { lang ->
                                ChoicePillButton(
                                    label = lang.nativeName,
                                    selected = uiLang == lang,
                                    onClick = {
                                        scope.launch { preferencesRepository.setUiLanguage(lang) }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text(
                            text = when (uiLang) {
                                ShardyUiLanguage.EN -> "Switches direction (RTL/LTR) and digits immediately without restarting."
                                ShardyUiLanguage.AR -> "يغيّر اتجاه الواجهة والأرقام فوراً دون إعادة تشغيل التطبيق."
                                ShardyUiLanguage.FA -> "تغییر زبان و جهت راست‌چین/چپ‌چین فوراً بدون ری‌استارت اعمال و ذخیره می‌شود."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // =====================================================================
            // GROUP 3: WISPR-FLOW FLOATING BUBBLE + TRANSPARENT PERMISSION CHECKLIST
            // =====================================================================
            item { SettingsSectionTitle(strings.secFloating) }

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
                val fs = prefs.floatingSettings
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Manual Show Bubble fallback (if auto-detection doesn't trigger in an app)
                        FilledTonalButton(
                            onClick = {
                                FloatingVoiceService.showIcon(context)
                                onShowMessage("حباب شناور به‌صورت دستی روی صفحه نمایش داده شد.")
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("نمایش دستی حباب روی صفحه", maxLines = 1)
                        }

                        HorizontalDivider(color = extended.cardBorder)

                        // Transparent 3-Permission Status Checklist (Overlay, Accessibility, Microphone)
                        Text("وضعیت دسترسی‌های حباب شناور", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        PermissionStatusRow(
                            icon = Icons.Outlined.Layers,
                            title = "نمایش روی برنامه‌های دیگر",
                            subtitle = "برای نمایش قرص شناور بالای کیبورد در همه برنامه‌ها",
                            granted = hasOverlayPerm,
                            onOpenSettings = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        )
                        PermissionStatusRow(
                            icon = Icons.Outlined.AccessibilityNew,
                            title = "سرویس دسترس‌پذیری",
                            subtitle = "فقط برای تشخیص کادر متن و درج مستقیم؛ بدون خواندن متن اپ‌ها",
                            granted = isA11yConnected,
                            onOpenSettings = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        )
                        PermissionStatusRow(
                            icon = Icons.Outlined.Mic,
                            title = "دسترسی میکروفون",
                            subtitle = "فقط هنگام ضبط فعال است؛ وقتی حباب پنهان است هیچ پردازشی نمی‌شود",
                            granted = hasMicPerm,
                            onOpenSettings = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        )

                        HorizontalDivider(color = extended.cardBorder)

                        Text("زمان نمایش حباب شناور", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        SegmentedTwoOptionRow(
                            leftLabel = FloatingVisibilityMode.ONLY_WHEN_TYPING.titleFa,
                            rightLabel = FloatingVisibilityMode.ALWAYS.titleFa,
                            leftSelected = fs.visibilityMode == FloatingVisibilityMode.ONLY_WHEN_TYPING,
                            onSelectLeft = { scope.launch { preferencesRepository.setFloatingVisibilityMode(FloatingVisibilityMode.ONLY_WHEN_TYPING) } },
                            onSelectRight = { scope.launch { preferencesRepository.setFloatingVisibilityMode(FloatingVisibilityMode.ALWAYS) } }
                        )

                        Text("محل قرارگیری روی لبه صفحه", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        SegmentedTwoOptionRow(
                            leftLabel = FloatingDockSide.RIGHT.titleFa,
                            rightLabel = FloatingDockSide.LEFT.titleFa,
                            leftSelected = fs.dockSide == FloatingDockSide.RIGHT,
                            onSelectLeft = { scope.launch { preferencesRepository.setFloatingDockSide(FloatingDockSide.RIGHT) } },
                            onSelectRight = { scope.launch { preferencesRepository.setFloatingDockSide(FloatingDockSide.LEFT) } }
                        )

                        Text("نحوه تحویل متن پس از ضبط", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        SegmentedTwoOptionRow(
                            leftLabel = "درج مستقیم",
                            rightLabel = "کپی در کلیپ‌بورد",
                            leftSelected = fs.deliveryMode == FloatingDeliveryMode.DIRECT_INSERT,
                            onSelectLeft = { scope.launch { preferencesRepository.setFloatingDeliveryMode(FloatingDeliveryMode.DIRECT_INSERT) } },
                            onSelectRight = { scope.launch { preferencesRepository.setFloatingDeliveryMode(FloatingDeliveryMode.CLIPBOARD) } }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("توقف خودکار با سکوت (اختیاری)", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                Text(
                                    "دکمه «قطع و درج» و تیک ✓ همیشه بالای کیبورد نمایش داده می‌شوند",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = fs.silenceAutoStopEnabled,
                                onCheckedChange = { enabled -> scope.launch { preferencesRepository.setFloatingSilenceAutoStop(enabled) } },
                                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                            )
                        }

                        if (fs.silenceAutoStopEnabled) {
                            PersianSliderRow(
                                title = "مدت سکوت پایان ضبط",
                                valueText = "${strings.formatNumber(fs.silenceTimeoutSec)} ثانیه",
                                value = fs.silenceTimeoutSec.toFloat(),
                                valueRange = 2f..6f,
                                snapStep = 1f,
                                onValueChange = { v -> scope.launch { preferencesRepository.setFloatingSilenceSec(v.roundToInt()) } }
                            )
                        }

                        PersianSliderRow(
                            title = "اندازه حباب شناور",
                            valueText = "${strings.formatNumber(fs.sizeDp)} واحد",
                            value = fs.sizeDp.toFloat(),
                            valueRange = FloatingBubbleSettings.MIN_SIZE_DP.toFloat()..FloatingBubbleSettings.MAX_SIZE_DP.toFloat(),
                            snapStep = 2f,
                            onValueChange = { v -> scope.launch { preferencesRepository.setFloatingSizeDp(v.roundToInt()) } }
                        )

                        PersianSliderRow(
                            title = "شفافیت حباب",
                            valueText = PersianFormat.percent(fs.opacity),
                            value = fs.opacity,
                            valueRange = 0.45f..1.0f,
                            onValueChange = { v -> scope.launch { preferencesRepository.setFloatingOpacity(v) } }
                        )

                        PersianSliderRow(
                            title = "اندازه فونت نوار زنده",
                            valueText = "${strings.formatNumber(fs.bubbleFontSizeSp.roundToInt())} واحد",
                            value = fs.bubbleFontSizeSp,
                            valueRange = 12f..20f,
                            snapStep = 1f,
                            onValueChange = { v -> scope.launch { preferencesRepository.setFloatingBubbleFontSp(v) } }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("تمیز کردن هوشمند متن", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                Text(
                                    "حذف پرکننده‌ها، نقطه‌گذاری فارسی، اصلاح وسط جمله و فهرست",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = fs.smartCleanupEnabled,
                                onCheckedChange = { v -> scope.launch { preferencesRepository.setFloatingSmartCleanup(v) } },
                                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("تنظیم لحن بر اساس برنامه مقصد", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                Text(
                                    "رسمی در ایمیل و خودمانی در پیام‌رسان‌ها",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = fs.toneAdaptEnabled,
                                onCheckedChange = { v -> scope.launch { preferencesRepository.setFloatingToneAdapt(v) } },
                                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                            )
                        }

                        FilledTonalButton(
                            onClick = onOpenVoiceLexicon,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("مدیریت دیکشنری شخصی و میان‌برهای صوتی")
                        }
                    }
                }
            }

            // =====================================================================
            // GROUP 4: ONLINE SPEECH-TO-TEXT (User API Key: Gemini / OpenAI-Compat)
            // =====================================================================
            item { SettingsSectionTitle(strings.secOnlineStt) }

            item {
                val stt = prefs.onlineSttSettings
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Outlined.CloudQueue,
                                    contentDescription = null,
                                    tint = extended.sections.voice,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(strings.onlineSttTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Text(
                                        strings.onlineSttSub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                text = if (hasOnlineSttKey) "کلید ذخیره شده" else "بدون کلید",
                                containerColor = if (hasOnlineSttKey) StatusSuccess.copy(alpha = 0.16f) else extended.surfaceHighlight,
                                contentColor = if (hasOnlineSttKey) extended.statusSuccessText else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(strings.onlineSttProvider, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        SegmentedTwoOptionRow(
                            leftLabel = OnlineSttProvider.GEMINI.label(uiLang),
                            rightLabel = OnlineSttProvider.OPENAI_COMPAT.label(uiLang),
                            leftSelected = stt.provider == OnlineSttProvider.GEMINI,
                            onSelectLeft = {
                                scope.launch { preferencesRepository.setOnlineSttProvider(OnlineSttProvider.GEMINI) }
                                sttTestBanner = null
                            },
                            onSelectRight = {
                                scope.launch { preferencesRepository.setOnlineSttProvider(OnlineSttProvider.OPENAI_COMPAT) }
                                sttTestBanner = null
                            }
                        )

                        OutlinedTextField(
                            value = sttKeyDraft,
                            onValueChange = { sttKeyDraft = it },
                            label = { Text(strings.onlineSttApiKey) },
                            placeholder = {
                                Text(
                                    if (hasOnlineSttKey) "کلید در حافظه امن ذخیره است (برای تغییر وارد کنید)"
                                    else "کلید API شخصی خود را وارد کنید"
                                )
                            },
                            singleLine = true,
                            visualTransformation = if (showSttKeyText) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showSttKeyText = !showSttKeyText }) {
                                    Icon(
                                        imageVector = if (showSttKeyText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (showSttKeyText) "پنهان کردن" else "نمایش"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = sttEndpointDraft,
                            onValueChange = { sttEndpointDraft = it },
                            label = { Text(strings.onlineSttEndpoint) },
                            placeholder = { Text(stt.provider.defaultEndpoint) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = sttModelDraft,
                            onValueChange = { sttModelDraft = it },
                            label = { Text(strings.onlineSttModel) },
                            placeholder = { Text(stt.provider.defaultModel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        if (sttKeyDraft.isNotBlank()) {
                                            tokenStore.saveOnlineSttKey(sttKeyDraft.trim())
                                            sttKeyDraft = ""
                                            showSttKeyText = false
                                        }
                                        preferencesRepository.setOnlineSttEndpoint(sttEndpointDraft)
                                        preferencesRepository.setOnlineSttModel(sttModelDraft)
                                        onShowMessage("تنظیمات صوت آنلاین در حافظه امن گوشی ذخیره شد.")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(strings.onlineSttSaveBtn, maxLines = 1)
                            }

                            OutlinedButton(
                                enabled = !sttTesting && onlineSttClient != null,
                                onClick = {
                                    val client = onlineSttClient ?: return@OutlinedButton
                                    scope.launch {
                                        sttTesting = true
                                        sttTestBanner = null
                                        val effective = stt.copy(
                                            customEndpoint = sttEndpointDraft,
                                            customModel = sttModelDraft
                                        )
                                        val res = client.testConnection(
                                            apiKeyOverride = sttKeyDraft.takeIf { it.isNotBlank() },
                                            settings = effective
                                        )
                                        sttTestBanner = when (res) {
                                            is OnlineSttTestResult.Ok -> true to res.messageFa
                                            is OnlineSttTestResult.Error -> false to res.error.userMessageFa
                                        }
                                        sttTesting = false
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(if (sttTesting) "در حال تست..." else strings.onlineSttTestBtn, maxLines = 1)
                            }
                        }

                        if (hasOnlineSttKey) {
                            OutlinedButton(
                                onClick = {
                                    tokenStore.clearOnlineSttKey()
                                    sttKeyDraft = ""
                                    sttTestBanner = null
                                    onShowMessage("کلید صوت آنلاین از حافظه گوشی پاک شد.")
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.statusErrorText),
                                border = BorderStroke(1.dp, extended.statusErrorText.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.onlineSttDeleteBtn, maxLines = 1)
                            }
                        }

                        sttTestBanner?.let { (ok, msg) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (ok) StatusSuccess.copy(alpha = 0.14f) else StatusError.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ok) extended.statusSuccessText else extended.statusErrorText,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // =====================================================================
            // GROUP 5: LIVE MONITOR, MODELS & ONLINE CHAT TOKEN
            // =====================================================================
            item { SettingsSectionTitle(strings.secMonitorAndModels) }

            item {
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SettingsActionRow(
                            icon = Icons.Outlined.MonitorHeart,
                            accent = extended.sections.monitor,
                            title = strings.monitorRowTitle,
                            subtitle = strings.monitorRowSub,
                            buttonLabel = strings.openAction,
                            onClick = onOpenMonitor
                        )

                        HorizontalDivider(color = extended.cardBorder)

                        SettingsActionRow(
                            icon = Icons.Outlined.Memory,
                            accent = BrandCyan,
                            title = strings.modelsRowTitle,
                            subtitle = "فضای اشغال‌شده: ${PersianFormat.bytes(totalOccupiedBytes)}",
                            buttonLabel = strings.manageAction,
                            onClick = onOpenModels
                        )

                        HorizontalDivider(color = extended.cardBorder)

                        SettingsActionRow(
                            icon = Icons.Outlined.Key,
                            accent = BrandViolet,
                            title = "توکن شخصی چت شاردی",
                            subtitle = if (hasPersonalToken) "توکن شخصی در حافظه امن فعال است"
                            else "چت آنلاین آماده است؛ می‌توانید توکن شخصی خود را اضافه کنید",
                            buttonLabel = if (hasPersonalToken) "تغییر" else "تنظیم",
                            onClick = onOpenTokenSetup
                        )

                        if (hasPersonalToken) {
                            OutlinedButton(
                                onClick = { showDeleteTokenDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حذف توکن شخصی")
                            }
                        }
                    }
                }
            }

            // =====================================================================
            // GROUP 6: DATA & ABOUT SHARDY (AGPL-3.0 + ZedSecure Attribution)
            // =====================================================================
            item { SettingsSectionTitle(strings.secDataAndAbout) }

            item {
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SettingsActionRow(
                            icon = Icons.Outlined.DeleteSweep,
                            accent = StatusError,
                            title = "پاک کردن تاریخچه",
                            subtitle = if (totalHistoryCount == 0) "موردی ذخیره نشده است"
                            else "${strings.formatNumber(historyItems.size)} مورد و ${strings.formatNumber(chatSessions.size)} گفتگو",
                            buttonLabel = strings.clearAction,
                            isDestructive = true,
                            enabled = totalHistoryCount > 0,
                            onClick = { showClearDialog = true }
                        )

                        HorizontalDivider(color = extended.cardBorder)

                        SettingsActionRow(
                            icon = Icons.Outlined.Info,
                            accent = BrandTurquoise,
                            title = strings.aboutTitle,
                            subtitle = "${AppConfig.APP_BRAND_EN} • ${AppConfig.APP_VERSION_LABEL} • AGPL-3.0",
                            buttonLabel = strings.showAction,
                            onClick = onOpenAbout
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("پاک کردن تمام تاریخچه؟") },
            text = { Text("تمامی صداها، یادداشت‌ها، گفتگوها و حافظه جستجوی معنایی به‌طور کامل از گوشی حذف خواهند شد.") },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        showClearDialog = false
                        scope.launch {
                            historyRepository.deleteAll()
                            chatRepository.deleteAllSessions()
                            embeddingCacheDao.clearAll()
                            onShowMessage("تمامی تاریخچه شاردی پاک شد.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = StatusError.copy(alpha = 0.16f),
                        contentColor = extended.statusErrorText
                    )
                ) { Text("پاک کردن همه") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showClearDialog = false },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("انصراف") }
            }
        )
    }

    if (showDeleteTokenDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteTokenDialog = false },
            title = { Text("حذف توکن شخصی؟") },
            text = { Text("توکن شخصی شما به‌طور کامل از حافظه امن گوشی پاک می‌شود و چت آنلاین دوباره به حالت پیش‌فرض برمی‌گردد.") },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        showDeleteTokenDialog = false
                        tokenStore.clearToken()
                        onShowMessage("توکن شخصی شما با موفقیت حذف شد.")
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = StatusError.copy(alpha = 0.16f),
                        contentColor = extended.statusErrorText
                    )
                ) { Text("حذف توکن") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDeleteTokenDialog = false },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
    )
}

@Composable
private fun DesignStylePickerCard(
    style: ShardyDesignStyle,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(if (style == ShardyDesignStyle.PIXEL) 4.dp else 16.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                else ext.surfaceElevated
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else ext.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Real live miniature preview of each design architecture (Section 2)
        when (style) {
            ShardyDesignStyle.LIQUID_GLASS -> {
                val miniBackdrop = rememberShardyBackdropState()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    // Vivid colorful textured backdrop behind the glass pill
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .shardyGlassBackdropSource(miniBackdrop)
                    ) {
                        drawRect(
                            brush = Brush.linearGradient(
                                if (ext.isDark) listOf(Color(0xFF0A1228), Color(0xFF1D1040))
                                else listOf(Color(0xFFE0F2FE), Color(0xFFF3E8FF))
                            )
                        )
                        drawCircle(
                            color = Color(0xFF06B6D4),
                            radius = size.minDimension * 0.44f,
                            center = androidx.compose.ui.geometry.Offset(size.width * 0.22f, size.height * 0.36f)
                        )
                        drawCircle(
                            color = Color(0xFFEC4899),
                            radius = size.minDimension * 0.38f,
                            center = androidx.compose.ui.geometry.Offset(size.width * 0.56f, size.height * 0.62f)
                        )
                        drawCircle(
                            color = Color(0xFFF97316),
                            radius = size.minDimension * 0.36f,
                            center = androidx.compose.ui.geometry.Offset(size.width * 0.84f, size.height * 0.32f)
                        )
                        drawRoundRect(
                            color = Color(0xFF7C3AED),
                            topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.14f, size.height * 0.54f),
                            size = androidx.compose.ui.geometry.Size(size.width * 0.42f, size.height * 0.28f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f)
                        )
                    }

                    // Genuine 6-layer LiquidGlassSurface pill + search dot floating OVER the vivid shapes
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassSurface(
                            modifier = Modifier.weight(1f).height(26.dp),
                            shape = CircleShape,
                            style = ext.glassStyle,
                            backdropState = miniBackdrop,
                            blurRadiusDp = 12.dp
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                                Box(Modifier.size(6.dp).clip(CircleShape).background(if (ext.isDark) Color.White.copy(0.65f) else Color(0xFF334155).copy(0.65f)))
                                Box(Modifier.size(6.dp).clip(CircleShape).background(if (ext.isDark) Color.White.copy(0.65f) else Color(0xFF334155).copy(0.65f)))
                            }
                        }
                        LiquidGlassSurface(
                            modifier = Modifier.size(26.dp),
                            shape = CircleShape,
                            style = ext.glassStyle,
                            backdropState = miniBackdrop,
                            blurRadiusDp = 12.dp
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                        }
                    }
                }
            }

            ShardyDesignStyle.BENTO -> {
                val bg = if (ext.isDark) Color(0xFF131824) else Color(0xFFFAF6F0)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (ext.isDark) Color(0xFF134E4A) else Color(0xFFA7F3D0))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (ext.isDark) Color(0xFF1E3A5F) else Color(0xFFBAE6FD))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (ext.isDark) Color(0xFF3B2866) else Color(0xFFBFA8FF))
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.65f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (ext.isDark) Color(0xFF4C1D3D) else Color(0xFFFED7AA))
                        )
                    }
                }
            }

            ShardyDesignStyle.PIXEL -> {
                val bg = if (ext.isDark) Color(0xFF0A1022) else Color(0xFFF3F8FA)
                val tileBg = if (ext.isDark) Color(0xFF111C38) else Color.White
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(bg)
                        .border(1.5.dp, accent, RoundedCornerShape(3.dp))
                        .padding(6.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                Modifier.weight(1f).fillMaxHeight()
                                    .background(tileBg, RoundedCornerShape(2.dp))
                                    .border(1.5.dp, accent, RoundedCornerShape(2.dp))
                            )
                            Box(
                                Modifier.weight(1f).fillMaxHeight()
                                    .background(tileBg, RoundedCornerShape(2.dp))
                                    .border(1.5.dp, Color(0xFFEC4899), RoundedCornerShape(2.dp))
                            )
                            Box(
                                Modifier.weight(1f).fillMaxHeight()
                                    .background(tileBg, RoundedCornerShape(2.dp))
                                    .border(1.5.dp, Color(0xFF10B981), RoundedCornerShape(2.dp))
                            )
                        }
                        Row(
                            modifier = Modifier.height(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                Modifier.weight(1f).fillMaxHeight()
                                    .background(tileBg, RoundedCornerShape(2.dp))
                                    .border(1.2.dp, accent, RoundedCornerShape(2.dp))
                            )
                            Box(
                                Modifier.size(16.dp)
                                    .background(accent, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }

            ShardyDesignStyle.CLASSIC -> {
                val bg = if (ext.isDark) Color(0xFF10131A) else Color(0xFFF3F4F6)
                val rowBg = if (ext.isDark) Color(0xFF1C212B) else Color.White
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .border(1.dp, ext.cardBorder, RoundedCornerShape(10.dp))
                        .padding(6.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(16.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(rowBg)
                            .border(0.75.dp, ext.cardBorder, RoundedCornerShape(5.dp))
                    )
                    Box(
                        Modifier.fillMaxWidth().height(16.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(rowBg)
                            .border(0.75.dp, ext.cardBorder, RoundedCornerShape(5.dp))
                    )
                    Box(
                        Modifier.fillMaxWidth().height(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
                            Box(Modifier.size(6.dp).clip(CircleShape).background(ext.textMuted))
                            Box(Modifier.size(6.dp).clip(CircleShape).background(ext.textMuted))
                        }
                    }
                }
            }
        }

        // Clean bottom label + crisp check icon (never covers preview!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            if (selected) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun ChoicePillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .border(
                width = if (selected) 1.4.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun AccentSwatchCircleChip(
    palette: ShardyColorPalette,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val swatch = Color(palette.swatchHex)
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else ext.surfaceElevated)
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(swatch)
                .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onOpenSettings: () -> Unit
) {
    val ext = LocalExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ext.surfaceElevated)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
            StatusPill(
                text = if (granted) "فعال" else "خاموش",
                containerColor = if (granted) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.16f),
                contentColor = if (granted) ext.statusSuccessText else ext.statusWarningText
            )
        }
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!granted) {
            FilledTonalButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("روشن کردن در تنظیمات گوشی", maxLines = 1)
            }
        }
    }
}

@Composable
private fun PrimaryModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent)
            .border(
                width = if (selected) 1.2.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CompactThemeStyleCard(
    mode: ShardyThemeMode,
    selected: Boolean,
    bg: Color,
    surface: Color,
    accent: Color,
    secondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else extended.surfaceElevated)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else extended.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(bg)
                .border(0.75.dp, extended.cardBorder, RoundedCornerShape(9.dp))
                .padding(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(accent))
                Box(modifier = Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(surface))
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(secondary))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = mode.titleFa,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            if (selected) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveThemePreviewStrip(
    palette: ShardyColorPalette,
    themeMode: ShardyThemeMode
) {
    val extended = LocalExtendedColors.current
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val previewBg = if (themeMode.isDark) {
        if (themeMode == ShardyThemeMode.AMOLED_DARK) Color.Black else Color(palette.darkBgArgb)
    } else {
        if (themeMode == ShardyThemeMode.WARM_CREAM) CreamBackground else Color(palette.lightBgArgb)
    }
    var demoSwitch by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(previewBg)
            .border(1.2.dp, primary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Mini-card title + accent Badge + circular floating icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "پیش‌نمایش زنده: ${palette.titleFa}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (themeMode.isDark) Color.White else Color(0xFF0F172A)
                )
                Text(
                    text = "اعمال فوری روی کل برنامه و حباب شناور",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (themeMode.isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
                )
            }
            StatusPill(
                text = "فعال",
                containerColor = primaryContainer,
                contentColor = onPrimaryContainer
            )
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.shardy_logo_circle),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp).clip(CircleShape)
                )
            }
        }

        // Row 2: Live Primary Button + Accent Switch + Accent Progress Indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(primary)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "دکمه اصلی",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = onPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
            LinearProgressIndicator(
                progress = { 0.68f },
                modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape),
                color = primary,
                trackColor = primaryContainer
            )
            Switch(
                checked = demoSwitch,
                onCheckedChange = { demoSwitch = it },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = primary,
                    checkedThumbColor = onPrimary
                )
            )
        }
    }
}

@Composable
private fun SegmentedTwoOptionRow(
    leftLabel: String,
    rightLabel: String,
    leftSelected: Boolean,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit
) {
    val extended = LocalExtendedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(extended.surfaceElevated)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(leftLabel to leftSelected, rightLabel to !leftSelected).forEachIndexed { idx, (label, selected) ->
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(shape)
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else Color.Transparent,
                        shape = shape
                    )
                    .clickable { if (idx == 0) onSelectLeft() else onSelectRight() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    buttonLabel: String,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val extended = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }

        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            colors = if (isDestructive) {
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = StatusError.copy(alpha = 0.15f),
                    contentColor = extended.statusErrorText
                )
            } else {
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            },
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text(
                text = buttonLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
