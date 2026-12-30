package com.offlineai.app.core.config

/**
 * Central configuration constants for Shardy v4.3.
 * IMPORTANT: No third-party model names are exposed in user-facing UI strings;
 * ASR tiers are strictly presented as «سریع / دقیق / سنگین» and Chat tiers as «سریع / استدلال / دقیق».
 */
object AppConfig {
    const val APP_BRAND_EN = "Shardy"
    const val APP_NAME_FA = "شاردی"
    const val APP_TAGLINE_FA = "هوش مصنوعی آفلاین و آنلاین روی گوشی شما"
    const val APP_VERSION_LABEL = "نسخه ۵٫۰"

    // =========================================================================
    // 1. Speech-to-Text (ASR) Models — Zero models bundled inside APK
    // =========================================================================

    // 1A. Fast & Default ASR: Reza2kn/Shenava-Rizeh-v1.6 (34.6 MB .tzf + 2.2 MB Silero VAD)
    const val ASR_FAST_URL =
        "https://huggingface.co/Reza2kn/Shenava-Rizeh-v1.6/resolve/main/shenava-rizeh-v1.6.tzf"
    const val ASR_FAST_BYTES = 34_619_127L
    const val ASR_FAST_SHA256 =
        "df181fd7664592c013d0b8346f41331be16c50ddc7ddea8c38bbc3abe9965fc1"

    const val VAD_URL =
        "https://huggingface.co/Reza2kn/Shenava-Rizeh-v1.6/resolve/main/silero_vad.onnx"
    const val VAD_BYTES = 2_204_103L
    const val VAD_SHA256 =
        "f6f4407b41e05e277e7f5cfd9b9ae957b1dfe763c6076a934734c0b448e09b31"

    // 1B. Accurate ASR: Reza2kn/Shenava-Koochik-v1.5-RNNT-sherpa-onnx (int8, ~136.7 MB total)
    const val ASR_ACCURATE_ENCODER_URL =
        "https://huggingface.co/Reza2kn/Shenava-Koochik-v1.5-RNNT-sherpa-onnx/resolve/main/encoder.int8.onnx"
    const val ASR_ACCURATE_ENCODER_BYTES = 131_342_912L
    const val ASR_ACCURATE_ENCODER_SHA256 =
        "b9d975c1af77002f83897017e3adaaa6510148c6ba332df92b8d281369f2fdd3"

    const val ASR_ACCURATE_DECODER_URL =
        "https://huggingface.co/Reza2kn/Shenava-Koochik-v1.5-RNNT-sherpa-onnx/resolve/main/decoder.int8.onnx"
    const val ASR_ACCURATE_DECODER_BYTES = 3_956_194L
    const val ASR_ACCURATE_DECODER_SHA256 =
        "0adaad326a536dfbb30c67287e909b4e6f0775fccb8c3ca47270890364824947"

    const val ASR_ACCURATE_JOINER_URL =
        "https://huggingface.co/Reza2kn/Shenava-Koochik-v1.5-RNNT-sherpa-onnx/resolve/main/joiner.int8.onnx"
    const val ASR_ACCURATE_JOINER_BYTES = 1_408_514L
    const val ASR_ACCURATE_JOINER_SHA256 =
        "e441ed265c961ff4a2436aa8bc36638e65849445e7a1f65cf263f0c310593dde"

    const val ASR_ACCURATE_TOKENS_URL =
        "https://huggingface.co/Reza2kn/Shenava-Koochik-v1.5-RNNT-sherpa-onnx/resolve/main/tokens.txt"
    const val ASR_ACCURATE_TOKENS_BYTES = 12_236L
    const val ASR_ACCURATE_TOKENS_SHA256 =
        "8e192963f6e666dfa5721e5cbd4710bc1ef592460a45f08cefc94b2db16a6954"

    // 1C. Heavy ASR: Persian Whisper Large-v3-Turbo v6 GGML q5_0 (~574 MB, 6 GB+ RAM)
    const val ASR_HEAVY_URL =
        "https://huggingface.co/ferkapola/whisper-large-v3-turbo-persian-v6-ggml/resolve/main/ggml-persian-v3-turbo-v6-q5_0.bin"
    const val ASR_HEAVY_BYTES = 574_041_195L
    const val ASR_HEAVY_SHA256 =
        "90cad930f15bd0b29b6a0b3edc4c94c186f48de79a1c5636cea5597ce72ecd00"

    // =========================================================================
    // 2. Offline Chat Models (all GGUF via llama.cpp) — Zero models inside APK
    // =========================================================================

    // 2A. Fast & Default Chat: Qwen3.5-2B Q4_K_M (~1.28 GB, 4 GB RAM)
    const val OFFLINE_CHAT_MODEL_URL =
        "https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/main/Qwen3.5-2B-Q4_K_M.gguf"
    const val OFFLINE_CHAT_MODEL_BYTES = 1_280_835_840L
    const val OFFLINE_CHAT_MODEL_SHA256 =
        "aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223"

    // 2B. Reasoning Chat: DeepSeek-R1-Distill-Qwen-1.5B Q4_K_M (~1.12 GB, 4 GB RAM)
    const val CHAT_REASONING_MODEL_URL =
        "https://huggingface.co/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf"
    const val CHAT_REASONING_MODEL_BYTES = 1_117_321_312L
    const val CHAT_REASONING_MODEL_SHA256 =
        "f3bdf9cf31dee4b57ae4e455a1cb0d01b5c2c1b50d72d3112141c195506c2840"

    // 2C. Accurate Chat: Gemma 4 E2B QAT Q4 (~2.44 GiB / 2.62 GB, 6 GB+ RAM)
    const val CHAT_ACCURATE_MODEL_URL =
        "https://huggingface.co/unsloth/gemma-4-E2B-it-qat-GGUF/resolve/main/gemma-4-E2B-it-qat-UD-Q4_K_XL.gguf"
    const val CHAT_ACCURATE_MODEL_BYTES = 2_620_370_976L
    const val CHAT_ACCURATE_MODEL_SHA256 =
        "e531007218dfab990486a5de7676a6932d6ea8dea233d1f698d7c21cf8a16889"

    // =========================================================================
    // 3. Auxiliary Offline Models (TTS, OCR, Semantic Search)
    // =========================================================================

    // Offline Persian neural TTS (Mana-Persian-Piper fa_IR-mana-medium, MIT / CC0; UI: «صدای شاردی»)
    const val TTS_FA_ONNX_URL =
        "https://huggingface.co/MahtaFetrat/Mana-Persian-Piper/resolve/main/fa_IR-mana-medium.onnx"
    const val TTS_FA_ONNX_BYTES = 63_531_379L
    const val TTS_FA_ONNX_SHA256 =
        "e390c0e74ba71fd97c49ba662ee0c6e1724b462ba2d4561698af4f564840f126"

    const val TTS_FA_CONFIG_URL =
        "https://huggingface.co/MahtaFetrat/Mana-Persian-Piper/resolve/main/fa_IR-mana-medium.onnx.json"
    const val TTS_FA_CONFIG_BYTES = 7_088L
    const val TTS_FA_CONFIG_SHA256 =
        "d102276a05436613a05e1fbad8f125abcf8f56759aaf4fd36adf216653949997"

    // Offline English neural TTS (en_US-lessac-medium, MIT)
    const val TTS_EN_ONNX_URL =
        "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx"
    const val TTS_EN_ONNX_BYTES = 63_201_294L
    const val TTS_EN_CONFIG_URL =
        "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx.json"
    const val TTS_EN_CONFIG_BYTES = 4_885L

    // Offline Arabic neural TTS (ar_JO-kareem-medium, MIT)
    const val TTS_AR_ONNX_URL =
        "https://huggingface.co/rhasspy/piper-voices/resolve/main/ar/ar_JO/kareem/medium/ar_JO-kareem-medium.onnx"
    const val TTS_AR_ONNX_BYTES = 63_221_984L
    const val TTS_AR_CONFIG_URL =
        "https://huggingface.co/rhasspy/piper-voices/resolve/main/ar/ar_JO/kareem/medium/ar_JO-kareem-medium.onnx.json"
    const val TTS_AR_CONFIG_BYTES = 6_084L

    // Offline Persian & English OCR (tessdata_fast, Apache 2.0)
    const val OCR_FA_URL =
        "https://github.com/tesseract-ocr/tessdata_fast/raw/main/fas.traineddata"
    const val OCR_FA_BYTES = 431_500L

    const val OCR_EN_URL =
        "https://github.com/tesseract-ocr/tessdata_fast/raw/main/eng.traineddata"
    const val OCR_EN_BYTES = 4_113_088L

    // Offline Semantic Search Embedding (MIT, ~125.5 MB)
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
