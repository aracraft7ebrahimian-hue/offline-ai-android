package com.offlineai.app.engine.asr

/**
 * JNI bridge to native `libwhisper_jni.so` (whisper.cpp arm64-v8a).
 */
object WhisperNative {

    private val loaded: Boolean by lazy {
        runCatching {
            System.loadLibrary("whisper_jni")
            true
        }.getOrDefault(false)
    }

    fun isAvailable(): Boolean = loaded

    fun requireAvailable() {
        if (!loaded) {
            throw IllegalStateException("موتور سنگین تبدیل صوت روی این دستگاه پشتیبانی نمی‌شود.")
        }
    }

    @JvmStatic
    external fun nativeLoadModel(modelPath: String): Long

    @JvmStatic
    external fun nativeRequestStop(handle: Long)

    @JvmStatic
    external fun nativeTranscribe(
        handle: Long,
        pcm16k: FloatArray,
        length: Int,
        nThreads: Int,
        language: String
    ): ByteArray?

    @JvmStatic
    external fun nativeFree(handle: Long)
}
