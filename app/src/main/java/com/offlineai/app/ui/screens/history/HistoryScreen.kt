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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusError
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    historyRepository: HistoryRepository,
    chatRepository: ChatRepository,
    onOpenResult: (Long) -> Unit,
    onOpenChatSession: (Long) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Voice ASR, 1 = Offline Chat
    var query by remember { mutableStateOf("") }

    val voiceItems by remember(query) { historyRepository.search(query) }.collectAsState(initial = emptyList())
    val chatSessions by remember(query) { chatRepository.observeSessions(query) }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var pendingDeleteVoice by remember { mutableStateOf<TranscriptionEntity?>(null) }
    var pendingDeleteChat by remember { mutableStateOf<ChatSessionEntity?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    val activeCount = if (selectedTab == 0) voiceItems.size else chatSessions.size
    val extended = LocalExtendedColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "تاریخچه",
            subtitle = if (activeCount == 0) {
                if (selectedTab == 0) "متن‌های تبدیل صدا روی دستگاه شما" else "گفتگوهای آفلاین روی دستگاه شما"
            } else {
                "${PersianFormat.number(activeCount)} مورد ذخیره‌شده"
            },
            actions = {
                if (activeCount > 0) {
                    IconButton(onClick = { showDeleteAllDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "حذف همه",
                            tint = StatusError
                        )
                    }
                }
            }
        )

        // Two-Tab Selector: Voice Transcriptions vs Offline Chats
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(extended.surfaceElevated)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HistoryTabPill(
                label = "تبدیل صدا (${PersianFormat.number(voiceItems.size)})",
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
                Text(
                    if (selectedTab == 0) "جستجو در متن‌ها و عنوان‌ها..."
                    else "جستجو در گفتگوهای چت..."
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = BrandCyan
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "پاک کردن جستجو")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BrandCyan,
                unfocusedBorderColor = extended.cardBorder,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
        )

        if (selectedTab == 0) {
            if (voiceItems.isEmpty()) {
                EmptyHistoryPlaceholder(
                    title = if (query.isBlank()) "هنوز متنی در تاریخچه ذخیره نشده است" else "نتیجه‌ای برای «$query» پیدا نشد",
                    subtitle = "پس از ضبط زنده یا تبدیل فایل صوتی، متن‌های شما به‌صورت خودکار و کاملاً محلی اینجا ذخیره می‌شوند."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(voiceItems, key = { it.id }) { item ->
                        HistoryItemCard(
                            entity = item,
                            onOpen = { onOpenResult(item.id) },
                            onRequestDelete = { pendingDeleteVoice = item }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        } else {
            if (chatSessions.isEmpty()) {
                EmptyHistoryPlaceholder(
                    title = if (query.isBlank()) "هنوز گفتگویی ذخیره نشده است" else "نتیجه‌ای برای «$query» پیدا نشد",
                    subtitle = "گفتگوهای چت آفلاین شما به‌صورت خودکار با عنوان پیام اول و تاریخ شمسی اینجا ذخیره می‌شوند."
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

    pendingDeleteVoice?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteVoice = null },
            title = { Text("حذف این متن؟") },
            text = { Text("«${target.title}» از تاریخچه گوشی حذف خواهد شد.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteVoice = null
                        scope.launch {
                            historyRepository.deleteById(target.id)
                            onShowMessage("مورد انتخاب‌شده حذف شد.")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteVoice = null }) {
                    Text("انصراف")
                }
            }
        )
    }

    pendingDeleteChat?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteChat = null },
            title = { Text("حذف این گفتگو؟") },
            text = { Text("گفتگوی «${target.title}» و تمام پیام‌های آن از گوشی حذف می‌شوند.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteChat = null
                        scope.launch {
                            chatRepository.deleteSession(target.id)
                            onShowMessage("گفتگو حذف شد.")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteChat = null }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = {
                Text(if (selectedTab == 0) "حذف کامل تاریخچه صدا؟" else "حذف کامل گفتگوهای چت؟")
            },
            text = {
                Text(
                    if (selectedTab == 0) "تمام متن‌های تبدیل صدا به‌صورت دائمی حذف می‌شوند."
                    else "تمام گفتگوهای چت آفلاین به‌صورت دائمی حذف می‌شوند."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllDialog = false
                        scope.launch {
                            if (selectedTab == 0) {
                                historyRepository.deleteAll()
                                onShowMessage("تاریخچه تبدیل صدا پاک شد.")
                            } else {
                                chatRepository.deleteAllSessions()
                                onShowMessage("تاریخچه گفتگوهای چت پاک شد.")
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) {
                    Text("حذف همه")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text("انصراف")
                }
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
                color = if (selected) BrandCyan.copy(alpha = 0.5f) else Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) BrandCyan else MaterialTheme.colorScheme.onSurfaceVariant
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
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = LocalExtendedColors.current.textMuted,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LocalExtendedColors.current.textMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ChatSessionHistoryCard(
    session: ChatSessionEntity,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit
) {
    ModernCard(
        onClick = onOpen,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BrandViolet.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Forum,
                    contentDescription = null,
                    tint = BrandViolet,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = JalaliCalendar.formatDateTime(session.updatedAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalExtendedColors.current.textMuted
                )
            }
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "حذف گفتگو",
                    tint = LocalExtendedColors.current.textMuted,
                    modifier = Modifier.size(20.dp)
                )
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
    val isFile = entity.sourceType == "FILE"
    val accent = if (isFile) BrandViolet else BrandCyan

    ModernCard(
        onClick = onOpen,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFile) Icons.Outlined.AudioFile else Icons.Outlined.Mic,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entity.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = JalaliCalendar.formatDateTime(entity.createdAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalExtendedColors.current.textMuted
                    )
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف",
                        tint = LocalExtendedColors.current.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = entity.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (isFile) "فایل صوتی" else "ضبط زنده",
                    containerColor = accent.copy(alpha = 0.14f),
                    contentColor = accent
                )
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
