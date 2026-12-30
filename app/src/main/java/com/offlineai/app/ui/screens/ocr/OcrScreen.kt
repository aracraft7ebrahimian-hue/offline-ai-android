package com.offlineai.app.ui.screens.ocr

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.ocr.OcrLanguageMode
import com.offlineai.app.engine.ocr.OfflineOcrEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.OfflineOcrModelModule
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun OcrScreen(
    modelManager: ModelManager,
    ocrEngine: OfflineOcrEngine,
    historyRepository: HistoryRepository,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onSendToChat: (String) -> Unit,
    onSendToTranslate: (String) -> Unit,
    onSendToSummary: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelStatuses by modelManager.statuses.collectAsState()
    val isOcrReady = modelStatuses[OfflineOcrModelModule.id] is ModelStatus.Ready

    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cropX by remember { mutableStateOf(0f..1f) }
    var cropY by remember { mutableStateOf(0f..1f) }
    var showCropControls by remember { mutableStateOf(false) }
    var langMode by remember { mutableStateOf(OcrLanguageMode.PERSIAN_ENGLISH) }
    var extractedText by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showCameraDeniedDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun loadBitmapFromUri(uri: Uri) {
        scope.launch {
            errorMessage = null
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull()
            }
            if (bmp == null) {
                errorMessage = "تصویر انتخاب‌شده قابل خواندن نیست."
            } else {
                loadedBitmap = bmp
                cropX = 0f..1f
                cropY = 0f..1f
                extractedText = ""
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) loadBitmapFromUri(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            loadBitmapFromUri(uri)
        }
    }

    fun launchCameraCapture() {
        val dir = File(context.cacheDir, "ocr_captures").apply { mkdirs() }
        val photoFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraCapture() else showCameraDeniedDialog = true
    }

    val extended = LocalExtendedColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "خواندن عکس و متن (OCR)",
            subtitle = "استخراج آفلاین متن فارسی و انگلیسی از گالری یا دوربین",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!isOcrReady) {
                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("بسته خواندن عکس هنوز دانلود نشده است (~۴٫۳ مگابایت)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "پس از یک‌بار دانلود از صفحه مدل‌ها، استخراج متن فارسی و انگلیسی از عکس کاملاً بدون اینترنت انجام می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                GradientActionButton(
                                    text = "دانلود بسته OCR",
                                    onClick = { modelManager.startDownload(OfflineOcrModelModule.id) },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = onOpenModels,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(52.dp)
                                ) { Text("مدل‌ها") }
                            }
                        }
                    }
                }
            }

            // Pick from Gallery or Camera
            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GradientActionButton(
                                text = "انتخاب از گالری",
                                icon = Icons.Outlined.PhotoLibrary,
                                onClick = { galleryLauncher.launch("image/*") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) launchCameraCapture()
                                    else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("دوربین")
                            }
                        }

                        // Language mode selector
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(extended.surfaceElevated)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OcrLanguageMode.entries.forEach { mode ->
                                val selected = langMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                                        .clickable { langMode = mode }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.labelFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else extended.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Preview + Interactive Crop Overlay
            loadedBitmap?.let { bmp ->
                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("پیش‌نمایش و برش عکس", style = MaterialTheme.typography.titleSmall)
                                ShardyTextButton(onClick = { showCropControls = !showCropControls }) {
                                    Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (showCropControls) "بستن برش" else "تنظیم برش")
                                }
                            }

                            val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.6f, 2.0f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(aspect)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "عکس انتخاب‌شده",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val left = size.width * cropX.start
                                    val right = size.width * cropX.endInclusive
                                    val top = size.height * cropY.start
                                    val bottom = size.height * cropY.endInclusive
                                    drawRect(
                                        color = BrandCyan,
                                        topLeft = Offset(left, top),
                                        size = Size((right - left).coerceAtLeast(2f), (bottom - top).coerceAtLeast(2f)),
                                        style = Stroke(width = 3.dp.toPx())
                                    )
                                }
                            }

                            if (showCropControls) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("برش افقی (چپ و راست)", style = MaterialTheme.typography.labelSmall, color = extended.textMuted)
                                    RangeSlider(
                                        value = cropX,
                                        onValueChange = { range ->
                                            if (range.endInclusive - range.start >= 0.1f) cropX = range
                                        },
                                        valueRange = 0f..1f
                                    )
                                    Text("برش عمودی (بالا و پایین)", style = MaterialTheme.typography.labelSmall, color = extended.textMuted)
                                    RangeSlider(
                                        value = cropY,
                                        onValueChange = { range ->
                                            if (range.endInclusive - range.start >= 0.1f) cropY = range
                                        },
                                        valueRange = 0f..1f
                                    )
                                }
                            }

                            if (isProcessing) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ShardyMorphLoadingIndicator(size = 22.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("در حال استخراج متن از تصویر (آفلاین)...", style = MaterialTheme.typography.bodySmall)
                                }
                            } else {
                                GradientActionButton(
                                    text = "استخراج متن از عکس",
                                    icon = Icons.Outlined.DocumentScanner,
                                    enabled = isOcrReady,
                                    onClick = {
                                        isProcessing = true
                                        errorMessage = null
                                        scope.launch {
                                            try {
                                                val cropped = cropBitmap(bmp, cropX, cropY)
                                                val text = ocrEngine.recognizeText(cropped, langMode)
                                                if (cropped !== bmp) cropped.recycle()
                                                if (text.isBlank()) {
                                                    errorMessage = "متن خوانایی در این بخش از تصویر تشخیص داده نشد. سعی کنید ناحیه متن را دقیق‌تر برش بزنید."
                                                } else {
                                                    extractedText = text
                                                    historyRepository.saveNew(
                                                        title = "متن عکس: ${text.replace('\n', ' ').take(28)}",
                                                        text = text,
                                                        sourceType = "OCR",
                                                        tagLabel = "عکس به متن",
                                                        summaryText = text.take(140)
                                                    )
                                                    onShowMessage("متن تصویر استخراج و در تاریخچه ذخیره شد.")
                                                }
                                            } catch (e: Exception) {
                                                errorMessage = e.message ?: "خطا در خواندن متن تصویر."
                                            } finally {
                                                isProcessing = false
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    ModernCard(contentPadding = PaddingValues(14.dp)) {
                        Text(errorMessage ?: "", style = MaterialTheme.typography.bodySmall, color = LocalExtendedColors.current.statusErrorText)
                    }
                }
            }

            // Editable OCR Output + Direct Handoffs to Chat, Translate, Summary
            if (extractedText.isNotBlank()) {
                item {
                    ModernCard(highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = extractedText,
                                onValueChange = { extractedText = it },
                                label = { Text("متن استخراج‌شده (قابل ویرایش)") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = outputFontSizeSp.sp,
                                    lineHeight = (outputFontSizeSp * 1.65f).sp
                                ),
                                minLines = 4,
                                maxLines = 12,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onSendToChat(extractedText) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Forum, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("ارسال به چت")
                                }
                                OutlinedButton(
                                    onClick = { onSendToTranslate(extractedText) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Translate, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("ترجمه")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onSendToSummary(extractedText) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("خلاصه")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Shardy OCR", extractedText))
                                        onShowMessage("متن کپی شد.")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("کپی")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, extractedText)
                                        }
                                        context.startActivity(Intent.createChooser(share, "اشتراک‌گذاری متن"))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("اشتراک")
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showCameraDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showCameraDeniedDialog = false },
            title = { Text("دسترسی دوربین داده نشده است") },
            text = { Text("برای عکاسی مستقیم از متن‌ها، اجازه دوربین را از تنظیمات گوشی فعال کنید یا از گالری عکس انتخاب کنید.") },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        showCameraDeniedDialog = false
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                        )
                    }
                ) { Text("تنظیمات") }
            },
            dismissButton = {
                ShardyTextButton(onClick = { showCameraDeniedDialog = false }) { Text("بستن") }
            }
        )
    }
}

private fun cropBitmap(
    src: Bitmap,
    xRange: ClosedFloatingPointRange<Float>,
    yRange: ClosedFloatingPointRange<Float>
): Bitmap {
    val left = (src.width * xRange.start).toInt().coerceIn(0, src.width - 1)
    val top = (src.height * yRange.start).toInt().coerceIn(0, src.height - 1)
    val width = (src.width * (xRange.endInclusive - xRange.start)).toInt().coerceIn(1, src.width - left)
    val height = (src.height * (yRange.endInclusive - yRange.start)).toInt().coerceIn(1, src.height - top)
    if (left == 0 && top == 0 && width == src.width && height == src.height) return src
    return Bitmap.createBitmap(src, left, top, width, height)
}
