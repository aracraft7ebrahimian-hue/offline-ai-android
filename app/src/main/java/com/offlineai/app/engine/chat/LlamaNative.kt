package com.offlineai.app.engine.chat

/**
 * Callback invoked from native thread for each valid UTF-8 token chunk.
 * Return `true` to continue generating, or `false` to stop immediately.
 */
interface LlamaTokenCallback {
    fun onToken(utf8Bytes: ByteArray): Boolean
}

/**
 * JNI declarations binding to `libllama_jni.so` (arm64-v8a).
 * Preserved verbatim in proguard-rules.pro.
 */
object LlamaNative {
    @Volatile
    private var loadError: Throwable? = null

    val isAvailable: Boolean
        get() = loadError == null

    init {
        try {
            System.loadLibrary("llama_jni")
        } catch (t: Throwable) {
            loadError = t
        }
    }

    fun requireAvailable() {
        loadError?.let { err ->
            throw IllegalStateException(
                "موتور بومی آفلاین شاردی روی این دستگاه قابل بارگذاری نیست (نیاز به پردازنده ۶۴ بیتی ARM).",
                err
            )
        }
    }

    @JvmStatic external fun nativeInitBackend()
    @JvmStatic external fun nativePinToBigCores(): Int

    @JvmStatic external fun nativeLoadModel(
        modelPath: String,
        nCtx: Int,
        nThreads: Int,
        lowMemoryMode: Boolean
    ): Long

    @JvmStatic external fun nativeRequestStop(handle: Long)

    @JvmStatic external fun nativeGenerate(
        handle: Long,
        promptUtf8: ByteArray,
        maxTokens: Int,
        temperature: Float,
        topP: Float,
        repeatPenalty: Float,
        callback: LlamaTokenCallback
    ): Int

    @JvmStatic external fun nativeFree(handle: Long)

    // Embedding support for offline semantic search
    @JvmStatic external fun nativeLoadEmbeddingModel(
        modelPath: String,
        nThreads: Int
    ): Long

    @JvmStatic external fun nativeComputeEmbedding(
        handle: Long,
        textUtf8: ByteArray
    ): FloatArray?

    @JvmStatic external fun nativeFreeEmbedding(handle: Long)
}
