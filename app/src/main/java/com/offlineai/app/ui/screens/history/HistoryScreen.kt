package com.offlineai.app.ui.screens.history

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import com.offlineai.app.ui.components.ShardyTextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.chat.ChatSessionEntity
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.core.storage.history.TranscriptionEntity
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    historyRepository: HistoryRepository,
    chatRepository: ChatRepository,
    onOpenResult: (Long) -> Unit,
    onOpenChatSession: (Long) -> Unit,
    onOpenSemanticSearch: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Records (Voice/Note/OCR/Subtitle/Agent), 1 = Chats
    var query by remember { mutableStateOf("") }

    val records by remember(query) { historyRepository.search(query) }.collectAsState(initial = emptyList())
    val chatSessions by remember(query) { chatRepository.observeSessions(query) }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var pendingDeleteRecord by remember { mutableStateOf<TranscriptionEntity?>(null) }
    var pendingDeleteChat by remember { mutableStateOf<ChatSessionEntity?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    val activeCount = if (selectedTab == 0) records.size else chatSessions.size
    val extended = LocalExtendedColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "تاریخچه",
            subtitle = if (activeCount == 0) "تمام داده‌ها فقط در گوشی شما نگهداری می‌شوند"
            else "${PersianFormat.number(activeCount)} مورد ذخیره‌شده",
            actions = {
                if (activeCount > 0) {
                    IconButton(onClick = { showDeleteAllDialog = true }) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "حذف همه", tint = StatusError)
                    }
                }
            }
        )

        // Semantic Search Entry Banner
        OutlinedButton(
            onClick = onOpenSemanticSearch,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("جستجوی معنایی در کل تاریخچه", color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        // Two-Tab Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(extended.surfaceElevated)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HistoryTabPill(
                label = "صدا، یادداشت و ابزارها (${PersianFormat.number(records.size)})",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f)
            )
            HistoryTabPill(
                label = "گفتگوهای چت (${PersianFormat.number(chatSessions.size)})",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        // Search Bar
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(if (selectedTab == 0) "جستجو در عنوان، متن و برچسب..." else "جستجو در گفتگوهای آفلاین و آنلاین...")
            },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = BrandCyan) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "پاک کردن")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = extended.cardBorder,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp)
        )

        if (selectedTab == 0) {
            if (records.isEmpty()) {
                EmptyHistoryPlaceholder(
                    title = if (query.isBlank()) "هنوز موردی ذخیره نشده است" else "نتیجه‌ای برای «$query» پیدا نشد",
                    subtitle = "صداها، یادداشت‌های هوشمند، متن‌های OCR، زیرنویس‌ها و خروجی ایجنت‌ها اینجا ذخیره می‌شوند."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(records, key = { it.id }) { item ->
                        HistoryItemCard(
                            entity = item,
                            onOpen = { onOpenResult(item.id) },
                            onRequestDelete = { pendingDeleteRecord = item }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        } else {
            if (chatSessions.isEmpty()) {
                EmptyHistoryPlaceholder(
                    title = if (query.isBlank()) "هنوز گفتگویی ذخیره نشده است" else "نتیجه‌ای برای «$query» پیدا نشد",
                    subtitle = "گفتگوهای شاردی آفلاین و شاردی آنلاین هر دو با برچسب مشخص اینجا ذخیره می‌شوند."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(chatSessions, key = { it.id }) { session ->
                        ChatSessionHistoryCard(
                            session = session,
                            onOpen = { onOpenChatSession(session.id) },
                            onRequestDelete = { pendingDeleteChat = session }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        }
    }

    pendingDeleteRecord?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRecord = null },
            title = { Text("حذف این مورد؟") },
            text = { Text("«${target.title}» از تاریخچه گوشی حذف خواهد شد.") },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        pendingDeleteRecord = null
                        scope.launch {
                            historyRepository.deleteById(target.id)
                            onShowMessage("مورد انتخاب‌شده حذف شد.")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) { Text("حذف") }
            },
            dismissButton = {
                ShardyTextButton(onClick = { pendingDeleteRecord = null }) { Text("انصراف") }
            }
        )
    }

    pendingDeleteChat?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteChat = null },
            title = { Text("حذف این گفتگو؟") },
            text = { Text("گفتگوی «${target.title}» و تمام پیام‌های آن حذف می‌شوند.") },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        pendingDeleteChat = null
                        scope.launch {
                            chatRepository.deleteSession(target.id)
                            onShowMessage("گفتگو حذف شد.")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) { Text("حذف") }
            },
            dismissButton = {
                ShardyTextButton(onClick = { pendingDeleteChat = null }) { Text("انصراف") }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text(if (selectedTab == 0) "حذف تمام موارد؟" else "حذف تمام گفتگوهای چت؟") },
            text = { Text("این عملیات قابل بازگشت نیست و موارد انتخاب‌شده به‌طور کامل پاک می‌شوند.") },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        showDeleteAllDialog = false
                        scope.launch {
                            if (selectedTab == 0) {
                                historyRepository.deleteAll()
                                onShowMessage("تاریخچه موارد پاک شد.")
                            } else {
                                chatRepository.deleteAllSessions()
                                onShowMessage("تاریخچه گفتگوهای چت پاک شد.")
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) { Text("حذف همه") }
            },
            dismissButton = {
                ShardyTextButton(onClick = { showDeleteAllDialog = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun HistoryTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyHistoryPlaceholder(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(LocalExtendedColors.current.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = LocalExtendedColors.current.textMuted, modifier = Modifier.size(34.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LocalExtendedColors.current.textMuted, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ChatSessionHistoryCard(
    session: ChatSessionEntity,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val isOnline = session.mode == "ONLINE"
    val badgeColor = if (isOnline) BrandViolet else StatusSuccess

    ModernCard(onClick = onOpen, contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Forum, contentDescription = null, tint = badgeColor, modifier = Modifier.size(21.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(session.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = if (isOnline) "شاردی آنلاین" else "شاردی آفلاین",
                        containerColor = badgeColor.copy(alpha = 0.15f),
                        contentColor = badgeColor
                    )
                    Text(
                        text = JalaliCalendar.formatDateTime(session.updatedAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalExtendedColors.current.textMuted
                    )
                }
            }
            IconButton(onClick = onRequestDelete, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف گفتگو", tint = LocalExtendedColors.current.textMuted, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun HistoryItemCard(
    entity: TranscriptionEntity,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val (icon, accent, defaultLabel) = when {
        entity.sourceType == "FLOATING" -> Triple(Icons.Outlined.Mic, BrandTurquoise, "شناور")
        entity.sourceType == "NOTE" -> Triple(Icons.Outlined.EditNote, BrandTurquoise, "یادداشت هوشمند")
        entity.sourceType == "OCR" -> Triple(Icons.Outlined.DocumentScanner, BrandCyan, "عکس به متن")
        entity.sourceType == "SUBTITLE" -> Triple(Icons.Outlined.Subtitles, BrandViolet, "زیرنویس ویدیو")
        entity.sourceType == "TRANSLATION" -> Triple(Icons.Outlined.Translate, BrandCyan, "ترجمه آفلاین")
        entity.sourceType.startsWith("AGENT_") -> Triple(Icons.Outlined.AutoAwesome, BrandViolet, "ایجنت آفلاین")
        entity.sourceType == "FILE" -> Triple(Icons.Outlined.AudioFile, BrandViolet, "فایل صوتی")
        else -> Triple(Icons.Outlined.Mic, BrandCyan, "ضبط زنده")
    }
    val tag = entity.tagLabel.ifBlank { defaultLabel }

    ModernCard(onClick = onOpen, contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(entity.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(JalaliCalendar.formatDateTime(entity.createdAtMillis), style = MaterialTheme.typography.labelSmall, color = LocalExtendedColors.current.textMuted)
                }
                IconButton(onClick = onRequestDelete, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = LocalExtendedColors.current.textMuted, modifier = Modifier.size(20.dp))
                }
            }

            Text(
                text = entity.summaryText.ifBlank { entity.text },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(tag, accent.copy(alpha = 0.14f), accent)
                if (entity.durationSeconds > 0f) {
                    Text(
                        text = "مدت: ${PersianFormat.durationSeconds(entity.durationSeconds)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalExtendedColors.current.textMuted
                    )
                }
            }
        }
    }
}
