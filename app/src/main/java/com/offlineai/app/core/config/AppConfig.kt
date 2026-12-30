package com.offlineai.app.core.config

/**
 * Central configuration constants.
 * To rename the app, update [APP_DISPLAY_NAME] here and `app_name` in res/values/strings.xml.
 */
object AppConfig {
    const val APP_DISPLAY_NAME = "آفلاین‌ای‌آی"
    const val APP_VERSION_LABEL = "نسخه ۱٫۰"

    const val TINYASR_FA_URL =
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/fa.tzf.gz"
    const val TINYASR_FA_COMPRESSED_BYTES = 35_815_690L
    const val TINYASR_FA_UNCOMPRESSED_BYTES = 40_114_515L

    const val SILERO_VAD_URL =
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/silero_vad.onnx.gz"
    const val SILERO_VAD_COMPRESSED_BYTES = 1_936_861L
    const val SILERO_VAD_UNCOMPRESSED_BYTES = 2_204_103L

    const val AUDIO_SAMPLE_RATE = 16_000
    const val PERSIAN_LANG_CODE = "fa"
    const val DEFAULT_BEAM_SIZE = 4
}
