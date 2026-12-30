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
 * Future Module 2: Offline Persian/Multilingual Chat LLM (stub ready for future integration).
 */
object OfflineChatModelModule : AiModelModule {
    override val id: String = "offline_chat_llm"
    override val nameFa: String = "چت آفلاین هوشمند"
    override val subtitleFa: String = "گفتگو و خلاصه‌سازی متن بدون اینترنت"
    override val descriptionFa: String =
        "در نسخه‌های آینده می‌توانید مدل زبانی کوچک را دانلود کرده و کاملاً آفلاین روی گوشی گفتگو کنید."
    override val capability: ModelCapability = ModelCapability.OFFLINE_CHAT
    override val artifacts: List<ModelArtifact> = emptyList()
    override val isComingSoon: Boolean = true
    override val downloadSizeBytes: Long = 0L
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
