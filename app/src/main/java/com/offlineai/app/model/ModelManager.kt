package com.offlineai.app.model

import android.content.Context
import android.os.StatFs
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.storage.ShardyUiLanguage
import com.offlineai.app.model.modules.AccurateAsrModelModule
import com.offlineai.app.model.modules.AccurateChatModelModule
import com.offlineai.app.model.modules.ArabicTtsModelModule
import com.offlineai.app.model.modules.EnglishTtsModelModule
import com.offlineai.app.model.modules.HeavyAsrModelModule
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.model.modules.OfflineOcrModelModule
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.PersianTtsModelModule
import com.offlineai.app.model.modules.ReasoningChatModelModule
import com.offlineai.app.model.modules.SemanticEmbeddingModelModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

data class AccurateAsrFiles(
    val encoder: File,
    val decoder: File,
    val joiner: File,
    val tokens: File
)

/**
 * Coordinates all modular offline AI packs (3 Persian ASR tiers, dynamic TinyASR multilingual catalog,
 * 3 Offline Chat tiers, 3-language TTS, OCR, Semantic Search).
 */
class ModelManager(
    context: Context,
    private val connectivityObserver: ConnectivityObserver,
    private val onModelDeleted: (moduleId: String) -> Unit = {},
    private val onActiveChatChanged: (moduleId: String) -> Unit = {}
) {
    private val appContext = context.applicationContext
    val modelsRootDir: File = File(appContext.filesDir, "models").apply { mkdirs() }
    private val prefs = appContext.getSharedPreferences("shardy_model_selection", Context.MODE_PRIVATE)

    val tinyAsrCatalog: TinyAsrCatalogRepository = TinyAsrCatalogRepository(
        context = appContext,
        modelsRootDir = modelsRootDir,
        connectivityObserver = connectivityObserver,
        onActiveTinyChanged = { onModelDeleted(PersianAsrModelModule.id) }
    )

    val asrModules: List<AiModelModule> = listOf(
        PersianAsrModelModule,
        AccurateAsrModelModule,
        HeavyAsrModelModule
    )

    val chatModules: List<AiModelModule> = listOf(
        OfflineChatModelModule,
        ReasoningChatModelModule,
        AccurateChatModelModule
    )

    val ttsModules: List<AiModelModule> = listOf(
        PersianTtsModelModule,
        EnglishTtsModelModule,
        ArabicTtsModelModule
    )

    val utilityModules: List<AiModelModule> = ttsModules + listOf(
        OfflineOcrModelModule,
        SemanticEmbeddingModelModule
    )

    val modules: List<AiModelModule> = asrModules + chatModules + utilityModules

    private val downloader = ResumableDownloader()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val autoResumeQueue = Collections.synchronizedSet(mutableSetOf<String>())

    private val _statuses = MutableStateFlow<Map<String, ModelStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, ModelStatus>> = _statuses.asStateFlow()

    private val _totalOccupiedBytes = MutableStateFlow(0L)
    val totalOccupiedBytes: StateFlow<Long> = _totalOccupiedBytes.asStateFlow()

    private val _availableDeviceBytes = MutableStateFlow(0L)
    val availableDeviceBytes: StateFlow<Long> = _availableDeviceBytes.asStateFlow()

    private val _selectedAsrModelId = MutableStateFlow(
        prefs.getString(KEY_ACTIVE_ASR, PersianAsrModelModule.id) ?: PersianAsrModelModule.id
    )
    val selectedAsrModelId: StateFlow<String> = _selectedAsrModelId.asStateFlow()

    private val _selectedChatModelId = MutableStateFlow(
        prefs.getString(KEY_ACTIVE_CHAT, OfflineChatModelModule.id) ?: OfflineChatModelModule.id
    )
    val selectedChatModelId: StateFlow<String> = _selectedChatModelId.asStateFlow()

    companion object {
        private const val KEY_ACTIVE_ASR = "active_asr_model_id"
        private const val KEY_ACTIVE_CHAT = "active_chat_model_id"
    }

    init {
        refreshDiskStates()
        reconcileActiveSelections()
        observeNetworkForAutoResume()
    }

    private fun observeNetworkForAutoResume() {
        scope.launch {
            runCatching {
                connectivityObserver.observeOnline().collect { online ->
                    if (online) {
                        val pending = synchronized(autoResumeQueue) { autoResumeQueue.toList() }
                        for (id in pending) {
                            autoResumeQueue.remove(id)
                            startDownload(id)
                        }
                    }
                }
            }
        }
    }

    fun selectAsrModel(moduleId: String): Boolean {
        val mod = asrModules.find { it.id == moduleId } ?: return false
        if (!mod.isReadyOnDisk(modelsRootDir)) return false
        _selectedAsrModelId.value = moduleId
        prefs.edit().putString(KEY_ACTIVE_ASR, moduleId).apply()
        return true
    }

    fun selectChatModel(moduleId: String): Boolean {
        val mod = chatModules.find { it.id == moduleId } ?: return false
        if (!mod.isReadyOnDisk(modelsRootDir)) return false
        val changed = _selectedChatModelId.value != moduleId
        _selectedChatModelId.value = moduleId
        prefs.edit().putString(KEY_ACTIVE_CHAT, moduleId).apply()
        if (changed) onActiveChatChanged(moduleId)
        return true
    }

    private fun reconcileActiveSelections() {
        val curAsr = asrModules.find { it.id == _selectedAsrModelId.value }
        if (curAsr == null || !curAsr.isReadyOnDisk(modelsRootDir)) {
            val fallback = asrModules.firstOrNull { it.isReadyOnDisk(modelsRootDir) } ?: PersianAsrModelModule
            _selectedAsrModelId.value = fallback.id
            prefs.edit().putString(KEY_ACTIVE_ASR, fallback.id).apply()
        }

        val curChat = chatModules.find { it.id == _selectedChatModelId.value }
        if (curChat == null || !curChat.isReadyOnDisk(modelsRootDir)) {
            val fallback = chatModules.firstOrNull { it.isReadyOnDisk(modelsRootDir) } ?: OfflineChatModelModule
            val changed = _selectedChatModelId.value != fallback.id
            _selectedChatModelId.value = fallback.id
            prefs.edit().putString(KEY_ACTIVE_CHAT, fallback.id).apply()
            if (changed) onActiveChatChanged(fallback.id)
        }
    }

    fun refreshDiskStates() {
        val updated = LinkedHashMap<String, ModelStatus>(modules.size)
        var totalBytes = 0L
        for (module in modules) {
            totalBytes += module.occupiedDiskBytes(modelsRootDir)
            val current = _statuses.value[module.id]
            if (activeJobs.containsKey(module.id) &&
                (current is ModelStatus.Downloading || current is ModelStatus.Extracting)
            ) {
                updated[module.id] = current
                continue
            }

            updated[module.id] = when {
                module.isComingSoon -> ModelStatus.ComingSoon
                module.isReadyOnDisk(modelsRootDir) -> {
                    val healthy = module.verifyIntegrity(modelsRootDir)
                    if (healthy) {
                        ModelStatus.Ready(module.occupiedDiskBytes(modelsRootDir), verifiedHealthy = true)
                    } else {
                        ModelStatus.Error(
                            messageFa = "فایل این بسته ناقص یا آسیب‌دیده است. لطفاً آن را حذف و دوباره دانلود کنید.",
                            downloadedBytes = 0L,
                            totalBytes = module.downloadSizeBytes
                        )
                    }
                }
                else -> {
                    val partial = module.partialDownloadBytes(modelsRootDir)
                    if (partial > 0L) {
                        ModelStatus.Paused(partial, module.downloadSizeBytes)
                    } else {
                        ModelStatus.NotDownloaded
                    }
                }
            }
        }
        _statuses.value = updated
        _totalOccupiedBytes.value = totalBytes
        _availableDeviceBytes.value = queryAvailableFreeBytes()
    }

    fun queryAvailableFreeBytes(): Long = runCatching {
        StatFs(modelsRootDir.absolutePath).availableBytes
    }.getOrDefault(0L)

    fun verifyModelIntegrity(moduleId: String): Boolean {
        val module = modules.find { it.id == moduleId } ?: return false
        val ok = module.verifyIntegrity(modelsRootDir)
        if (!ok && module.isReadyOnDisk(modelsRootDir)) {
            updateStatus(
                moduleId,
                ModelStatus.Error(
                    messageFa = "بررسی سلامت فایل ناموفق بود؛ لطفاً حذف و دوباره دانلود کنید.",
                    downloadedBytes = 0L,
                    totalBytes = module.downloadSizeBytes
                )
            )
        } else if (ok) {
            updateStatus(moduleId, ModelStatus.Ready(module.occupiedDiskBytes(modelsRootDir), true))
        }
        return ok
    }

    // -------------------------------------------------------------------------
    // ASR accessors (Floating/Live always uses Fast; File/Subtitle uses active)
    // -------------------------------------------------------------------------

    /** True when the default Persian Fast ASR OR an active multilingual TinyASR model is ready. */
    fun areAsrModelsReady(): Boolean =
        activeTinyAsrFile() != null && sileroVadFile() != null

    fun isPersianAsrReady(): Boolean = areAsrModelsReady()

    /** True when ANY of the ASR packs (Persian tiers or TinyASR catalog) is downloaded. */
    fun isAnyAsrReady(): Boolean =
        asrModules.any { it.isReadyOnDisk(modelsRootDir) } || tinyAsrCatalog.activeTinyModelFile() != null

    fun activeTinyAsrFile(): File? =
        tinyAsrCatalog.activeTinyModelFile() ?: persianAsrFile()

    fun activeTinyAsrLangCode(): String =
        tinyAsrCatalog.activeTinyItem()?.primaryLangCode ?: "fa"

    fun activeTinyAsrDisplayName(): String =
        tinyAsrCatalog.activeTinyItem()?.nativeName ?: "فارسی (سریع)"

    fun resolveEffectiveFileAsrModelId(): String? {
        if (tinyAsrCatalog.activeTinyModelFile() != null) return PersianAsrModelModule.id
        val sel = asrModules.find { it.id == _selectedAsrModelId.value }
        if (sel != null && sel.isReadyOnDisk(modelsRootDir)) return sel.id
        return asrModules.firstOrNull { it.isReadyOnDisk(modelsRootDir) }?.id
    }

    fun activeAsrTierLabelFa(): String {
        tinyAsrCatalog.activeTinyItem()?.let { return it.nativeName }
        val id = resolveEffectiveFileAsrModelId() ?: _selectedAsrModelId.value
        return asrModules.find { it.id == id }?.shortTierFa ?: "سریع"
    }

    fun persianAsrFile(): File? =
        PersianAsrModelModule.artifacts.firstOrNull()
            ?.resolveFinalFile(PersianAsrModelModule.moduleDir(modelsRootDir))
            ?.takeIf { it.exists() }

    fun sileroVadFile(): File? =
        PersianAsrModelModule.artifacts.getOrNull(1)
            ?.resolveFinalFile(PersianAsrModelModule.moduleDir(modelsRootDir))
            ?.takeIf { it.exists() }

    fun accurateAsrFiles(): AccurateAsrFiles? {
        if (!AccurateAsrModelModule.isReadyOnDisk(modelsRootDir)) return null
        val dir = AccurateAsrModelModule.moduleDir(modelsRootDir)
        val enc = AccurateAsrModelModule.artifacts[0].resolveFinalFile(dir)
        val dec = AccurateAsrModelModule.artifacts[1].resolveFinalFile(dir)
        val joi = AccurateAsrModelModule.artifacts[2].resolveFinalFile(dir)
        val tok = AccurateAsrModelModule.artifacts[3].resolveFinalFile(dir)
        return if (enc.exists() && dec.exists() && joi.exists() && tok.exists()) {
            AccurateAsrFiles(enc, dec, joi, tok)
        } else null
    }

    fun heavyAsrFile(): File? =
        HeavyAsrModelModule.primaryFile(modelsRootDir)
            ?.takeIf { HeavyAsrModelModule.isReadyOnDisk(modelsRootDir) }

    // -------------------------------------------------------------------------
    // Offline Chat accessors (Fast / Reasoning / Accurate)
    // -------------------------------------------------------------------------

    fun isOfflineChatReady(): Boolean = chatModules.any { it.isReadyOnDisk(modelsRootDir) }

    fun resolveEffectiveChatModelId(): String? {
        val sel = chatModules.find { it.id == _selectedChatModelId.value }
        if (sel != null && sel.isReadyOnDisk(modelsRootDir)) return sel.id
        return chatModules.firstOrNull { it.isReadyOnDisk(modelsRootDir) }?.id
    }

    fun activeChatTierLabelFa(): String {
        val id = resolveEffectiveChatModelId() ?: _selectedChatModelId.value
        return chatModules.find { it.id == id }?.shortTierFa ?: "سریع"
    }

    fun offlineChatModelFile(): File? {
        val id = resolveEffectiveChatModelId() ?: return null
        val mod = chatModules.find { it.id == id } ?: return null
        return mod.primaryFile(modelsRootDir)?.takeIf { it.exists() }
    }

    // -------------------------------------------------------------------------
    // Utility accessors (3-language TTS, OCR, Semantic Search)
    // -------------------------------------------------------------------------

    fun ttsModuleFor(lang: ShardyUiLanguage): AiModelModule = when (lang) {
        ShardyUiLanguage.FA -> PersianTtsModelModule
        ShardyUiLanguage.EN -> EnglishTtsModelModule
        ShardyUiLanguage.AR -> ArabicTtsModelModule
    }

    fun isTtsReadyFor(lang: ShardyUiLanguage): Boolean =
        ttsModuleFor(lang).isReadyOnDisk(modelsRootDir)

    fun isPersianTtsReady(): Boolean = PersianTtsModelModule.isReadyOnDisk(modelsRootDir)

    fun ttsOnnxFileFor(lang: ShardyUiLanguage): File? {
        val mod = ttsModuleFor(lang)
        val dir = mod.moduleDir(modelsRootDir)
        return mod.artifacts.firstOrNull()?.resolveFinalFile(dir)?.takeIf { it.exists() }
    }

    fun ttsConfigFileFor(lang: ShardyUiLanguage): File? {
        val mod = ttsModuleFor(lang)
        val dir = mod.moduleDir(modelsRootDir)
        return mod.artifacts.getOrNull(1)?.resolveFinalFile(dir)?.takeIf { it.exists() }
    }

    fun persianTtsOnnxFile(): File? = ttsOnnxFileFor(ShardyUiLanguage.FA)
    fun persianTtsConfigFile(): File? = ttsConfigFileFor(ShardyUiLanguage.FA)

    fun isOfflineOcrReady(): Boolean = OfflineOcrModelModule.isReadyOnDisk(modelsRootDir)

    fun ocrDataParentDir(): File? =
        OfflineOcrModelModule.moduleDir(modelsRootDir)
            .takeIf { OfflineOcrModelModule.isReadyOnDisk(modelsRootDir) }

    fun isSemanticEmbeddingReady(): Boolean = SemanticEmbeddingModelModule.isReadyOnDisk(modelsRootDir)

    fun semanticEmbeddingFile(): File? =
        SemanticEmbeddingModelModule.primaryFile(modelsRootDir)
            ?.takeIf { SemanticEmbeddingModelModule.isReadyOnDisk(modelsRootDir) }

    fun downloadAllAsrModels() {
        if (!PersianAsrModelModule.isReadyOnDisk(modelsRootDir)) {
            startDownload(PersianAsrModelModule.id)
        }
    }

    // -------------------------------------------------------------------------
    // Download, Pause, Auto-Resume & Delete
    // -------------------------------------------------------------------------

    fun startDownload(moduleId: String) {
        val module = modules.find { it.id == moduleId } ?: return
        if (module.isComingSoon || module.artifacts.isEmpty()) return
        if (module.verifyIntegrity(modelsRootDir)) {
            refreshDiskStates()
            reconcileActiveSelections()
            return
        }
        if (activeJobs[moduleId]?.isActive == true) return

        if (!connectivityObserver.isOnline()) {
            autoResumeQueue.add(moduleId)
            val partial = module.partialDownloadBytes(modelsRootDir)
            updateStatus(
                moduleId,
                ModelStatus.Error(
                    messageFa = "اتصال اینترنت قطع است. به‌محض وصل شدن اینترنت، دانلود به‌صورت خودکار ادامه پیدا می‌کند.",
                    downloadedBytes = partial,
                    totalBytes = module.downloadSizeBytes
                )
            )
            return
        }

        // Pre-flight storage check with friendly Persian error
        val freeBytes = queryAvailableFreeBytes()
        val partialAlready = module.partialDownloadBytes(modelsRootDir)
        val neededBytes = (module.downloadSizeBytes - partialAlready).coerceAtLeast(0L) + 64L * 1024L * 1024L
        if (freeBytes > 0L && freeBytes < neededBytes) {
            updateStatus(
                moduleId,
                ModelStatus.Error(
                    messageFa = "فضای خالی گوشی برای دانلود این بسته کافی نیست. لطفاً بخشی از حافظه را خالی کرده و دوباره تلاش کنید.",
                    downloadedBytes = partialAlready,
                    totalBytes = module.downloadSizeBytes
                )
            )
            return
        }

        autoResumeQueue.remove(moduleId)

        val job = scope.launch {
            val moduleDir = module.moduleDir(modelsRootDir).apply { mkdirs() }
            try {
                val totalExpected = module.downloadSizeBytes
                var completedArtifactsBytes = 0L

                for (artifact in module.artifacts) {
                    val existingFinal = artifact.resolveFinalFile(moduleDir)
                    val minValid = when {
                        artifact.expectedUncompressedBytes > 10_000_000L -> (artifact.expectedUncompressedBytes * 95L) / 100L
                        artifact.expectedUncompressedBytes > 0L -> (artifact.expectedUncompressedBytes * 90L) / 100L
                        else -> 1024L
                    }
                    if (existingFinal.exists() && existingFinal.length() >= minValid) {
                        completedArtifactsBytes += artifact.expectedCompressedBytes
                        continue
                    }

                    downloader.downloadAndPrepare(
                        artifact = artifact,
                        moduleDir = moduleDir,
                        onProgress = { dl, artTotal, speedBps ->
                            val grandTotal = maxOf(totalExpected, completedArtifactsBytes + artTotal)
                            updateStatus(
                                moduleId,
                                ModelStatus.Downloading(
                                    downloadedBytes = completedArtifactsBytes + dl,
                                    totalBytes = grandTotal,
                                    bytesPerSecond = speedBps
                                )
                            )
                        },
                        onExtracting = {
                            updateStatus(moduleId, ModelStatus.Extracting)
                        }
                    )
                    completedArtifactsBytes += artifact.expectedCompressedBytes
                }

                val healthy = module.verifyIntegrity(modelsRootDir)
                if (healthy) {
                    updateStatus(moduleId, ModelStatus.Ready(module.occupiedDiskBytes(modelsRootDir), true))
                    // Auto-activate if no other model in that group was ready
                    if (asrModules.any { it.id == moduleId } &&
                        asrModules.count { it.isReadyOnDisk(modelsRootDir) } == 1
                    ) {
                        selectAsrModel(moduleId)
                    }
                    if (chatModules.any { it.id == moduleId } &&
                        chatModules.count { it.isReadyOnDisk(modelsRootDir) } == 1
                    ) {
                        selectChatModel(moduleId)
                    }
                } else {
                    updateStatus(
                        moduleId,
                        ModelStatus.Error(
                            messageFa = "بررسی سلامت فایل دانلودشده ناموفق بود. لطفاً دوباره دانلود کنید.",
                            downloadedBytes = 0L,
                            totalBytes = module.downloadSizeBytes
                        )
                    )
                }
                recalculateStorage()
            } catch (_: CancellationException) {
                autoResumeQueue.remove(moduleId)
                val partial = module.partialDownloadBytes(modelsRootDir)
                if (partial > 0L) {
                    updateStatus(moduleId, ModelStatus.Paused(partial, module.downloadSizeBytes))
                } else {
                    updateStatus(moduleId, ModelStatus.NotDownloaded)
                }
                recalculateStorage()
            } catch (e: Exception) {
                val partial = module.partialDownloadBytes(modelsRootDir)
                val isNetworkError = e is UnknownHostException || e is SocketTimeoutException || !connectivityObserver.isOnline()
                if (isNetworkError) {
                    autoResumeQueue.add(moduleId)
                }
                val errorMessage = when {
                    e is UnknownHostException || !connectivityObserver.isOnline() ->
                        "اتصال اینترنت قطع شد. پس از وصل شدن مجدد اینترنت، دانلود خودکار از همین نقطه ادامه می‌یابد."
                    e is SocketTimeoutException ->
                        "پاسخ سرور دانلود طول کشید. دانلود به‌صورت خودکار یا با زدن «ادامه» از همین نقطه ادامه می‌یابد."
                    e is IOException ->
                        e.message?.takeIf { it.isNotBlank() && !it.contains("http", ignoreCase = true) }
                            ?: "دانلود موقتاً متوقف شد. می‌توانید از همین نقطه ادامه دهید."
                    else ->
                        "هنگام دانلود خطایی رخ داد. می‌توانید دوباره از همین نقطه ادامه دهید."
                }
                updateStatus(
                    moduleId,
                    ModelStatus.Error(
                        messageFa = errorMessage,
                        downloadedBytes = partial,
                        totalBytes = module.downloadSizeBytes
                    )
                )
                recalculateStorage()
            } finally {
                activeJobs.remove(moduleId)
            }
        }

        activeJobs[moduleId] = job
    }

    fun pauseDownload(moduleId: String) {
        autoResumeQueue.remove(moduleId)
        activeJobs[moduleId]?.cancel()
    }

    fun deleteModel(moduleId: String) {
        autoResumeQueue.remove(moduleId)
        activeJobs.remove(moduleId)?.cancel()
        onModelDeleted(moduleId)
        val dir = File(modelsRootDir, moduleId)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
        val module = modules.find { it.id == moduleId }
        if (module != null && !module.isComingSoon) {
            updateStatus(moduleId, ModelStatus.NotDownloaded)
        }
        reconcileActiveSelections()
        recalculateStorage()
    }

    private fun updateStatus(moduleId: String, status: ModelStatus) {
        _statuses.update { current ->
            current.toMutableMap().apply { put(moduleId, status) }
        }
    }

    private fun recalculateStorage() {
        _totalOccupiedBytes.value = modules.sumOf { it.occupiedDiskBytes(modelsRootDir) }
        _availableDeviceBytes.value = queryAvailableFreeBytes()
    }
}
