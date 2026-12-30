package com.offlineai.app.model.modules

import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.model.AiModelModule
import com.offlineai.app.model.ModelArtifact
import com.offlineai.app.model.ModelCapability

/**
 * Active Module 1A: Telegram TinyASR Persian INT4 Zipformer recognizer.
 */
object PersianAsrModelModule : AiModelModule {
    override val id: String = "tinyasr_fa"
    override val nameFa: String = "مدل گفتار فارسی (TinyASR)"
    override val subtitleFa: String = "تبدیل دقیق صدای فارسی به متن با نقطه‌گذاری و تایم‌استمپ"
    override val descriptionFa: String =
        "مدل سبک و سریع Zipformer2 با کوانتیزاسیون ۴ بیتی از TelegramMessenger/TinyASR، بهینه برای اجرا روی گوشی‌های ضعیف با مصرف حدود ۱۰۰ مگابایت رم."
    override val capability: ModelCapability = ModelCapability.SPEECH_TO_TEXT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "fa_tzf",
            downloadUrl = AppConfig.TINYASR_FA_URL,
            finalFileName = "fa.tzf",
            expectedCompressedBytes = AppConfig.TINYASR_FA_COMPRESSED_BYTES,
            expectedUncompressedBytes = AppConfig.TINYASR_FA_UNCOMPRESSED_BYTES,
            isGzipped = true
        )
    )
}

/**
 * Active Module 1B: Silero VAD ONNX model used by TinyASR for accurate speech/silence segmentation.
 */
object SileroVadModelModule : AiModelModule {
    override val id: String = "silero_vad"
    override val nameFa: String = "مدل تشخیص گفتار (Silero VAD)"
    override val subtitleFa: String = "تشخیص هوشمند گفتار از سکوت و برش جملات"
    override val descriptionFa: String =
        "مدل سبک Silero VAD برای تفکیک صدای انسان از نویز و سکوت، مورد نیاز برای ضبط زنده و تبدیل فایل‌های طولانی."
    override val capability: ModelCapability = ModelCapability.VOICE_ACTIVITY_DETECTION
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "silero_vad_onnx",
            downloadUrl = AppConfig.SILERO_VAD_URL,
            finalFileName = "silero_vad.onnx",
            expectedCompressedBytes = AppConfig.SILERO_VAD_COMPRESSED_BYTES,
            expectedUncompressedBytes = AppConfig.SILERO_VAD_UNCOMPRESSED_BYTES,
            isGzipped = true
        )
    )
}

/**
 * Active Module 2: Qwen3.5-2B Q4_K_M GGUF Offline Persian Chat LLM (Apache 2.0, ~1.28 GB).
 */
object OfflineChatModelModule : AiModelModule {
    override val id: String = "qwen35_2b_chat"
    override val nameFa: String = "مدل چت آفلاین (Qwen3.5-2B)"
    override val subtitleFa: String = "گفتگوی فارسی آفلاین با کوانتایز Q4_K_M (لایسنس Apache 2.0)"
    override val descriptionFa: String =
        "مدل زبانی Qwen3.5-2B با کوانتایز Q4_K_M و موتور بومی llama.cpp برای اجرای روان روی گوشی‌های ۴ تا ۶ گیگابایت رم، کاملاً آفلاین و بدون اینترنت."
    override val capability: ModelCapability = ModelCapability.OFFLINE_CHAT
    override val artifacts: List<ModelArtifact> = listOf(
        ModelArtifact(
            id = "qwen35_2b_q4_k_m",
            downloadUrl = AppConfig.QWEN35_2B_URL,
            finalFileName = "Qwen3.5-2B-Q4_K_M.gguf",
            expectedCompressedBytes = AppConfig.QWEN35_2B_BYTES,
            expectedUncompressedBytes = AppConfig.QWEN35_2B_BYTES,
            isGzipped = false
        )
    )
    override val isComingSoon: Boolean = false
}

/**
 * Future Module 3: Offline Persian Text-to-Speech (stub ready for future integration).
 */
object TextToSpeechModelModule : AiModelModule {
    override val id: String = "offline_tts_fa"
    override val nameFa: String = "تبدیل متن به صدا"
    override val subtitleFa: String = "خواندن متون فارسی با صدای طبیعی و آفلاین"
    override val descriptionFa: String =
        "در نسخه‌های آینده تبدیل متن فارسی به صوت طبیعی کاملاً روی دستگاه اضافه خواهد شد."
    override val capability: ModelCapability = ModelCapability.TEXT_TO_SPEECH
    override val artifacts: List<ModelArtifact> = emptyList()
    override val isComingSoon: Boolean = true
    override val downloadSizeBytes: Long = 0L
}
