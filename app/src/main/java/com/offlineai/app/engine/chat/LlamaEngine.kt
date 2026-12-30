package com.offlineai.app.engine.chat

import android.app.ActivityManager
import android.content.Context
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.engine.AiEngine
import com.offlineai.app.model.ModelManager
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

data class DeviceMemoryProfile(
    val totalRamGb: Double,
    val availableRamMb: Long,
    val contextTokens: Int,
    val lowMemoryMode: Boolean,
    val isLowRamWarning: Boolean,
    val hasEnoughRamToLoad: Boolean
)

enum class GenerationOutcome {
    COMPLETED,
    STOPPED_BY_USER,
    MAX_TOKENS_REACHED
}

class InsufficientRamException(messageFa: String) : IllegalStateException(messageFa)
class IncompleteModelException(messageFa: String) : IllegalStateException(messageFa)

/**
 * On-device LLM inference engine powered by official llama.cpp + Qwen3.5-2B (Q4_K_M).
 *
 * Key mobile memory & performance guarantees:
 * - Devices with >= 6 GB total RAM: 4096-token context.
 * - Devices with ~4 GB total RAM: 2048-token context, Q8_0 KV cache (halves KV RAM), smaller ubatch,
 *   and gentle low-RAM banner suggesting closing background apps.
 * - Threads are pinned to the device's big-core cluster rather than saturating little cores.
 * - Pre-flight available RAM check avoids abrupt Android OOM kills and shows a clear Persian message.
 * - Automatically unloaded when leaving the Chat screen so Voice ASR stays lightweight.
 */
class LlamaEngine(
    private val context: Context,
    private val modelManager: ModelManager
) : AiEngine {

    override val engineId: String = "llama_qwen35_2b"

    private val nativeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LlamaWorker").apply {
            priority = Thread.NORM_PRIORITY + 1
        }
    }
    private val nativeDispatcher = nativeExecutor.asCoroutineDispatcher()

    @Volatile
    private var sessionHandle: Long = 0L

    @Volatile
    private var loadedProfile: DeviceMemoryProfile? = null

    override val isLoaded: Boolean
        get() = sessionHandle != 0L

    fun inspectMemoryProfile(): DeviceMemoryProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(info)
        }
        val totalGb = info.totalMem / (1024.0 * 1024.0 * 1024.0)
        val availMb = info.availMem / (1024L * 1024L)

        // Android devices marketed as "6 GB" often report ~5.4-5.7 GiB usable RAM
        val isHighRam = totalGb >= 5.3
        val contextTokens = if (isHighRam) 4096 else 2048
        val lowMemoryMode = !isHighRam
        val isLowRamWarning = !isHighRam || availMb < 1700L
        // Need at least ~850 MB available RAM (mmap pages weights from disk on demand)
        val hasEnoughRamToLoad = !info.lowMemory && availMb >= 850L

        return DeviceMemoryProfile(
            totalRamGb = totalGb,
            availableRamMb = availMb,
            contextTokens = contextTokens,
            lowMemoryMode = lowMemoryMode,
            isLowRamWarning = isLowRamWarning,
            hasEnoughRamToLoad = hasEnoughRamToLoad
        )
    }

    override suspend fun ensureLoaded() = withContext(nativeDispatcher) {
        if (sessionHandle != 0L) return@withContext

        LlamaNative.requireAvailable()

        val modelFile = modelManager.offlineChatModelFile()
            ?: throw IncompleteModelException(
                "فایل مدل چت آفلاین (Qwen3.5-2B) پیدا نشد یا ناقص است. لطفاً از بخش «مدل‌ها» آن را دانلود یا بررسی کنید."
            )

        val profile = inspectMemoryProfile()
        if (!profile.hasEnoughRamToLoad) {
            throw InsufficientRamException(
                "رم آزاد گوشی در حال حاضر کافی نیست (حافظه آزاد: حدود ${profile.availableRamMb} مگابایت). لطفاً چند برنامه باز در پس‌زمینه را ببندید و دوباره تلاش کنید."
            )
        }

        LlamaNative.nativeInitBackend()
        val bigCores = LlamaNative.nativePinToBigCores()
        val threads = when {
            bigCores in 1..4 -> bigCores
            bigCores > 4 -> 4
            else -> (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
        }

        val handle = try {
            LlamaNative.nativeLoadModel(
                modelPath = modelFile.absolutePath,
                nCtx = profile.contextTokens,
                nThreads = threads,
                lowMemoryMode = profile.lowMemoryMode
            )
        } catch (e: IllegalStateException) {
            when (e.message) {
                "MODEL_LOAD_FAILED" -> throw IncompleteModelException(
                    "فایل مدل چت ناقص یا آسیب‌دیده است. لطفاً از بخش «مدل‌ها» آن را حذف کرده و دوباره دانلود کنید."
                )
                "CTX_ALLOC_FAILED" -> throw InsufficientRamException(
                    "حافظه رم برای ساخت فضای گفتگوی مدل کافی نبود. لطفاً برنامه‌های باز دیگر را ببندید و دوباره امتحان کنید."
                )
                else -> throw e
            }
        }

        sessionHandle = handle
        loadedProfile = profile
    }

    fun requestStop() {
        val h = sessionHandle
        if (h != 0L) {
            LlamaNative.nativeRequestStop(h)
        }
    }

    suspend fun generateReply(
        history: List<ChatMessageEntity>,
        continuationPrefix: String? = null,
        onTokenChunk: (String) -> Unit
    ): GenerationOutcome = withContext(nativeDispatcher) {
        ensureLoaded()
        val handle = sessionHandle
        if (handle == 0L) {
            throw IllegalStateException("مدل چت در حافظه آماده نیست.")
        }

        val profile = loadedProfile ?: inspectMemoryProfile()
        // Keep prompt well inside context window (~1.8-2.2 chars per token for Persian UTF-8)
        val charBudget = if (profile.contextTokens >= 4096) 5200 else 2400
        val maxGenTokens = if (profile.lowMemoryMode) 384 else 640

        val prompt = QwenPromptFormatter.buildPrompt(
            messages = history,
            maxCharsBudget = charBudget,
            continuationPrefix = continuationPrefix
        )
        val promptBytes = prompt.toByteArray(Charsets.UTF_8)

        val callback = object : LlamaTokenCallback {
            override fun onToken(utf8Bytes: ByteArray): Boolean {
                if (utf8Bytes.isNotEmpty()) {
                    val piece = String(utf8Bytes, Charsets.UTF_8)
                    onTokenChunk(piece)
                }
                return true
            }
        }

        val code = LlamaNative.nativeGenerate(
            handle = handle,
            promptUtf8 = promptBytes,
            maxTokens = maxGenTokens,
            temperature = 0.65f,
            topP = 0.9f,
            repeatPenalty = 1.12f,
            callback = callback
        )

        when (code) {
            0 -> GenerationOutcome.COMPLETED
            1 -> GenerationOutcome.STOPPED_BY_USER
            2 -> GenerationOutcome.MAX_TOKENS_REACHED
            else -> throw InsufficientRamException(
                "پردازش پاسخ به دلیل محدودیت حافظه یا طول گفتگو متوقف شد. لطفاً گفتگوی جدیدی شروع کنید یا اپ‌های پس‌زمینه را ببندید."
            )
        }
    }

    override suspend fun unload() = withContext(nativeDispatcher) {
        val h = sessionHandle
        sessionHandle = 0L
        loadedProfile = null
        if (h != 0L) {
            LlamaNative.nativeRequestStop(h)
            LlamaNative.nativeFree(h)
        }
    }

    /** Non-suspending teardown for DisposableEffect / ViewModel.onCleared when leaving Chat screen. */
    fun unloadAsync() {
        val current = sessionHandle
        if (current != 0L) {
            LlamaNative.nativeRequestStop(current)
        }
        nativeExecutor.execute {
            val h = sessionHandle
            sessionHandle = 0L
            loadedProfile = null
            if (h != 0L) {
                runCatching { LlamaNative.nativeFree(h) }
            }
        }
    }
}
