package com.offlineai.app.ui.screens.history

import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.format.PersianFormat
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
    onOpenResult: (Long) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val items by remember(query) { historyRepository.search(query) }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var pendingDeleteSingle by remember { mutableStateOf<TranscriptionEntity?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "تاریخچه",
            subtitle = if (items.isEmpty()) "متن‌های ذخیره‌شده روی دستگاه شما"
            else "${PersianFormat.number(items.size)} مورد ذخیره‌شده",
            actions = {
                if (items.isNotEmpty()) {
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

        // Search Bar
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("جستجو در متن‌ها و عنوان‌ها...") },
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
                unfocusedBorderColor = LocalExtendedColors.current.cardBorder,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
        )

        if (items.isEmpty()) {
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
                        text = if (query.isBlank()) "هنوز متنی در تاریخچه ذخیره نشده است" else "نتیجه‌ای برای «$query» پیدا نشد",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "پس از ضبط زنده یا تبدیل فایل صوتی، متن‌های شما به‌صورت خودکار و کاملاً محلی اینجا ذخیره می‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalExtendedColors.current.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    HistoryItemCard(
                        entity = item,
                        onOpen = { onOpenResult(item.id) },
                        onRequestDelete = { pendingDeleteSingle = item }
                    )
                }
                item { Spacer(modifier = Modifier.height(8.dp)) }
            }
        }
    }

    pendingDeleteSingle?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSingle = null },
            title = { Text("حذف این متن؟") },
            text = { Text("«${target.title}» از تاریخچه گوشی حذف خواهد شد.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSingle = null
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
                TextButton(onClick = { pendingDeleteSingle = null }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("حذف کامل تاریخچه؟") },
            text = { Text("تمام متن‌های ذخیره‌شده به‌صورت دائمی حذف می‌شوند.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllDialog = false
                        scope.launch {
                            historyRepository.deleteAll()
                            onShowMessage("کل تاریخچه حذف شد.")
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
