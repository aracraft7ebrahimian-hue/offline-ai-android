package com.offlineai.app.ui.screens.skin

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.storage.skin.MinecraftSkinEntity
import com.offlineai.app.core.storage.skin.MinecraftSkinRepository
import com.offlineai.app.engine.skin.MinecraftSkinGenerator
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val SAMPLE_PROMPTS = listOf(
    "شوالیه سایبرپانک با زره سرمه‌ای و چشم فیروزه‌ای",
    "نینجا مشکی با ماسک و نوار قرمز",
    "جادوگر بنفش با شنل و تاج طلایی",
    "فضانورد سفید با ویزور آبی روشن",
    "گیمر با هودی سبز زمردی و هدفون"
)

@Composable
fun MinecraftSkinScreen(
    skinRepository: MinecraftSkinRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = LocalExtendedColors.current
    val historySkins by skinRepository.observeAll().collectAsState(initial = emptyList())

    var prompt by remember { mutableStateOf("") }
    var variantNonce by remember { mutableIntStateOf(0) }
    var showFlatUv by remember { mutableStateOf(false) }

    var activeFlatBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var activePreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var activeSavedFile by remember { mutableStateOf<File?>(null) }
    var activeStyleLabel by remember { mutableStateOf("") }
    var activePromptLabel by remember { mutableStateOf("") }

    fun generateNew(inputPrompt: String, nonce: Int) {
        val clean = inputPrompt.trim()
        if (clean.isEmpty()) {
            onShowMessage("لطفاً توصیف اسکین (فارسی یا انگلیسی) را وارد کنید.")
            return
        }
        scope.launch {
            val (flat, preview, file, style) = withContext(Dispatchers.Default) {
                val pixels = MinecraftSkinGenerator.generatePixels(clean, nonce)
                val flatBmp = MinecraftSkinGenerator.toFlatBitmap(pixels)
                val charBmp = MinecraftSkinGenerator.composeCharacterPreview(flatBmp)
                val saved = MinecraftSkinGenerator.saveInternalPng(context, flatBmp)
                Quadruple(flatBmp, charBmp, saved, pixels.blueprint.styleLabelFa)
            }
            activeFlatBitmap = flat
            activePreviewBitmap = preview
            activeSavedFile = file
            activeStyleLabel = style
            activePromptLabel = clean
            skinRepository.save(clean, file.absolutePath, style)
            onShowMessage("اسکین ۶۴×۶۴ ماینکرفت آماده شد و در تاریخچه ذخیره گردید.")
        }
    }

    fun loadSavedSkin(entity: MinecraftSkinEntity) {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val f = File(entity.filePath)
                if (!f.exists()) null
                else BitmapFactory.decodeFile(f.absolutePath)?.let { bmp ->
                    Triple(bmp, MinecraftSkinGenerator.composeCharacterPreview(bmp), f)
                }
            }
            if (loaded == null) {
                onShowMessage("فایل این اسکین روی حافظه پیدا نشد.")
            } else {
                activeFlatBitmap = loaded.first
                activePreviewBitmap = loaded.second
                activeSavedFile = loaded.third
                activeStyleLabel = entity.styleLabelFa
                activePromptLabel = entity.prompt
                prompt = entity.prompt
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "ساخت اسکین ماینکرفت",
            subtitle = "خروجی استاندارد ۶۴×۶۴ پیکسلی PNG • ۱۰۰٪ آفلاین",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Prompt input card
            item {
                ModernCard(highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("توصیف اسکین دلخواه (فارسی یا انگلیسی)", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            placeholder = { Text("مثلاً: شوالیه سایبرپانک با زره سرمه‌ای، چشم فیروزه‌ای و تاج طلایی...") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = extended.cardBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SAMPLE_PROMPTS) { sample ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(extended.surfaceElevated)
                                        .border(1.dp, extended.cardBorder, RoundedCornerShape(12.dp))
                                        .clickable { prompt = sample }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(sample, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            GradientActionButton(
                                text = "ساخت اسکین ۶۴×۶۴",
                                icon = Icons.Outlined.AutoAwesome,
                                onClick = {
                                    variantNonce = 0
                                    generateNew(prompt, variantNonce)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (activeFlatBitmap != null) {
                                OutlinedButton(
                                    onClick = {
                                        variantNonce++
                                        generateNew(prompt.ifBlank { activePromptLabel }, variantNonce)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "طرح دیگر", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Pixelated Preview & Export Card
            item {
                val flatBmp = activeFlatBitmap
                val previewBmp = activePreviewBitmap
                if (flatBmp != null && previewBmp != null) {
                    ModernCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("پیش‌نمایش پیکسلی اسکین", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Text(activePromptLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(activeStyleLabel.ifBlank { "۶۴×۶۴ PNG" }, StatusSuccess.copy(alpha = 0.16f), StatusSuccess)
                            }

                            // View mode toggle: Character Front+Back vs Flat 64x64 UV
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(extended.surfaceElevated)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SkinViewTab("نمای کاراکتر (جلو و پشت)", !showFlatUv, { showFlatUv = false }, Modifier.weight(1f))
                                SkinViewTab("فایل تخت ۶۴×۶۴", showFlatUv, { showFlatUv = true }, Modifier.weight(1f))
                            }

                            // Razor-sharp nearest-neighbor pixel preview
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (extended.isDark) Color(0xFF0A1429) else Color(0xFFE2E8F0))
                                    .border(1.dp, extended.cardBorder, RoundedCornerShape(16.dp))
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = (if (showFlatUv) flatBmp else previewBmp).asImageBitmap(),
                                    contentDescription = "پیش‌نمایش اسکین ماینکرفت",
                                    filterQuality = FilterQuality.None,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(if (showFlatUv) 1f else 1.15f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                GradientActionButton(
                                    text = "ذخیره در گالری (PNG)",
                                    icon = Icons.Outlined.Download,
                                    onClick = {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) {
                                                MinecraftSkinGenerator.exportToGallery(context, flatBmp)
                                            }
                                            onShowMessage(
                                                if (ok) "فایل ۶۴×۶۴ در پوشه Pictures/ShardySkins ذخیره شد و آماده ورود در ماینکرفت است."
                                                else "ذخیره در گالری ناموفق بود."
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val file = activeSavedFile ?: return@OutlinedButton
                                        val uri = runCatching {
                                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        }.getOrNull() ?: return@OutlinedButton
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        runCatching { context.startActivity(Intent.createChooser(share, "اشتراک‌گذاری اسکین ماینکرفت")) }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("اشتراک")
                                }
                            }
                        }
                    }
                } else {
                    ModernCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.GridView, contentDescription = null, tint = BrandTurquoise, modifier = Modifier.size(38.dp))
                            Text("هنوز اسکینی ساخته نشده است", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "توصیف دلخواه خود را بنویسید یا یکی از پیشنهادهای آماده را انتخاب کنید تا فایل PNG ۶۴×۶۴ آماده ماینکرفت ساخته شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Skin History Section
            if (historySkins.isNotEmpty()) {
                item {
                    Text("تاریخچه اسکین‌های ساخته‌شده", style = MaterialTheme.typography.titleMedium)
                }
                items(historySkins, key = { it.id }) { item ->
                    val thumb = remember(item.filePath) {
                        val f = File(item.filePath)
                        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.let {
                            MinecraftSkinGenerator.composeCharacterPreview(it)
                        } else null
                    }
                    ModernCard(onClick = { loadSavedSkin(item) }, contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(extended.surfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = null,
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.fillMaxSize().padding(4.dp)
                                    )
                                } else {
                                    Icon(Icons.Outlined.GridView, contentDescription = null, tint = BrandCyan)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.prompt, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(item.styleLabelFa, BrandViolet.copy(alpha = 0.16f), BrandViolet)
                                    Text(
                                        JalaliCalendar.formatDateTime(item.createdAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extended.textMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    skinRepository.delete(item)
                                    onShowMessage("اسکین از تاریخچه حذف شد.")
                                }
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = StatusError)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkinViewTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
