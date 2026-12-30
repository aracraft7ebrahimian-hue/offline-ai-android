package com.offlineai.app.engine.chat

import android.app.ActivityManager
import android.content.Context
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.engine.AiEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.modules.AccurateChatModelModule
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
 * Shardy's multi-tier on-device offline language engine (arm64-v8a llama.cpp):
 * - Fast (4 GB RAM), Reasoning (4 GB RAM, hidden `<think>`), Accurate (6 GB+ RAM)
 * - Automatically switches & reloads when the user changes active model in ModelsScreen
 * - Strictly manages RAM on 4–6 GB devices with clear Persian guidance instead of crashes
 */
class LlamaEngine(
    private val context: Context,
    private val modelManager: ModelManager,
    private val liveMonitor: com.offlineai.app.core.monitor.LiveSystemMonitorSampler? = null
) : AiEngine {

    companion object {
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

    @Volatile
    private var loadedModelPath: String? = null

    @Volatile
    private var loadedModelId: String? = null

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
        LlamaNative.requireAvailable()

        val activeId = modelManager.resolveEffectiveChatModelId()
        val modelFile = modelManager.offlineChatModelFile()
            ?: throw IncompleteModelException(
                "هیچ بسته چت آفلاین دانلود نشده است. لطفاً از صفحه «مدل‌ها» یکی از بسته‌های سریع، استدلال یا دقیق را دریافت کنید."
            )

        // If the user switched models in ModelsScreen, cleanly unload the previous one first
        if (sessionHandle != 0L && loadedModelPath == modelFile.absolutePath) {
            return@withContext
        }
        if (sessionHandle != 0L) {
            val old = sessionHandle
            sessionHandle = 0L
            loadedProfile = null
            loadedModelPath = null
            loadedModelId = null
            runCatching { LlamaNative.nativeRequestStop(old) }
            runCatching { LlamaNative.nativeFree(old) }
        }

        val profile = inspectMemoryProfile()
        val minAvailMb = if (activeId == AccurateChatModelModule.id) 1500L else 850L
        if (!profile.hasEnoughRamToLoad || profile.availableRamMb < minAvailMb) {
            val extraHint = if (activeId == AccurateChatModelModule.id) {
                " این بسته به ۶ گیگ رم نیاز دارد؛ می‌توانید از صفحه مدل‌ها بسته «سریع» را انتخاب کنید."
            } else ""
            throw InsufficientRamException(
                "رم آزاد گوشی کافی نیست (حدود ${profile.availableRamMb} مگابایت آزاد). چند برنامه باز را ببندید و دوباره تلاش کنید.$extraHint"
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
                    "فایل بسته چت آفلاین ناقص یا آسیب‌دیده است. از صفحه «مدل‌ها» آن را حذف و دوباره دانلود کنید."
                )
                "CTX_ALLOC_FAILED" -> throw InsufficientRamException(
                    "حافظه رم برای بارگذاری این بسته کافی نبود. برنامه‌های باز را ببندید یا بسته «سریع» را انتخاب کنید."
                )
                else -> throw IllegalStateException("بارگذاری چت آفلاین با خطا روبه‌رو شد. دوباره تلاش کنید.")
            }
        }

        sessionHandle = handle
        loadedProfile = profile
        loadedModelPath = modelFile.absolutePath
        loadedModelId = activeId
        liveMonitor?.updateEngineState(
            loadedModelRamBytes = modelFile.length(),
            activeChatModelName = modelManager.activeChatTierLabelFa(),
            statusFa = "فعال در حافظه",
            statusEn = "Loaded in RAM",
            statusAr = "نشط في الذاكرة"
        )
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
            throw IllegalStateException("بسته چت آفلاین در حافظه آماده نیست.")
        }

        val profile = loadedProfile ?: inspectMemoryProfile()
        val family = ChatModelFamily.fromModelId(loadedModelId)
        val charBudget = if (profile.contextTokens >= 4096) 5200 else 2400
        // Reasoning model needs extra budget for <think>...</think> + final Persian answer
        val maxGenTokens = when {
            family == ChatModelFamily.DEEPSEEK_R1_REASONING -> if (profile.lowMemoryMode) 640 else 960
            profile.lowMemoryMode -> 384
            else -> 640
        }

        val prompt = QwenPromptFormatter.buildPrompt(
            messages = history,
            maxCharsBudget = charBudget,
            continuationPrefix = continuationPrefix,
            family = family,
            allowThinking = (family == ChatModelFamily.DEEPSEEK_R1_REASONING)
        )

        // For DeepSeek-R1, prepend `<think>\n` to the streamed message so ThinkingReplyParser
        // immediately knows the stream starts inside a thinking block.
        if (family == ChatModelFamily.DEEPSEEK_R1_REASONING && continuationPrefix.isNullOrEmpty()) {
            onTokenChunk("<think>\n")
        }

        val temp = if (family == ChatModelFamily.DEEPSEEK_R1_REASONING) 0.55f else 0.65f
        runPromptRaw(handle, prompt, maxGenTokens, temperature = temp, onTokenChunk = onTokenChunk)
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
            throw IllegalStateException("بسته چت آفلاین در حافظه آماده نیست.")
        }
        val profile = loadedProfile ?: inspectMemoryProfile()
        val family = ChatModelFamily.fromModelId(loadedModelId)
        val charBudget = if (profile.contextTokens >= 4096) 5200 else 2400
        val safeUser = if (userPrompt.length > charBudget) userPrompt.take(charBudget) else userPrompt
        val singleMsg = listOf(
            ChatMessageEntity(id = 1L, sessionId = 0L, role = "user", content = safeUser)
        )
        val prompt = QwenPromptFormatter.buildPrompt(
            messages = singleMsg,
            systemPrompt = systemPrompt,
            maxCharsBudget = charBudget + 400,
            family = family,
            allowThinking = false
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
        ThinkingReplyParser.stripThinking(sb.toString()) to outcome
    }

    private fun runPromptRaw(
        handle: Long,
        prompt: String,
        maxTokens: Int,
        temperature: Float,
        onTokenChunk: (String) -> Unit
    ): GenerationOutcome {
        val promptBytes = prompt.toByteArray(Charsets.UTF_8)
        var tokenCount = 0
        val startNs = System.nanoTime()
        val callback = object : LlamaTokenCallback {
            override fun onToken(utf8Bytes: ByteArray): Boolean {
                if (utf8Bytes.isNotEmpty()) {
                    tokenCount++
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

        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0f).coerceAtLeast(0.05f)
        if (tokenCount > 0) {
            liveMonitor?.recordChatBenchmark(tokenCount / elapsedSec, modelManager.activeChatTierLabelFa())
        }

        return when (code) {
            0 -> GenerationOutcome.COMPLETED
            1 -> GenerationOutcome.STOPPED_BY_USER
            2 -> GenerationOutcome.MAX_TOKENS_REACHED
            else -> throw InsufficientRamException(
                "پردازش به دلیل محدودیت حافظه یا طول متن متوقف شد. برنامه‌های پس‌زمینه را ببندید و دوباره تلاش کنید."
            )
        }
    }

    override suspend fun unload() = withContext(nativeDispatcher) {
        val h = sessionHandle
        sessionHandle = 0L
        loadedProfile = null
        loadedModelPath = null
        loadedModelId = null
        liveMonitor?.updateEngineState(
            loadedModelRamBytes = 0L,
            statusFa = "آماده (در حال استراحت)",
            statusEn = "Idle (Ready)",
            statusAr = "جاهز (في وضع السكون)"
        )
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
            loadedModelPath = null
            loadedModelId = null
            liveMonitor?.updateEngineState(
                loadedModelRamBytes = 0L,
                statusFa = "آماده (در حال استراحت)",
                statusEn = "Idle (Ready)",
                statusAr = "جاهز (في وضع السكون)"
            )
            if (h != 0L) {
                runCatching { LlamaNative.nativeFree(h) }
            }
        }
    }
}
