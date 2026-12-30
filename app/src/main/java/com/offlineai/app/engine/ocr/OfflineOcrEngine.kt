package com.offlineai.app.engine.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.googlecode.tesseract.android.TessBaseAPI
import com.offlineai.app.model.ModelManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class OcrLanguageMode(val tessCode: String, val labelFa: String) {
    PERSIAN_ENGLISH("fas+eng", "فارسی + انگلیسی"),
    PERSIAN_ONLY("fas", "فقط فارسی"),
    ENGLISH_ONLY("eng", "فقط انگلیسی")
}

/**
 * 100% offline Persian & English OCR engine using Tesseract 5 with downloaded tessdata_fast models.
 * Zero models bundled in APK; native instance is recycled after every run to keep RAM minimal.
 */
class OfflineOcrEngine(private val modelManager: ModelManager) {

    suspend fun recognizeText(
        sourceBitmap: Bitmap,
        languageMode: OcrLanguageMode = OcrLanguageMode.PERSIAN_ENGLISH
    ): String = withContext(Dispatchers.IO) {
        val dataParentDir = modelManager.ocrDataParentDir()
            ?: throw IllegalStateException(
                "موتور خواندن عکس هنوز دانلود نشده است. ابتدا از صفحه «مدل‌ها» آن را دریافت کنید (~۴٫۳ مگابایت)."
            )

        val prepared = prepareForOcr(sourceBitmap)
        val tess = TessBaseAPI()
        try {
            val initialized = tess.init(dataParentDir.absolutePath, languageMode.tessCode)
            if (!initialized) {
                throw IllegalStateException("بارگذاری فایل‌های خواندن عکس ناموفق بود. ممکن است فایل مدل ناقص باشد.")
            }
            tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            tess.setImage(prepared)
            val raw = tess.utF8Text.orEmpty()
            cleanOcrOutput(raw)
        } finally {
            runCatching { tess.recycle() }
            if (prepared !== sourceBitmap) {
                runCatching { prepared.recycle() }
            }
        }
    }

    private fun prepareForOcr(src: Bitmap): Bitmap {
        // Bound max dimension to 1800px so 4 GB RAM phones never OOM on 12MP camera photos
        val maxDim = 1800
        val scale = if (src.width > maxDim || src.height > maxDim) {
            minOf(maxDim.toFloat() / src.width, maxDim.toFloat() / src.height)
        } else 1f
        val targetW = (src.width * scale).toInt().coerceAtLeast(1)
        val targetH = (src.height * scale).toInt().coerceAtLeast(1)

        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(src, targetW, targetH, true)
        } else src

        // Mild grayscale + contrast boost improves Persian diacritics & document legibility
        val out = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.25f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(contrastMatrix)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        if (scaled !== src) scaled.recycle()
        return out
    }

    private fun cleanOcrOutput(raw: String): String {
        return raw
            .replace("\r\n", "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}
