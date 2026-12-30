package com.offlineai.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.storage.floating.FloatingLexiconRepository
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusError
import kotlinx.coroutines.launch

@Composable
fun VoiceLexiconScreen(
    lexiconRepository: FloatingLexiconRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val extended = LocalExtendedColors.current

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Personal Dictionary, 1 = Voice Shortcuts
    val dictItems by lexiconRepository.observeDictionary().collectAsState(initial = emptyList())
    val shortcutItems by lexiconRepository.observeShortcuts().collectAsState(initial = emptyList())

    var spokenInput by remember { mutableStateOf("") }
    var preferredInput by remember { mutableStateOf("") }
    var triggerInput by remember { mutableStateOf("") }
    var expansionInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "دیکشنری و میان‌بر صوتی",
            subtitle = "کاملاً آفلاین روی گوشی • یادگیری خودکار از اصلاح‌های شما",
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(extended.surfaceElevated)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LexiconTab("دیکشنری شخصی", activeTab == 0, { activeTab = 0 }, Modifier.weight(1f))
            LexiconTab("میان‌برهای صوتی", activeTab == 1, { activeTab = 1 }, Modifier.weight(1f))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeTab == 0) {
                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("افزودن واژه یا اسم به دیکشنری", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "اگر کلمه‌ای در گفتار اشتباه نوشته می‌شود، شکل گفتاری و املای درست آن را وارد کنید. همچنین هنگام ویرایش متن‌ها در شاردی به‌طور خودکار یاد می‌گیرد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = spokenInput,
                                onValueChange = { spokenInput = it },
                                label = { Text("شکل گفتاری یا اشتباه (مثلاً: شار دی)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = preferredInput,
                                onValueChange = { preferredInput = it },
                                label = { Text("شکل درست دلخواه (مثلاً: شاردی)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            GradientActionButton(
                                text = "افزودن به دیکشنری",
                                icon = Icons.Outlined.Add,
                                onClick = {
                                    if (spokenInput.isBlank() || preferredInput.isBlank()) {
                                        onShowMessage("هر دو کادر را پر کنید.")
                                    } else {
                                        scope.launch {
                                            lexiconRepository.addDictionaryEntry(spokenInput, preferredInput, learned = false)
                                            spokenInput = ""
                                            preferredInput = ""
                                            onShowMessage("واژه به دیکشنری شخصی اضافه شد.")
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (dictItems.isEmpty()) {
                    item {
                        ModernCard {
                            Text(
                                "هنوز واژه‌ای در دیکشنری شخصی ثبت نشده است.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(dictItems, key = { it.id }) { item ->
                        ModernCard(contentPadding = PaddingValues(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${item.spokenForm} ← ${item.preferredForm}", style = MaterialTheme.typography.titleSmall)
                                    if (item.learnedAutomatically) {
                                        StatusPill("یادگیری خودکار", BrandTurquoise.copy(alpha = 0.16f), BrandTurquoise)
                                    }
                                }
                                IconButton(onClick = { scope.launch { lexiconRepository.deleteDictionaryById(item.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = StatusError)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("افزودن میان‌بر صوتی", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "عبارت کوتاه صوتی (مثل «آدرس من» یا «لینک من») را تعریف کنید تا با گفتن آن، متن کامل ذخیره‌شده مستقیم درج یا کپی شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = triggerInput,
                                onValueChange = { triggerInput = it },
                                label = { Text("عبارت صوتی (مثلاً: آدرس من)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = expansionInput,
                                onValueChange = { expansionInput = it },
                                label = { Text("متن جایگزین (آدرس، لینک یا پاسخ آماده)") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            GradientActionButton(
                                text = "ذخیره میان‌بر صوتی",
                                icon = Icons.Outlined.Add,
                                onClick = {
                                    if (triggerInput.isBlank() || expansionInput.isBlank()) {
                                        onShowMessage("عبارت صوتی و متن جایگزین را وارد کنید.")
                                    } else {
                                        scope.launch {
                                            lexiconRepository.addShortcut(triggerInput, expansionInput)
                                            triggerInput = ""
                                            expansionInput = ""
                                            onShowMessage("میان‌بر صوتی ذخیره شد.")
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (shortcutItems.isEmpty()) {
                    item {
                        ModernCard {
                            Text(
                                "هنوز میان‌بر صوتی تعریف نشده است. مثلاً عبارت «آدرس من» را به آدرس کامل خود وصل کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(shortcutItems, key = { it.id }) { item ->
                        ModernCard(contentPadding = PaddingValues(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    StatusPill(item.triggerPhrase, BrandCyan.copy(alpha = 0.16f), BrandCyan)
                                    Text(item.expansionText, style = MaterialTheme.typography.bodyMedium)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(onClick = { scope.launch { lexiconRepository.deleteShortcutById(item.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = StatusError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LexiconTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}
