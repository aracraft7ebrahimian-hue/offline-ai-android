package com.offlineai.app.model

import android.content.Context
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.model.modules.OfflineOcrModelModule
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.SemanticEmbeddingModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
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
import java.util.concurrent.ConcurrentHashMap

/**
 * Coordinates all 5 modular offline AI models (ASR, VAD, Shardy Offline Chat, OCR, Semantic Search):
 * resumable download with live speed, pause/resume, file integrity check, delete, and disk accounting.
 */
class ModelManager(
    context: Context,
    private val connectivityObserver: ConnectivityObserver,
    private val onModelDeleted: (moduleId: String) -> Unit = {}
) {
    val modelsRootDir: File = File(context.filesDir, "models").apply { mkdirs() }

    val modules: List<AiModelModule> = listOf(
        PersianAsrModelModule,
        SileroVadModelModule,
        OfflineChatModelModule,
        OfflineOcrModelModule,
        SemanticEmbeddingModelModule
    )

    private val downloader = ResumableDownloader()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _statuses = MutableStateFlow<Map<String, ModelStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, ModelStatus>> = _statuses.asStateFlow()

    private val _totalOccupiedBytes = MutableStateFlow(0L)
    val totalOccupiedBytes: StateFlow<Long> = _totalOccupiedBytes.asStateFlow()

    init {
        refreshDiskStates()
    }

    fun areAsrModelsReady(): Boolean =
        PersianAsrModelModule.isReadyOnDisk(modelsRootDir) &&
            SileroVadModelModule.isReadyOnDisk(modelsRootDir)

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
                            messageFa = "فایل این مدل ناقص یا آسیب‌دیده است. لطفاً آن را حذف و دوباره دانلود کنید.",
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
    }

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

    fun isPersianAsrReady(): Boolean =
        PersianAsrModelModule.isReadyOnDisk(modelsRootDir) &&
            SileroVadModelModule.isReadyOnDisk(modelsRootDir)

    fun persianAsrFile(): File? =
        PersianAsrModelModule.primaryFile(modelsRootDir)?.takeIf { it.exists() }

    fun sileroVadFile(): File? =
        SileroVadModelModule.primaryFile(modelsRootDir)?.takeIf { it.exists() }

    fun isOfflineChatReady(): Boolean =
        OfflineChatModelModule.isReadyOnDisk(modelsRootDir)

    fun offlineChatModelFile(): File? =
        OfflineChatModelModule.primaryFile(modelsRootDir)
            ?.takeIf { OfflineChatModelModule.isReadyOnDisk(modelsRootDir) }

    fun isOfflineOcrReady(): Boolean =
        OfflineOcrModelModule.isReadyOnDisk(modelsRootDir)

    /** Parent folder containing `tessdata/fas.traineddata` and `tessdata/eng.traineddata`. */
    fun ocrDataParentDir(): File? =
        OfflineOcrModelModule.moduleDir(modelsRootDir)
            .takeIf { OfflineOcrModelModule.isReadyOnDisk(modelsRootDir) }

    fun isSemanticEmbeddingReady(): Boolean =
        SemanticEmbeddingModelModule.isReadyOnDisk(modelsRootDir)

    fun semanticEmbeddingFile(): File? =
        SemanticEmbeddingModelModule.primaryFile(modelsRootDir)
            ?.takeIf { SemanticEmbeddingModelModule.isReadyOnDisk(modelsRootDir) }

    fun downloadAllAsrModels() {
        if (!PersianAsrModelModule.isReadyOnDisk(modelsRootDir)) {
            startDownload(PersianAsrModelModule.id)
        }
        if (!SileroVadModelModule.isReadyOnDisk(modelsRootDir)) {
            startDownload(SileroVadModelModule.id)
        }
    }

    fun startDownload(moduleId: String) {
        val module = modules.find { it.id == moduleId } ?: return
        if (module.isComingSoon || module.artifacts.isEmpty()) return
        if (module.verifyIntegrity(modelsRootDir)) {
            refreshDiskStates()
            return
        }
        if (activeJobs[moduleId]?.isActive == true) return

        if (!connectivityObserver.isOnline()) {
            val partial = module.partialDownloadBytes(modelsRootDir)
            updateStatus(
                moduleId,
                ModelStatus.Error(
                    messageFa = "اتصال اینترنت برقرار نیست. فقط برای دانلود مدل به اینترنت نیاز است؛ پس از دانلود همه‌چیز کاملاً آفلاین کار می‌کند.",
                    downloadedBytes = partial,
                    totalBytes = module.downloadSizeBytes
                )
            )
            return
        }

        val job = scope.launch {
            val moduleDir = module.moduleDir(modelsRootDir).apply { mkdirs() }
            try {
                val totalExpected = module.downloadSizeBytes
                var completedArtifactsBytes = 0L

                for (artifact in module.artifacts) {
                    val existingFinal = artifact.resolveFinalFile(moduleDir)
                    val minValid = if (artifact.expectedUncompressedBytes > 10_000_000L) {
                        (artifact.expectedUncompressedBytes * 95L) / 100L
                    } else 1024L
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
                } else {
                    updateStatus(
                        moduleId,
                        ModelStatus.Error(
                            messageFa = "فایل دانلودشده در بررسی سلامت تایید نشد. لطفاً دوباره دانلود کنید.",
                            downloadedBytes = 0L,
                            totalBytes = module.downloadSizeBytes
                        )
                    )
                }
                recalculateTotalBytes()
            } catch (_: CancellationException) {
                val partial = module.partialDownloadBytes(modelsRootDir)
                if (partial > 0L) {
                    updateStatus(moduleId, ModelStatus.Paused(partial, module.downloadSizeBytes))
                } else {
                    updateStatus(moduleId, ModelStatus.NotDownloaded)
                }
                recalculateTotalBytes()
            } catch (e: Exception) {
                val partial = module.partialDownloadBytes(modelsRootDir)
                val errorMessage = when (e) {
                    is UnknownHostException ->
                        "اتصال به سرور دانلود برقرار نشد. اینترنت خود را بررسی کنید و از همین‌جا ادامه دهید."
                    is SocketTimeoutException ->
                        "زمان پاسخ سرور به پایان رسید. می‌توانید دانلود را از همین‌جا ادامه دهید."
                    is IOException ->
                        e.message?.takeIf { it.isNotBlank() }
                            ?: "دانلود متوقف شد. می‌توانید از همان‌جا ادامه دهید."
                    else ->
                        "خطای غیرمنتظره هنگام دانلود مدل. می‌توانید دوباره از همین‌جا ادامه دهید."
                }
                updateStatus(
                    moduleId,
                    ModelStatus.Error(
                        messageFa = errorMessage,
                        downloadedBytes = partial,
                        totalBytes = module.downloadSizeBytes
                    )
                )
                recalculateTotalBytes()
            } finally {
                activeJobs.remove(moduleId)
            }
        }

        activeJobs[moduleId] = job
    }

    fun pauseDownload(moduleId: String) {
        activeJobs[moduleId]?.cancel()
    }

    fun deleteModel(moduleId: String) {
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
        recalculateTotalBytes()
    }

    private fun updateStatus(moduleId: String, status: ModelStatus) {
        _statuses.update { current ->
            current.toMutableMap().apply { put(moduleId, status) }
        }
    }

    private fun recalculateTotalBytes() {
        _totalOccupiedBytes.value = modules.sumOf { it.occupiedDiskBytes(modelsRootDir) }
    }
}
