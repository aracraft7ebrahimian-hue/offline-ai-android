package com.offlineai.app.model.modules

import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.model.AiModelModule
import com.offlineai.app.model.ModelArtifact
import com.offlineai.app.model.ModelCapability

/**
 * Active Module 1A: Persian Speech-to-Text recognizer (TinyASR fa.tzf.gz).
 */
object PersianAsrModelModule : AiModelModule {
    override val id: String = "tinyasr_fa"
    override val nameFa: String = "موتور تبدیل صدای فارسی به متن"
    override val subtitleFa: String = "تبدیل دقیق گفتار فارسی با نقطه‌گذاری و تایم‌استمپ"
    override val descriptionFa: String =
        "موتور سبک و سریع تبدیل صدا به متن فارسی، بهینه برای ضبط زنده، تبدیل فایل صوتی و زیرنویس ویدیو با مصرف رم حدود ۱۰۰ مگابایت."
    override val capability: ModelCapability = ModelCapability.SPEECH_TO_TEXT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "fa_tzf",
            downloadUrl = AppConfig.ASR_FA_URL,
            finalFileName = "fa.tzf",
            expectedCompressedBytes = AppConfig.ASR_FA_COMPRESSED_BYTES,
            expectedUncompressedBytes = AppConfig.ASR_FA_UNCOMPRESSED_BYTES,
            isGzipped = true
        )
    )
}

/**
 * Active Module 1B: Voice Activity Detection (Silero VAD).
 */
object SileroVadModelModule : AiModelModule {
    override val id: String = "silero_vad"
    override val nameFa: String = "تشخیص هوشمند گفتار از سکوت"
    override val subtitleFa: String = "جداسازی صدای انسان از نویز و برش دقیق جملات"
    override val descriptionFa: String =
        "فیلتر سبک تشخیص گفتار برای بهبود دقت ضبط زنده، یادداشت صوتی و تبدیل فایل‌های طولانی."
    override val capability: ModelCapability = ModelCapability.VOICE_ACTIVITY_DETECTION
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "silero_vad_onnx",
            downloadUrl = AppConfig.VAD_URL,
            finalFileName = "silero_vad.onnx",
            expectedCompressedBytes = AppConfig.VAD_COMPRESSED_BYTES,
            expectedUncompressedBytes = AppConfig.VAD_UNCOMPRESSED_BYTES,
            isGzipped = true
        )
    )
}

/**
 * Active Module 2: Shardy Offline Chat & Language Engine (no underlying LLM name exposed in UI).
 */
object OfflineChatModelModule : AiModelModule {
    override val id: String = "qwen35_2b_chat"
    override val nameFa: String = "هسته چت آفلاین شاردی"
    override val subtitleFa: String = "چت، ترجمه، خلاصه‌سازی، اصلاح متن و ایجنت‌های آفلاین"
    override val descriptionFa: String =
        "هسته هوشمند آفلاین شاردی برای پاسخگویی فارسی، ترجمه، خلاصه‌سازی و اجرای ایجنت‌ها روی گوشی‌های ۴ تا ۶ گیگابایت رم بدون نیاز به اینترنت."
    override val capability: ModelCapability = ModelCapability.OFFLINE_CHAT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "shardy_offline_chat_gguf",
            downloadUrl = AppConfig.OFFLINE_CHAT_MODEL_URL,
            finalFileName = "Qwen3.5-2B-Q4_K_M.gguf",
            expectedCompressedBytes = AppConfig.OFFLINE_CHAT_MODEL_BYTES,
            expectedUncompressedBytes = AppConfig.OFFLINE_CHAT_MODEL_BYTES,
            isGzipped = false,
            expectedMagicAscii = "GGUF"
        )
    )
}

/**
 * Active Module 3: Offline Persian + English OCR (tessdata_fast fas + eng).
 */
object OfflineOcrModelModule : AiModelModule {
    override val id: String = "ocr_fa_en"
    override val nameFa: String = "موتور خواندن عکس (فارسی و انگلیسی)"
    override val subtitleFa: String = "استخراج متن از تصاویر گالری و دوربین بدون اینترنت"
    override val descriptionFa: String =
        "بسته سبک تشخیص حروف فارسی و انگلیسی از روی عکس، اسناد و اسکرین‌شات‌ها با اجرای کامل روی گوشی."
    override val capability: ModelCapability = ModelCapability.OFFLINE_OCR
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "ocr_fas",
            downloadUrl = AppConfig.OCR_FA_URL,
            finalFileName = "fas.traineddata",
            expectedCompressedBytes = AppConfig.OCR_FA_BYTES,
            expectedUncompressedBytes = AppConfig.OCR_FA_BYTES,
            isGzipped = false,
            subDir = "tessdata"
        ),
        ModelArtifact(
            id = "ocr_eng",
            downloadUrl = AppConfig.OCR_EN_URL,
            finalFileName = "eng.traineddata",
            expectedCompressedBytes = AppConfig.OCR_EN_BYTES,
            expectedUncompressedBytes = AppConfig.OCR_EN_BYTES,
            isGzipped = false,
            subDir = "tessdata"
        )
    )
}

/**
 * Active Module 4: Offline Semantic Search Embedding Core (multilingual-e5-small GGUF).
 */
object SemanticEmbeddingModelModule : AiModelModule {
    override val id: String = "semantic_search_emb"
    override val nameFa: String = "موتور جستجوی معنایی آفلاین"
    override val subtitleFa: String = "جستجو بر اساس معنی در صداها، چت‌ها، یادداشت‌ها و عکس‌ها"
    override val descriptionFa: String =
        "موتور سبک درک معنایی فارسی و انگلیسی برای پیدا کردن مطالب مرتبط در تاریخچه حتی وقتی کلمه دقیق آن را به یاد ندارید."
    override val capability: ModelCapability = ModelCapability.SEMANTIC_SEARCH
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "semantic_emb_gguf",
            downloadUrl = AppConfig.EMBEDDING_MODEL_URL,
            finalFileName = "semantic_embed_q8.gguf",
            expectedCompressedBytes = AppConfig.EMBEDDING_MODEL_BYTES,
            expectedUncompressedBytes = AppConfig.EMBEDDING_MODEL_BYTES,
            isGzipped = false,
            expectedMagicAscii = "GGUF"
        )
    )
}
