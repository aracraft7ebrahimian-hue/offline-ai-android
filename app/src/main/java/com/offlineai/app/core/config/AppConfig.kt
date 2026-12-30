package com.offlineai.app.core.config

/**
 * Central configuration constants.
 * To rename the app, update [APP_DISPLAY_NAME] here and `app_name` in res/values/strings.xml.
 */
object AppConfig {
    const val APP_DISPLAY_NAME = "آفلاین‌ای‌آی"
    const val APP_VERSION_LABEL = "نسخه ۲٫۰"

    const val TINYASR_FA_URL =
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/fa.tzf.gz"
    const val TINYASR_FA_COMPRESSED_BYTES = 35_815_690L
    const val TINYASR_FA_UNCOMPRESSED_BYTES = 40_114_515L

    const val SILERO_VAD_URL =
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/silero_vad.onnx.gz"
    const val SILERO_VAD_COMPRESSED_BYTES = 1_936_861L
    const val SILERO_VAD_UNCOMPRESSED_BYTES = 2_204_103L

    // Qwen3.5-2B GGUF Q4_K_M (Apache 2.0, ~1.28 GB)
    const val QWEN35_2B_URL =
        "https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/main/Qwen3.5-2B-Q4_K_M.gguf"
    const val QWEN35_2B_BYTES = 1_280_835_840L

    const val DEFAULT_PERSIAN_SYSTEM_PROMPT =
        "تو یک دستیار هوشمند فارسی‌زبان و کاملاً آفلاین هستی. همیشه به فارسی روان و طبیعی پاسخ بده. پاسخ‌هایت کوتاه، دقیق، مفید و بدون تکرار و مقدمه‌چینی اضافی باشد."

    const val AUDIO_SAMPLE_RATE = 16_000
    const val PERSIAN_LANG_CODE = "fa"
    const val DEFAULT_BEAM_SIZE = 4
}
