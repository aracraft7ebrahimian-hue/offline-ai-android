package com.offlineai.app.model.modules

import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.model.AiModelModule
import com.offlineai.app.model.ModelArtifact
import com.offlineai.app.model.ModelCapability

// =============================================================================
// SECTION 1: SPEECH-TO-TEXT (3 tiers: سریع / دقیق / سنگین) — No vendor names in UI
// =============================================================================

/**
 * ASR Tier 1 — Fast & Default (backed by Reza2kn/Shenava-Rizeh-v1.6 + silero_vad.onnx).
 * Always used for Floating Voice Icon, Live Recording, and Smart Voice Notes.
 */
object PersianAsrModelModule : AiModelModule {
    override val id: String = "tinyasr_fa"
    override val nameFa: String = "صوت به متن سریع"
    override val shortTierFa: String = "سریع"
    override val subtitleFa: String = "آیکون شناور، ضبط زنده و یادداشت صوتی"
    override val descriptionFa: String =
        "سبک‌ترین و سریع‌ترین موتور تبدیل صدای فارسی برای آیکون شناور، ضبط زنده و یادداشت صوتی روی گوشی‌های ۴ گیگ رم."
    override val ramRequiredFa: String = "۴ گیگ"
    override val speedLabelFa: String = "بسیار سریع"
    override val accuracyLabelFa: String = "بالا"
    override val isDefaultInGroup: Boolean = true
    override val capability: ModelCapability = ModelCapability.SPEECH_TO_TEXT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "asr_fast_tzf",
            downloadUrl = AppConfig.ASR_FAST_URL,
            finalFileName = "shenava-rizeh-v1.6.tzf",
            expectedCompressedBytes = AppConfig.ASR_FAST_BYTES,
            expectedUncompressedBytes = AppConfig.ASR_FAST_BYTES,
            isGzipped = false,
            expectedSha256 = AppConfig.ASR_FAST_SHA256
        ),
        ModelArtifact(
            id = "asr_fast_vad",
            downloadUrl = AppConfig.VAD_URL,
            finalFileName = "silero_vad.onnx",
            expectedCompressedBytes = AppConfig.VAD_BYTES,
            expectedUncompressedBytes = AppConfig.VAD_BYTES,
            isGzipped = false,
            expectedSha256 = AppConfig.VAD_SHA256
        )
    )
}

/**
 * Legacy compatibility alias kept only so callers checking `SileroVadModelModule.id` compile cleanly.
 * Not registered as a separate card in ModelManager (VAD is bundled cleanly inside `PersianAsrModelModule`).
 */
object SileroVadModelModule : AiModelModule {
    override val id: String = "tinyasr_fa"
    override val nameFa: String = PersianAsrModelModule.nameFa
    override val subtitleFa: String = PersianAsrModelModule.subtitleFa
    override val descriptionFa: String = PersianAsrModelModule.descriptionFa
    override val capability: ModelCapability = ModelCapability.VOICE_ACTIVITY_DETECTION
    override val artifacts: List<ModelArtifact> = PersianAsrModelModule.artifacts
}

/**
 * ASR Tier 2 — Accurate (backed by Reza2kn/Shenava-Koochik-v1.5-RNNT-sherpa-onnx int8).
 * Best accuracy for audio files, video subtitles, and interviews.
 */
object AccurateAsrModelModule : AiModelModule {
    override val id: String = "asr_accurate"
    override val nameFa: String = "صوت به متن دقیق"
    override val shortTierFa: String = "دقیق"
    override val subtitleFa: String = "فایل صوتی، زیرنویس ویدیو و مصاحبه"
    override val descriptionFa: String =
        "دقیق‌ترین بسته تبدیل فایل صوتی و زیرنویس فارسی روی گوشی؛ مناسب مصاحبه، فایل‌های مهم و ویدیوها."
    override val ramRequiredFa: String = "۴ گیگ"
    override val speedLabelFa: String = "سریع"
    override val accuracyLabelFa: String = "بسیار بالا"
    override val capability: ModelCapability = ModelCapability.SPEECH_TO_TEXT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "asr_acc_encoder",
            downloadUrl = AppConfig.ASR_ACCURATE_ENCODER_URL,
            finalFileName = "encoder.int8.onnx",
            expectedCompressedBytes = AppConfig.ASR_ACCURATE_ENCODER_BYTES,
            expectedUncompressedBytes = AppConfig.ASR_ACCURATE_ENCODER_BYTES,
            isGzipped = false,
            expectedSha256 = AppConfig.ASR_ACCURATE_ENCODER_SHA256
        ),
        ModelArtifact(
            id = "asr_acc_decoder",
            downloadUrl = AppConfig.ASR_ACCURATE_DECODER_URL,
            finalFileName = "decoder.int8.onnx",
            expectedCompressedBytes = AppConfig.ASR_ACCURATE_DECODER_BYTES,
            expectedUncompressedBytes = AppConfig.ASR_ACCURATE_DECODER_BYTES,
            isGzipped = false,
            expectedSha256 = AppConfig.ASR_ACCURATE_DECODER_SHA256
        ),
        ModelArtifact(
            id = "asr_acc_joiner",
            downloadUrl = AppConfig.ASR_ACCURATE_JOINER_URL,
            finalFileName = "joiner.int8.onnx",
            expectedCompressedBytes = AppConfig.ASR_ACCURATE_JOINER_BYTES,
            expectedUncompressedBytes = AppConfig.ASR_ACCURATE_JOINER_BYTES,
            isGzipped = false,
            expectedSha256 = AppConfig.ASR_ACCURATE_JOINER_SHA256
        ),
        ModelArtifact(
            id = "asr_acc_tokens",
            downloadUrl = AppConfig.ASR_ACCURATE_TOKENS_URL,
            finalFileName = "tokens.txt",
            expectedCompressedBytes = AppConfig.ASR_ACCURATE_TOKENS_BYTES,
            expectedUncompressedBytes = AppConfig.ASR_ACCURATE_TOKENS_BYTES,
            isGzipped = false,
            expectedSha256 = AppConfig.ASR_ACCURATE_TOKENS_SHA256
        )
    )
}

/**
 * ASR Tier 3 — Heavy (backed by Persian Whisper Turbo v6 GGML q5_0 via whisper.cpp).
 * Recommended for 6 GB+ RAM devices on long lectures, podcasts, and speeches.
 */
object HeavyAsrModelModule : AiModelModule {
    override val id: String = "asr_heavy"
    override val nameFa: String = "صوت به متن سنگین"
    override val shortTierFa: String = "سنگین"
    override val subtitleFa: String = "فایل‌های بلند مثل درس، سخنرانی و پادکست"
    override val descriptionFa: String =
        "بسته قدرتمند برای تبدیل فایل‌های صوتی و ویدیویی طولانی مثل درس، سخنرانی و پادکست روی گوشی‌های ۶ گیگ رم به بالا."
    override val ramRequiredFa: String = "۶ گیگ+"
    override val speedLabelFa: String = "متوسط"
    override val accuracyLabelFa: String = "خیلی بالا"
    override val requiresHighRamWarning: Boolean = true
    override val highRamWarningFa: String =
        "حجم دانلود این بسته حدود ۵۷۴ مگابایت است و فقط برای گوشی‌های دارای ۶ گیگابایت رم به بالا پیشنهاد می‌شود. روی گوشی‌های ضعیف‌تر پردازش آن کند خواهد بود. آیا ادامه می‌دهید؟"
    override val capability: ModelCapability = ModelCapability.SPEECH_TO_TEXT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "asr_heavy_ggml",
            downloadUrl = AppConfig.ASR_HEAVY_URL,
            finalFileName = "ggml-persian-v3-turbo-v6-q5_0.bin",
            expectedCompressedBytes = AppConfig.ASR_HEAVY_BYTES,
            expectedUncompressedBytes = AppConfig.ASR_HEAVY_BYTES,
            isGzipped = false,
            expectedSha256 = AppConfig.ASR_HEAVY_SHA256
        )
    )
}

// =============================================================================
// SECTION 2: OFFLINE CHAT (3 tiers: سریع / استدلال / دقیق) — All GGUF via llama.cpp
// =============================================================================

/**
 * Chat Tier 1 — Fast & Default (backed by Qwen3.5-2B Q4_K_M GGUF).
 */
object OfflineChatModelModule : AiModelModule {
    override val id: String = "qwen35_2b_chat"
    override val nameFa: String = "چت آفلاین سریع"
    override val shortTierFa: String = "سریع"
    override val subtitleFa: String = "گفتگوی روزمره، ترجمه و خلاصه‌سازی سریع"
    override val descriptionFa: String =
        "فارسی روان و پاسخ‌های سریع و کوتاه؛ بهینه برای گفتگوی روزمره، ترجمه و خلاصه‌سازی روی گوشی‌های ۴ گیگ رم."
    override val ramRequiredFa: String = "۴ گیگ"
    override val speedLabelFa: String = "سریع"
    override val accuracyLabelFa: String = "خوب"
    override val isDefaultInGroup: Boolean = true
    override val capability: ModelCapability = ModelCapability.OFFLINE_CHAT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "shardy_chat_fast_gguf",
            downloadUrl = AppConfig.OFFLINE_CHAT_MODEL_URL,
            finalFileName = "Qwen3.5-2B-Q4_K_M.gguf",
            expectedCompressedBytes = AppConfig.OFFLINE_CHAT_MODEL_BYTES,
            expectedUncompressedBytes = AppConfig.OFFLINE_CHAT_MODEL_BYTES,
            isGzipped = false,
            expectedMagicAscii = "GGUF",
            expectedSha256 = AppConfig.OFFLINE_CHAT_MODEL_SHA256
        )
    )
}

/**
 * Chat Tier 2 — Reasoning (backed by DeepSeek-R1-Distill-Qwen-1.5B Q4_K_M GGUF).
 * Hides internal thinking by default with an optional «نمایش فکر» toggle button.
 */
object ReasoningChatModelModule : AiModelModule {
    override val id: String = "chat_reasoning"
    override val nameFa: String = "چت آفلاین استدلال"
    override val shortTierFa: String = "استدلال"
    override val subtitleFa: String = "ریاضی، منطق و تحلیل مرحله‌به‌مرحله"
    override val descriptionFa: String =
        "ویژه حل مسائل ریاضی و استدلال قدم‌به‌قدم؛ روند فکر کردن به‌صورت پیش‌فرض پنهان است و با دکمه «نمایش فکر» قابل دیدن است."
    override val ramRequiredFa: String = "۴ گیگ"
    override val speedLabelFa: String = "سریع"
    override val accuracyLabelFa: String = "تحلیلی"
    override val capability: ModelCapability = ModelCapability.OFFLINE_CHAT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "shardy_chat_reasoning_gguf",
            downloadUrl = AppConfig.CHAT_REASONING_MODEL_URL,
            finalFileName = "DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            expectedCompressedBytes = AppConfig.CHAT_REASONING_MODEL_BYTES,
            expectedUncompressedBytes = AppConfig.CHAT_REASONING_MODEL_BYTES,
            isGzipped = false,
            expectedMagicAscii = "GGUF",
            expectedSha256 = AppConfig.CHAT_REASONING_MODEL_SHA256
        )
    )
}

/**
 * Chat Tier 3 — Accurate (backed by Gemma 4 E2B QAT Q4 GGUF).
 * Recommended for 6 GB+ RAM devices for richer, more accurate answers.
 */
object AccurateChatModelModule : AiModelModule {
    override val id: String = "chat_accurate"
    override val nameFa: String = "چت آفلاین دقیق"
    override val shortTierFa: String = "دقیق"
    override val subtitleFa: String = "پاسخ‌های کامل‌تر، عمیق‌تر و دقیق‌تر"
    override val descriptionFa: String =
        "دقیق‌ترین بسته چت آفلاین شاردی برای پاسخ‌های کامل‌تر و عمیق‌تر؛ مناسب گوشی‌های دارای ۶ گیگابایت رم به بالا."
    override val ramRequiredFa: String = "۶ گیگ+"
    override val speedLabelFa: String = "متوسط"
    override val accuracyLabelFa: String = "بسیار بالا"
    override val requiresHighRamWarning: Boolean = true
    override val highRamWarningFa: String =
        "حجم دانلود این بسته حدود ۲٫۴ گیگابایت است و برای اجرای روان به گوشی با ۶ گیگابایت رم به بالا و فضای خالی کافی نیاز دارد. آیا دانلود شروع شود؟"
    override val capability: ModelCapability = ModelCapability.OFFLINE_CHAT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "shardy_chat_accurate_gguf",
            downloadUrl = AppConfig.CHAT_ACCURATE_MODEL_URL,
            finalFileName = "gemma-4-E2B-it-qat-UD-Q4_K_XL.gguf",
            expectedCompressedBytes = AppConfig.CHAT_ACCURATE_MODEL_BYTES,
            expectedUncompressedBytes = AppConfig.CHAT_ACCURATE_MODEL_BYTES,
            isGzipped = false,
            expectedMagicAscii = "GGUF",
            expectedSha256 = AppConfig.CHAT_ACCURATE_MODEL_SHA256
        )
    )
}

// =============================================================================
// SECTION 3: AUXILIARY OFFLINE TOOLS (Voice TTS, OCR, Semantic Search)
// =============================================================================

/**
 * Offline Persian Neural TTS (UI name strictly «صدای شاردی»).
 */
object PersianTtsModelModule : AiModelModule {
    override val id: String = "shardy_voice_tts"
    override val nameFa: String = "صدای شاردی"
    override val shortTierFa: String = "صدا"
    override val subtitleFa: String = "خواندن طبیعی متن فارسی بدون اینترنت"
    override val descriptionFa: String =
        "تبدیل متن به صدای فارسی کاملاً آفلاین با پخش جمله‌به‌جمله، تنظیم سرعت و ذخیره فایل صوتی."
    override val ramRequiredFa: String = "۴ گیگ"
    override val speedLabelFa: String = "بسیار سریع"
    override val accuracyLabelFa: String = "طبیعی"
    override val capability: ModelCapability = ModelCapability.TEXT_TO_SPEECH
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "shardy_tts_onnx",
            downloadUrl = AppConfig.TTS_FA_ONNX_URL,
            finalFileName = "fa_IR-mana-medium.onnx",
            expectedCompressedBytes = AppConfig.TTS_FA_ONNX_BYTES,
            expectedUncompressedBytes = AppConfig.TTS_FA_ONNX_BYTES,
            isGzipped = false,
            expectedSha256 = AppConfig.TTS_FA_ONNX_SHA256
        ),
        ModelArtifact(
            id = "shardy_tts_config",
            downloadUrl = AppConfig.TTS_FA_CONFIG_URL,
            finalFileName = "fa_IR-mana-medium.onnx.json",
            expectedCompressedBytes = AppConfig.TTS_FA_CONFIG_BYTES,
            expectedUncompressedBytes = AppConfig.TTS_FA_CONFIG_BYTES,
            isGzipped = false,
            expectedSha256 = AppConfig.TTS_FA_CONFIG_SHA256
        )
    )
}

/**
 * Offline English Neural TTS (UI name strictly «صدای شاردی — English»).
 */
object EnglishTtsModelModule : AiModelModule {
    override val id: String = "shardy_voice_tts_en"
    override val nameFa: String = "صدای شاردی • English"
    override val shortTierFa: String = "English"
    override val subtitleFa: String = "خواندن طبیعی متن انگلیسی بدون اینترنت"
    override val descriptionFa: String =
        "تبدیل متن انگلیسی به گفتار طبیعی آفلاین با پخش جریانی و ذخیره فایل صوتی."
    override val ramRequiredFa: String = "۴ گیگ"
    override val speedLabelFa: String = "بسیار سریع"
    override val accuracyLabelFa: String = "طبیعی"
    override val capability: ModelCapability = ModelCapability.TEXT_TO_SPEECH
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "shardy_tts_en_onnx",
            downloadUrl = AppConfig.TTS_EN_ONNX_URL,
            finalFileName = "en_US-lessac-medium.onnx",
            expectedCompressedBytes = AppConfig.TTS_EN_ONNX_BYTES,
            expectedUncompressedBytes = AppConfig.TTS_EN_ONNX_BYTES,
            isGzipped = false
        ),
        ModelArtifact(
            id = "shardy_tts_en_config",
            downloadUrl = AppConfig.TTS_EN_CONFIG_URL,
            finalFileName = "en_US-lessac-medium.onnx.json",
            expectedCompressedBytes = AppConfig.TTS_EN_CONFIG_BYTES,
            expectedUncompressedBytes = AppConfig.TTS_EN_CONFIG_BYTES,
            isGzipped = false
        )
    )
}

/**
 * Offline Arabic Neural TTS (UI name strictly «صدای شاردی — العربية»).
 */
object ArabicTtsModelModule : AiModelModule {
    override val id: String = "shardy_voice_tts_ar"
    override val nameFa: String = "صدای شاردی • العربية"
    override val shortTierFa: String = "العربية"
    override val subtitleFa: String = "خواندن طبیعی متن عربی بدون اینترنت"
    override val descriptionFa: String =
        "تبدیل متن عربی به گفتار طبیعی آفلاین با پخش جریانی و ذخیره فایل صوتی."
    override val ramRequiredFa: String = "۴ گیگ"
    override val speedLabelFa: String = "بسیار سریع"
    override val accuracyLabelFa: String = "طبیعی"
    override val capability: ModelCapability = ModelCapability.TEXT_TO_SPEECH
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "shardy_tts_ar_onnx",
            downloadUrl = AppConfig.TTS_AR_ONNX_URL,
            finalFileName = "ar_JO-kareem-medium.onnx",
            expectedCompressedBytes = AppConfig.TTS_AR_ONNX_BYTES,
            expectedUncompressedBytes = AppConfig.TTS_AR_ONNX_BYTES,
            isGzipped = false
        ),
        ModelArtifact(
            id = "shardy_tts_ar_config",
            downloadUrl = AppConfig.TTS_AR_CONFIG_URL,
            finalFileName = "ar_JO-kareem-medium.onnx.json",
            expectedCompressedBytes = AppConfig.TTS_AR_CONFIG_BYTES,
            expectedUncompressedBytes = AppConfig.TTS_AR_CONFIG_BYTES,
            isGzipped = false
        )
    )
}

/**
 * Offline Persian + English OCR.
 */
object OfflineOcrModelModule : AiModelModule {
    override val id: String = "ocr_fa_en"
    override val nameFa: String = "خواندن عکس و متن"
    override val shortTierFa: String = "عکس"
    override val subtitleFa: String = "استخراج متن فارسی و انگلیسی از تصویر"
    override val descriptionFa: String =
        "بسته سبک تشخیص حروف فارسی و انگلیسی از روی عکس، اسناد و اسکرین‌شات‌ها کاملاً روی گوشی."
    override val ramRequiredFa: String = "۴ گیگ"
    override val speedLabelFa: String = "سریع"
    override val accuracyLabelFa: String = "بالا"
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
 * Offline Semantic Search Embedding Core.
 */
object SemanticEmbeddingModelModule : AiModelModule {
    override val id: String = "semantic_search_emb"
    override val nameFa: String = "جستجوی معنایی آفلاین"
    override val shortTierFa: String = "معنایی"
    override val subtitleFa: String = "جستجو بر اساس معنی در کل تاریخچه"
    override val descriptionFa: String =
        "درک معنایی فارسی و انگلیسی برای پیدا کردن مطالب مرتبط در تاریخچه حتی بدون دانستن کلمه دقیق."
    override val ramRequiredFa: String = "۴ گیگ"
    override val speedLabelFa: String = "سریع"
    override val accuracyLabelFa: String = "بالا"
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
