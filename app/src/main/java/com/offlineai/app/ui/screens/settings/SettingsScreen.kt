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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferencesRepository: PreferencesRepository,
    historyRepository: HistoryRepository,
    chatRepository: ChatRepository,
    onShowMessage: (String) -> Unit
) {
    val prefs by preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences())
    val historyItems by historyRepository.observeAll().collectAsState(initial = emptyList())
    val chatSessions by chatRepository.observeSessions().collectAsState(initial = emptyList())
    val totalHistoryCount = historyItems.size + chatSessions.size
    val scope = rememberCoroutineScope()
    var showClearDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "تنظیمات",
            subtitle = "شخصی‌سازی ظاهر، خوانایی متن و مدیریت تاریخچه"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Theme Selection
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "پوسته برنامه",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ThemeChoiceTile(
                                title = "تم تیره",
                                subtitle = "پیش‌فرض و کم‌مصرف",
                                icon = Icons.Outlined.DarkMode,
                                selected = prefs.isDarkTheme,
                                onClick = {
                                    scope.launch { preferencesRepository.setDarkTheme(true) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ThemeChoiceTile(
                                title = "تم روشن",
                                subtitle = "روشن و مینیمال",
                                icon = Icons.Outlined.LightMode,
                                selected = !prefs.isDarkTheme,
                                onClick = {
                                    scope.launch { preferencesRepository.setDarkTheme(false) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Output Font Size
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.FormatSize,
                                    contentDescription = null,
                                    tint = BrandCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "اندازه فونت متن خروجی",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${PersianFormat.number(prefs.outputFontSizeSp.roundToInt())} واحد",
                                style = MaterialTheme.typography.labelLarge,
                                color = BrandCyan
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
                                thumbColor = BrandCyan,
                                activeTrackColor = BrandCyan,
                                inactiveTrackColor = LocalExtendedColors.current.surfaceHighlight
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
                                text = "نمونه متن خروجی: سلام! این متن به‌صورت کاملاً آفلاین روی گوشی شما به فارسی تبدیل شده است.",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = prefs.outputFontSizeSp.sp,
                                    lineHeight = (prefs.outputFontSizeSp * 1.65f).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Clear History
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "پاک کردن تاریخچه",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (totalHistoryCount == 0) {
                                        "تاریخچه‌ای برای پاک کردن وجود ندارد."
                                    } else {
                                        "${PersianFormat.number(historyItems.size)} متن صوتی و ${PersianFormat.number(chatSessions.size)} گفتگو روی گوشی"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            enabled = totalHistoryCount > 0,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("پاک کردن کامل تاریخچه")
                        }
                    }
                }
            }

            // Privacy & Open-source Info
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = StatusSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "حریم خصوصی واقعی",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${AppConfig.APP_DISPLAY_NAME} بدون هیچ سرور، حساب کاربری یا ابزار ردیابی ساخته شده است. تمام صداها و گفتگوها فقط روی حافظه گوشی شما پردازش و نگهداری می‌شوند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = LocalExtendedColors.current.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${AppConfig.APP_DISPLAY_NAME} • ${AppConfig.APP_VERSION_LABEL} • TinyASR & Qwen3.5-2B (Apache 2.0) • llama.cpp & Silero VAD (MIT) • وزیرمتن",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalExtendedColors.current.textMuted
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("پاک کردن تمام تاریخچه؟") },
            text = { Text("همه متن‌های صوتی و گفتگوهای چت به‌صورت دائمی از گوشی پاک می‌شوند و قابل بازگشت نیستند.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        scope.launch {
                            historyRepository.deleteAll()
                            chatRepository.deleteAllSessions()
                            onShowMessage("تمام تاریخچه صدا و گفتگوها پاک شد.")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) {
                    Text("پاک کردن همه")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun ThemeChoiceTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) BrandCyan.copy(alpha = 0.14f) else extended.surfaceElevated)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) BrandCyan else extended.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BrandCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = extended.textMuted
            )
        }
    }
}
