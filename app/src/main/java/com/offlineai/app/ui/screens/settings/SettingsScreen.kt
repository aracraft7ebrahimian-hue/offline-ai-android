package com.offlineai.app.ui.screens.settings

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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.offlineai.app.model.ModelManager
import com.offlineai.app.ui.components.FloatingVoiceToggleCard
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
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
    onOpenAbout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs by preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences())
    val historyItems by historyRepository.observeAll().collectAsState(initial = emptyList())
    val chatSessions by chatRepository.observeSessions().collectAsState(initial = emptyList())
    val totalOccupiedBytes by modelManager.totalOccupiedBytes.collectAsState()
    val hasToken by tokenStore.hasTokenFlow.collectAsState()

    val totalHistoryCount = historyItems.size + chatSessions.size
    val scope = rememberCoroutineScope()
    var showClearDialog by remember { mutableStateOf(false) }
    var showDeleteTokenDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "تنظیمات شاردی",
            subtitle = "تم‌ها، خوانایی متن، توکن شاردی و مدیریت مدل‌ها"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 4 Live Miniature Theme Preview Cards
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("انتخاب تم برنامه (تغییر آنی بدون ری‌استارت)", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            ThemeMiniPreviewCard(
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
                            ThemeMiniPreviewCard(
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
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            ThemeMiniPreviewCard(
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
                            ThemeMiniPreviewCard(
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
                }
            }

            // Font Size Slider with Live Preview
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("اندازه فونت متن خروجی", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "${PersianFormat.number(prefs.outputFontSizeSp.roundToInt())} واحد",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Slider(
                            value = prefs.outputFontSizeSp,
                            onValueChange = { value ->
                                scope.launch { preferencesRepository.setOutputFontSize(value) }
                            },
                            valueRange = 13f..26f,
                            steps = 12,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LocalExtendedColors.current.surfaceElevated)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "پیش‌نمایش زنده: سلام! این متن نمونه برای بررسی خوانایی و اندازه فونت شاردی است.",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = prefs.outputFontSizeSp.sp,
                                    lineHeight = (prefs.outputFontSizeSp * 1.65f).sp
                                )
                            )
                        }
                    }
                }
            }

            // Floating Offline Voice-to-Text Overlay Toggle & Settings
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FloatingVoiceToggleCard(
                        modelManager = modelManager,
                        onOpenModels = onOpenModels,
                        onShowMessage = onShowMessage
                    )
                    ModernCard {
                        val fs = prefs.floatingSettings
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("تنظیمات آیکون شناور", style = MaterialTheme.typography.titleMedium)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("کپی خودکار در کلیپ‌بورد پس از ضبط", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = fs.autoCopyEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch { preferencesRepository.setFloatingAutoCopy(enabled) }
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = BrandTurquoise)
                                )
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("مدت سکوت برای پایان خودکار", style = MaterialTheme.typography.bodySmall)
                                Text("${PersianFormat.number(fs.silenceTimeoutSec)} ثانیه", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = fs.silenceTimeoutSec.toFloat(),
                                onValueChange = { v -> scope.launch { preferencesRepository.setFloatingSilenceSec(v.roundToInt()) } },
                                valueRange = 2f..6f,
                                steps = 3
                            )

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("اندازه آیکون شناور", style = MaterialTheme.typography.bodySmall)
                                Text("${PersianFormat.number(fs.sizeDp)} واحد", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = fs.sizeDp.toFloat(),
                                onValueChange = { v -> scope.launch { preferencesRepository.setFloatingSizeDp(v.roundToInt()) } },
                                valueRange = 48f..76f
                            )

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("شفافیت آیکون", style = MaterialTheme.typography.bodySmall)
                                Text(PersianFormat.percent(fs.opacity), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = fs.opacity,
                                onValueChange = { v -> scope.launch { preferencesRepository.setFloatingOpacity(v) } },
                                valueRange = 0.45f..1.0f
                            )

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("اندازه فونت حباب متن", style = MaterialTheme.typography.bodySmall)
                                Text("${PersianFormat.number(fs.bubbleFontSizeSp.roundToInt())} واحد", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = fs.bubbleFontSizeSp,
                                onValueChange = { v -> scope.launch { preferencesRepository.setFloatingBubbleFontSp(v) } },
                                valueRange = 13f..22f,
                                steps = 8
                            )
                        }
                    }
                }
            }

            // Shardy Online Token Card (with Delete Token action right in Settings!)
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Key, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("توکن شاردی آنلاین", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(
                                text = if (hasToken) "ذخیره‌شده (امن)" else "ثبت نشده",
                                containerColor = if (hasToken) StatusSuccess.copy(alpha = 0.16f) else LocalExtendedColors.current.surfaceElevated,
                                contentColor = if (hasToken) StatusSuccess else LocalExtendedColors.current.textMuted
                            )
                        }
                        Text(
                            text = "توکن شخصی شما فقط در حافظه امن گوشی نگهداری می‌شود و هر زمان می‌توانید آن را حذف کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onOpenTokenSetup,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (hasToken) "مدیریت و تست توکن" else "ورود توکن شاردی")
                            }
                            if (hasToken) {
                                OutlinedButton(
                                    onClick = { showDeleteTokenDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("حذف توکن")
                                }
                            }
                        }
                    }
                }
            }

            // Models & Occupied Space Card
            item {
                ModernCard(onClick = onOpenModels) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Memory, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("مدیریت مدل‌ها و فضای ذخیره‌سازی", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "فضای اشغال‌شده فعلی: ${PersianFormat.bytes(totalOccupiedBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text("باز کردن", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Clear All History
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("پاک کردن تاریخچه", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (totalHistoryCount == 0) {
                                "تاریخچه‌ای روی گوشی ذخیره نشده است."
                            } else {
                                "${PersianFormat.number(historyItems.size)} مورد صدا/متن/عکس/ایجنت و ${PersianFormat.number(chatSessions.size)} گفتگو"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            enabled = totalHistoryCount > 0,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("پاک کردن کامل تاریخچه")
                        }
                    }
                }
            }

            // About Shardy Card
            item {
                ModernCard(onClick = onOpenAbout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("درباره شاردی", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${AppConfig.APP_BRAND_EN} • ${AppConfig.APP_VERSION_LABEL}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text("مشاهده", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("پاک کردن کامل تاریخچه؟") },
            text = { Text("تمامی صداها، یادداشت‌ها، متن‌های عکس، نتایج ایجنت‌ها و گفتگوهای آفلاین و آنلاین به‌طور واقعی و دائمی از گوشی پاک می‌شوند.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        scope.launch {
                            historyRepository.deleteAll()
                            chatRepository.deleteAllSessions()
                            embeddingCacheDao.clearAll()
                            onShowMessage("تمام تاریخچه به‌طور کامل پاک شد.")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) { Text("پاک کردن همه") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("انصراف") }
            }
        )
    }

    if (showDeleteTokenDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteTokenDialog = false },
            title = { Text("حذف توکن شاردی؟") },
            text = { Text("توکن شخصی شما از حافظه امن گوشی پاک می‌شود و شاردی آنلاین تا زمان ثبت دوباره غیرفعال خواهد بود.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteTokenDialog = false
                        tokenStore.clearToken()
                        onShowMessage("توکن شاردی به‌طور کامل حذف شد.")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) { Text("حذف توکن") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteTokenDialog = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun ThemeMiniPreviewCard(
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
    val borderColor = if (selected) accent else LocalExtendedColors.current.cardBorder

    Column(
        modifier = modifier
            .clip(shape)
            .background(LocalExtendedColors.current.surfaceElevated)
            .border(width = if (selected) 2.dp else 1.dp, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Miniature live UI mockup
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .border(0.8.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                .padding(7.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(accent)
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(secondary)
                    )
                }
                // Mini assistant bubble
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(surface)
                )
                // Mini user bubble
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(12.dp)
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.35f))
                )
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
                color = MaterialTheme.colorScheme.onSurface
            )
            if (selected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
        }
    }
}
