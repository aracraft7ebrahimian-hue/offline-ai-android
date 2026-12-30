package com.offlineai.app.core.config

/**
 * Central configuration constants for Shardy v3.0.
 * IMPORTANT: No third-party LLM model names are exposed in user-facing UI strings;
 * all offline & online chat capabilities are presented solely as "شاردی آفلاین" / "شاردی آنلاین".
 */
object AppConfig {
    const val APP_BRAND_EN = "Shardy"
    const val APP_NAME_FA = "شاردی"
    const val APP_TAGLINE_FA = "هوش مصنوعی آفلاین و آنلاین روی گوشی شما"
    const val APP_VERSION_LABEL = "نسخه ۴٫۱"

    // Speech-to-Text & VAD artifacts (Hugging Face)
    const val ASR_FA_URL =
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/fa.tzf.gz"
    const val ASR_FA_COMPRESSED_BYTES = 35_815_690L
    const val ASR_FA_UNCOMPRESSED_BYTES = 40_114_515L

    const val VAD_URL =
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/silero_vad.onnx.gz"
    const val VAD_COMPRESSED_BYTES = 1_936_861L
    const val VAD_UNCOMPRESSED_BYTES = 2_204_103L

    // Shardy Offline Chat GGUF artifact (Apache 2.0, ~1.28 GB)
    const val OFFLINE_CHAT_MODEL_URL =
        "https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/main/Qwen3.5-2B-Q4_K_M.gguf"
    const val OFFLINE_CHAT_MODEL_BYTES = 1_280_835_840L

    // Offline Persian & English OCR artifacts (tessdata_fast, Apache 2.0)
    const val OCR_FA_URL =
        "https://github.com/tesseract-ocr/tessdata_fast/raw/main/fas.traineddata"
    const val OCR_FA_BYTES = 431_500L

    const val OCR_EN_URL =
        "https://github.com/tesseract-ocr/tessdata_fast/raw/main/eng.traineddata"
    const val OCR_EN_BYTES = 4_113_088L

    // Offline Semantic Search Embedding artifact (MIT, ~125.5 MB)
    const val EMBEDDING_MODEL_URL =
        "https://huggingface.co/cstr/multilingual-e5-small-GGUF/resolve/main/multilingual-e5-small-q8_0.gguf"
    const val EMBEDDING_MODEL_BYTES = 131_624_960L

    // Default Shardy Online API endpoint (OpenAI-compatible streaming endpoint; user-configurable)
    const val DEFAULT_SHARDY_ONLINE_BASE_URL = "https://openrouter.ai/api/v1"
    const val DEFAULT_SHARDY_ONLINE_MODEL_ID = "openrouter/auto"

    const val DEFAULT_PERSIAN_SYSTEM_PROMPT =
        "تو «شاردی»، دستیار هوشمند فارسی‌زبان هستی. همیشه به فارسی روان، دقیق و طبیعی پاسخ بده. پاسخ‌هایت کوتاه، مفید و بدون تکرار و مقدمه‌چینی اضافی باشد. هرگز ادعا نکن کاری بیرون از گوشی (مثل ارسال پیام، رزرو یا تماس) انجام داده‌ای."

    const val AUDIO_SAMPLE_RATE = 16_000
    const val PERSIAN_LANG_CODE = "fa"
    const val DEFAULT_BEAM_SIZE = 4
}
