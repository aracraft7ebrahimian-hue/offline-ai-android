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
 * Shardy's on-device offline language engine (arm64-v8a).
 *
 * Strictly manages RAM on 4–6 GB devices:
 * - 6 GB+ RAM -> 4096-token context
 * - 4 GB RAM -> 2048-token context, Q8_0 KV cache, automatic power-saving & gentle warning
 * - Big-core CPU thread pinning
 * - Explicit pre-flight RAM check with clear Persian messages instead of OOM crashes
 * - Auto-unload when leaving chat/tools so Voice stays lightweight
 */
class LlamaEngine(
    private val context: Context,
    private val modelManager: ModelManager
) : AiEngine {

    companion object {
        /**
         * Pure testable RAM-tier selector used both at runtime and in unit tests.
         * Devices marketed as 6 GB report ~5.3–5.8 GiB usable RAM on Android.
         */
        fun selectMemoryProfile(
            totalRamBytes: Long,
            availRamBytes: Long,
            systemLowMemory: Boolean
        ): DeviceMemoryProfile {
            val totalGb = totalRamBytes / (1024.0 * 1024.0 * 1024.0)
            val availMb = availRamBytes / (1024L * 1024L)
            val isHighRam = totalGb >= 5.3
            val contextTokens = if (isHighRam) 4096 else 2048
            val lowMemoryMode = !isHighRam
            val isLowRamWarning = !isHighRam || availMb < 1700L
            val hasEnoughRamToLoad = !systemLowMemory && availMb >= 850L

            return DeviceMemoryProfile(
                totalRamGb = totalGb,
                availableRamMb = availMb,
                contextTokens = contextTokens,
                lowMemoryMode = lowMemoryMode,
                isLowRamWarning = isLowRamWarning,
                hasEnoughRamToLoad = hasEnoughRamToLoad
            )
        }
    }

    override val engineId: String = "shardy_offline_chat"

    private val nativeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ShardyOfflineWorker").apply {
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
        return selectMemoryProfile(
            totalRamBytes = info.totalMem,
            availRamBytes = info.availMem,
            systemLowMemory = info.lowMemory
        )
    }

    override suspend fun ensureLoaded() = withContext(nativeDispatcher) {
        if (sessionHandle != 0L) return@withContext

        LlamaNative.requireAvailable()

        val modelFile = modelManager.offlineChatModelFile()
            ?: throw IncompleteModelException(
                "هسته چت آفلاین شاردی هنوز دانلود نشده یا فایل آن ناقص است. لطفاً از صفحه «مدل‌ها» آن را دریافت کنید."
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
                    "فایل هسته آفلاین شاردی ناقص یا آسیب‌دیده است. لطفاً از صفحه «مدل‌ها» آن را حذف کرده و دوباره دانلود کنید."
                )
                "CTX_ALLOC_FAILED" -> throw InsufficientRamException(
                    "حافظه رم برای بارگذاری شاردی آفلاین کافی نبود. لطفاً برنامه‌های باز دیگر را ببندید و دوباره امتحان کنید."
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
            throw IllegalStateException("هسته آفلاین شاردی در حافظه آماده نیست.")
        }

        val profile = loadedProfile ?: inspectMemoryProfile()
        val charBudget = if (profile.contextTokens >= 4096) 5200 else 2400
        val maxGenTokens = if (profile.lowMemoryMode) 384 else 640

        val prompt = QwenPromptFormatter.buildPrompt(
            messages = history,
            maxCharsBudget = charBudget,
            continuationPrefix = continuationPrefix
        )
        runPromptRaw(handle, prompt, maxGenTokens, temperature = 0.65f, onTokenChunk = onTokenChunk)
    }

    /**
     * Single-turn offline inference used by Translation, Text Summary/Edit, Smart Notes, and Offline Agents.
     */
    suspend fun runSinglePrompt(
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 512,
        temperature: Float = 0.35f,
        onTokenChunk: (String) -> Unit = {}
    ): Pair<String, GenerationOutcome> = withContext(nativeDispatcher) {
        ensureLoaded()
        val handle = sessionHandle
        if (handle == 0L) {
            throw IllegalStateException("هسته آفلاین شاردی در حافظه آماده نیست.")
        }
        val profile = loadedProfile ?: inspectMemoryProfile()
        val charBudget = if (profile.contextTokens >= 4096) 5200 else 2400
        val safeUser = if (userPrompt.length > charBudget) userPrompt.take(charBudget) else userPrompt
        val singleMsg = listOf(
            ChatMessageEntity(id = 1L, sessionId = 0L, role = "user", content = safeUser)
        )
        val prompt = QwenPromptFormatter.buildPrompt(
            messages = singleMsg,
            systemPrompt = systemPrompt,
            maxCharsBudget = charBudget + 400
        )
        val sb = StringBuilder()
        val effectiveMax = if (profile.lowMemoryMode) minOf(maxTokens, 384) else maxTokens
        val outcome = runPromptRaw(
            handle = handle,
            prompt = prompt,
            maxTokens = effectiveMax,
            temperature = temperature,
            onTokenChunk = { piece ->
                sb.append(piece)
                onTokenChunk(piece)
            }
        )
        sb.toString().trim() to outcome
    }

    private fun runPromptRaw(
        handle: Long,
        prompt: String,
        maxTokens: Int,
        temperature: Float,
        onTokenChunk: (String) -> Unit
    ): GenerationOutcome {
        val promptBytes = prompt.toByteArray(Charsets.UTF_8)
        val callback = object : LlamaTokenCallback {
            override fun onToken(utf8Bytes: ByteArray): Boolean {
                if (utf8Bytes.isNotEmpty()) {
                    onTokenChunk(String(utf8Bytes, Charsets.UTF_8))
                }
                return true
            }
        }

        val code = LlamaNative.nativeGenerate(
            handle = handle,
            promptUtf8 = promptBytes,
            maxTokens = maxTokens,
            temperature = temperature,
            topP = 0.9f,
            repeatPenalty = 1.12f,
            callback = callback
        )

        return when (code) {
            0 -> GenerationOutcome.COMPLETED
            1 -> GenerationOutcome.STOPPED_BY_USER
            2 -> GenerationOutcome.MAX_TOKENS_REACHED
            else -> throw InsufficientRamException(
                "پردازش به دلیل محدودیت حافظه یا طول متن متوقف شد. لطفاً برنامه‌های پس‌زمینه را ببندید و دوباره تلاش کنید."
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
