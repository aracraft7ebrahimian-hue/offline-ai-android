package com.offlineai.app.ui.screens.search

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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import com.offlineai.app.ui.components.ShardyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.engine.search.SemanticSearchEngine
import com.offlineai.app.engine.search.SemanticSearchHit
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.SemanticEmbeddingModelModule
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusSuccess
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun SemanticSearchScreen(
    modelManager: ModelManager,
    searchEngine: SemanticSearchEngine,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenResult: (Long) -> Unit,
    onOpenChatSession: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val modelStatuses by modelManager.statuses.collectAsState()
    val isEmbeddingReady = modelStatuses[SemanticEmbeddingModelModule.id] is ModelStatus.Ready

    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var hits by remember { mutableStateOf<List<SemanticSearchHit>>(emptyList()) }

    val extended = LocalExtendedColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "جستجوی معنایی تاریخچه",
            subtitle = "جستجو بر اساس معنی در صداها، چت‌ها، یادداشت‌ها و عکس‌ها",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isEmbeddingReady) {
                item {
                    ModernCard(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("موتور جستجوی معنایی عمیق (~۱۲۵ مگابایت)", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "برای جستجوی دقیق بر اساس مفهوم و مترادف‌ها، موتور جستجوی معنایی را از صفحه «مدل‌ها» دانلود کنید. فعلاً جستجوی هوشمند فارسی فعال است.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ShardyTextButton(onClick = onOpenModels) {
                                Text("دانلود از صفحه مدل‌ها", color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("موضوع یا مفهوم مورد نظر را بنویسید (مثلاً: جلسه هفته آینده، لیست خرید)...") },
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
                            modifier = Modifier.fillMaxWidth()
                        )

                        GradientActionButton(
                            text = if (isSearching) "در حال جستجو..." else "جستجو در کل تاریخچه",
                            icon = Icons.Outlined.Search,
                            enabled = query.isNotBlank() && !isSearching,
                            onClick = {
                                isSearching = true
                                hasSearched = true
                                scope.launch {
                                    hits = searchEngine.search(query)
                                    isSearching = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (isSearching) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ShardyMorphLoadingIndicator(size = 32.dp, color = BrandCyan)
                    }
                }
            } else if (hasSearched && hits.isEmpty()) {
                item {
                    ModernCard {
                        Text(
                            text = "مورد مرتبطی با «$query» در تاریخچه گوشی یافت نشد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.textMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                items(hits, key = { "${it.isChatSession}_${it.id}" }) { hit ->
                    ModernCard(
                        onClick = {
                            if (hit.isChatSession) onOpenChatSession(hit.id) else onOpenResult(hit.id)
                        },
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = hit.kind.labelFa,
                                    containerColor = BrandViolet.copy(alpha = 0.16f),
                                    contentColor = BrandViolet
                                )
                                StatusPill(
                                    text = "تطابق ${PersianFormat.percent(hit.score)}",
                                    containerColor = StatusSuccess.copy(alpha = 0.15f),
                                    contentColor = StatusSuccess
                                )
                            }

                            Text(hit.title, style = MaterialTheme.typography.titleMedium)

                            // Highlighted matching snippet
                            val highlighted = buildAnnotatedString {
                                val text = hit.snippet
                                if (hit.highlightTerms.isEmpty()) {
                                    append(text)
                                } else {
                                    val regex = Regex(
                                        hit.highlightTerms.joinToString("|") { Regex.escape(it) },
                                        RegexOption.IGNORE_CASE
                                    )
                                    var lastIdx = 0
                                    for (match in regex.findAll(text)) {
                                        if (match.range.first > lastIdx) {
                                            append(text.substring(lastIdx, match.range.first))
                                        }
                                        withStyle(
                                            SpanStyle(
                                                background = BrandTurquoise.copy(alpha = 0.28f),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        ) {
                                            append(match.value)
                                        }
                                        lastIdx = match.range.last + 1
                                    }
                                    if (lastIdx < text.length) {
                                        append(text.substring(lastIdx))
                                    }
                                }
                            }
                            Text(
                                text = highlighted,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = JalaliCalendar.formatDateTime(hit.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.textMuted
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
