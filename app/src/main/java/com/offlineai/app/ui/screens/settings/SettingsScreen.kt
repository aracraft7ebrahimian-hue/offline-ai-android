package com.offlineai.app.ui.screens.settings

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.ShardyThemeMode
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.core.storage.search.EmbeddingCacheDao
import com.offlineai.app.floating.FloatingDeliveryMode
import com.offlineai.app.floating.ShardyTextInsertAccessibilityService
import com.offlineai.app.model.ModelManager
import com.offlineai.app.ui.components.FloatingVoiceToggleCard
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.PersianSliderRow
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.AmoledAccent
import com.offlineai.app.ui.theme.AmoledBackground
import com.offlineai.app.ui.theme.AmoledSurface
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.CleanLightBackground
import com.offlineai.app.ui.theme.CleanLightPrimary
import com.offlineai.app.ui.theme.CleanLightSurface
import com.offlineai.app.ui.theme.CreamBackground
import com.offlineai.app.ui.theme.CreamPrimary
import com.offlineai.app.ui.theme.CreamSurface
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.NavyBackground
import com.offlineai.app.ui.theme.NavySurface
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning
import com.offlineai.app.widget.ShardyWidgetHelper
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val extended = LocalExtendedColors.current
    val prefs by preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences())
    val historyItems by historyRepository.observeAll().collectAsState(initial = emptyList())
    val chatSessions by chatRepository.observeSessions().collectAsState(initial = emptyList())
    val totalOccupiedBytes by modelManager.totalOccupiedBytes.collectAsState()
    val hasPersonalToken by tokenStore.hasTokenFlow.collectAsState()
    val isA11yConnected by ShardyTextInsertAccessibilityService.isConnectedFlow.collectAsState()

    val totalHistoryCount = historyItems.size + chatSessions.size
    val scope = rememberCoroutineScope()
    var showClearDialog by remember { mutableStateOf(false) }
    var showDeleteTokenDialog by remember { mutableStateOf(false) }

    val isDarkSelected = prefs.themeMode.isDark

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "تنظیمات شاردی",
            subtitle = "ظاهر، آیکون شناور، مدل‌ها و حریم خصوصی"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // =====================================================================
            // GROUP 1: APPEARANCE (2 Primary Modes: Dark / Light -> 2 Sub-styles each)
            // =====================================================================
            item { SettingsSectionTitle("ظاهر و خوانایی") }

            item {
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("حالت نمایش", style = MaterialTheme.typography.titleMedium, maxLines = 1)

                        // Primary 2-mode toggle: تاریک | روشن
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(extended.surfaceElevated)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PrimaryModeTab(
                                label = "تاریک",
                                icon = Icons.Outlined.DarkMode,
                                selected = isDarkSelected,
                                onClick = {
                                    if (!isDarkSelected) {
                                        scope.launch {
                                            preferencesRepository.setThemeMode(ShardyThemeMode.NAVY_DARK)
                                            ShardyWidgetHelper.updateAllWidgets(context)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            PrimaryModeTab(
                                label = "روشن",
                                icon = Icons.Outlined.LightMode,
                                selected = !isDarkSelected,
                                onClick = {
                                    if (isDarkSelected) {
                                        scope.launch {
                                            preferencesRepository.setThemeMode(ShardyThemeMode.CLEAN_LIGHT)
                                            ShardyWidgetHelper.updateAllWidgets(context)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Only show the 2 sub-styles of the selected Dark or Light mode!
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            if (isDarkSelected) {
                                CompactThemeStyleCard(
                                    mode = ShardyThemeMode.NAVY_DARK,
                                    selected = prefs.themeMode == ShardyThemeMode.NAVY_DARK,
                                    bg = NavyBackground,
                                    surface = NavySurface,
                                    accent = BrandTurquoise,
                                    secondary = BrandViolet,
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
                                    accent = AmoledAccent,
                                    secondary = BrandViolet,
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
                                    accent = CleanLightPrimary,
                                    secondary = BrandCyan,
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
                                    accent = CreamPrimary,
                                    secondary = BrandViolet,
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

                        // Standard RTL Output Font Size Slider + Live Preview
                        PersianSliderRow(
                            title = "اندازه فونت متن خروجی",
                            valueText = "${PersianFormat.number(prefs.outputFontSizeSp.roundToInt())} واحد",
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
                                text = "پیش‌نمایش زنده: سلام! این متن نمونه برای بررسی خوانایی شاردی است.",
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
            // GROUP 2: FLOATING VOICE ICON & DIRECT TEXT INSERTION
            // =====================================================================
            item { SettingsSectionTitle("آیکون شناور صدا به متن") }

            item {
                FloatingVoiceToggleCard(
                    modelManager = modelManager,
                    deliveryMode = prefs.floatingSettings.deliveryMode,
                    onOpenModels = onOpenModels,
                    onShowMessage = onShowMessage
                )
            }

            item {
                val fs = prefs.floatingSettings
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("نحوه تحویل متن پس از ضبط", style = MaterialTheme.typography.titleMedium, maxLines = 1)

                        // Delivery mode selector: درج مستقیم | کپی در کلیپ‌بورد
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(extended.surfaceElevated)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FloatingDeliveryMode.entries.forEach { mode ->
                                val selected = fs.deliveryMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                                        .clickable {
                                            scope.launch { preferencesRepository.setFloatingDeliveryMode(mode) }
                                        }
                                        .padding(vertical = 9.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (mode == FloatingDeliveryMode.DIRECT_INSERT) "درج مستقیم" else "کپی در کلیپ‌بورد",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Accessibility service permission & privacy panel when Direct Insert selected
                        if (fs.deliveryMode == FloatingDeliveryMode.DIRECT_INSERT) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(extended.surfaceElevated)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Outlined.AccessibilityNew, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(19.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("سرویس دسترس‌پذیری", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    }
                                    StatusPill(
                                        text = if (isA11yConnected) "فعال" else "غیرفعال",
                                        containerColor = if (isA11yConnected) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.16f),
                                        contentColor = if (isA11yConnected) StatusSuccess else StatusWarning
                                    )
                                }
                                Text(
                                    text = "فقط برای درج متن در محل نشانگر استفاده می‌شود و هیچ متنی از برنامه‌های دیگر خوانده، ذخیره یا ارسال نمی‌شود. در نبود کادر متن، خودکار در کلیپ‌بورد کپی می‌شود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilledTonalButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isA11yConnected) "مدیریت در تنظیمات گوشی" else "فعال‌سازی سرویس دسترس‌پذیری")
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "کپی خودکار پس از پایان ضبط",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1
                                )
                                Switch(
                                    checked = fs.autoCopyEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch { preferencesRepository.setFloatingAutoCopy(enabled) }
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = BrandTurquoise)
                                )
                            }
                        }

                        HorizontalDivider(color = extended.cardBorder)

                        // Optional Silence Auto-Stop toggle (OFF by default; manual "قطع و کپی" is primary!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("پایان خودکار با سکوت (اختیاری)", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                Text(
                                    "دکمه «قطع و کپی» همیشه کنار حباب نمایش داده می‌شود",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = fs.silenceAutoStopEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { preferencesRepository.setFloatingSilenceAutoStop(enabled) }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = BrandTurquoise)
                            )
                        }

                        if (fs.silenceAutoStopEnabled) {
                            PersianSliderRow(
                                title = "مدت سکوت پایان ضبط",
                                valueText = "${PersianFormat.number(fs.silenceTimeoutSec)} ثانیه",
                                value = fs.silenceTimeoutSec.toFloat(),
                                valueRange = 2f..6f,
                                snapStep = 1f,
                                onValueChange = { v -> scope.launch { preferencesRepository.setFloatingSilenceSec(v.roundToInt()) } }
                            )
                        }

                        HorizontalDivider(color = extended.cardBorder)

                        PersianSliderRow(
                            title = "اندازه آیکون شناور",
                            valueText = "${PersianFormat.number(fs.sizeDp)} واحد",
                            value = fs.sizeDp.toFloat(),
                            valueRange = 48f..76f,
                            snapStep = 2f,
                            onValueChange = { v -> scope.launch { preferencesRepository.setFloatingSizeDp(v.roundToInt()) } }
                        )

                        PersianSliderRow(
                            title = "شفافیت آیکون",
                            valueText = PersianFormat.percent(fs.opacity),
                            value = fs.opacity,
                            valueRange = 0.45f..1.0f,
                            onValueChange = { v -> scope.launch { preferencesRepository.setFloatingOpacity(v) } }
                        )

                        PersianSliderRow(
                            title = "اندازه فونت حباب متن",
                            valueText = "${PersianFormat.number(fs.bubbleFontSizeSp.roundToInt())} واحد",
                            value = fs.bubbleFontSizeSp,
                            valueRange = 13f..22f,
                            snapStep = 1f,
                            onValueChange = { v -> scope.launch { preferencesRepository.setFloatingBubbleFontSp(v) } }
                        )

                        HorizontalDivider(color = extended.cardBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("تمیز کردن هوشمند متن", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                Text(
                                    "حذف «اِم» و تکرارها، نقطه‌گذاری فارسی، اصلاح وسط جمله و لیست شماره‌دار",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = fs.smartCleanupEnabled,
                                onCheckedChange = { v -> scope.launch { preferencesRepository.setFloatingSmartCleanup(v) } },
                                colors = SwitchDefaults.colors(checkedTrackColor = BrandTurquoise)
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
                                colors = SwitchDefaults.colors(checkedTrackColor = BrandTurquoise)
                            )
                        }

                        FilledTonalButton(
                            onClick = onOpenVoiceLexicon,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("مدیریت دیکشنری شخصی و میان‌برهای صوتی")
                        }
                    }
                }
            }

            // =====================================================================
            // GROUP 3: ONLINE ACCOUNT & OFFLINE MODELS (Uniform Framed Action Rows)
            // =====================================================================
            item { SettingsSectionTitle("سرویس آنلاین و مدل‌ها") }

            item {
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SettingsActionRow(
                            icon = Icons.Outlined.Key,
                            accent = BrandViolet,
                            title = "توکن شخصی شاردی",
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
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حذف توکن شخصی")
                            }
                        }

                        HorizontalDivider(color = extended.cardBorder)

                        SettingsActionRow(
                            icon = Icons.Outlined.Memory,
                            accent = BrandCyan,
                            title = "مدل‌ها و حافظه",
                            subtitle = "فضای اشغال‌شده: ${PersianFormat.bytes(totalOccupiedBytes)}",
                            buttonLabel = "مدیریت",
                            onClick = onOpenModels
                        )
                    }
                }
            }

            // =====================================================================
            // GROUP 4: DATA & ABOUT SHARDY
            // =====================================================================
            item { SettingsSectionTitle("داده‌ها و اطلاعات") }

            item {
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SettingsActionRow(
                            icon = Icons.Outlined.DeleteSweep,
                            accent = StatusError,
                            title = "پاک کردن تاریخچه",
                            subtitle = if (totalHistoryCount == 0) "موردی ذخیره نشده است"
                            else "${PersianFormat.number(historyItems.size)} مورد و ${PersianFormat.number(chatSessions.size)} گفتگو",
                            buttonLabel = "پاک کردن",
                            isDestructive = true,
                            enabled = totalHistoryCount > 0,
                            onClick = { showClearDialog = true }
                        )

                        HorizontalDivider(color = extended.cardBorder)

                        SettingsActionRow(
                            icon = Icons.Outlined.Info,
                            accent = BrandTurquoise,
                            title = "درباره شاردی",
                            subtitle = "${AppConfig.APP_BRAND_EN} • ${AppConfig.APP_VERSION_LABEL}",
                            buttonLabel = "نمایش",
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
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(LocalExtendedColors.current.surfaceElevated)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else LocalExtendedColors.current.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact miniature theme preview strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .padding(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f).height(20.dp).clip(RoundedCornerShape(6.dp)).background(surface))
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(accent))
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(secondary))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(mode.titleFa, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(mode.subtitleFa, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (selected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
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
    onClick: () -> Unit,
    isDestructive: Boolean = false,
    enabled: Boolean = true
) {
    val extended = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (isDestructive) {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.statusErrorText),
                modifier = Modifier.height(48.dp)
            ) {
                Text(buttonLabel, maxLines = 1, softWrap = false)
            }
        } else {
            FilledTonalButton(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(buttonLabel, maxLines = 1, softWrap = false)
            }
        }
    }
}
