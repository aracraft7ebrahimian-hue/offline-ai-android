package com.offlineai.app.model

import java.io.File

/**
 * Capability categories supported by OfflineAI's modular architecture.
 * Adding a new AI feature (such as Offline Chat or Text-to-Speech) requires implementing
 * [AiModelModule] and registering it in [ModelManager] without rewriting UI or storage logic.
 */
enum class ModelCapability(val titleFa: String) {
    SPEECH_TO_TEXT("تبدیل صدا به متن"),
    VOICE_ACTIVITY_DETECTION("تشخیص گفتار (VAD)"),
    OFFLINE_CHAT("چت آفلاین"),
    TEXT_TO_SPEECH("تبدیل متن به صدا")
}

/**
 * Single downloadable file belonging to an [AiModelModule].
 */
data class ModelArtifact(
    val id: String,
    val downloadUrl: String,
    val finalFileName: String,
    val expectedCompressedBytes: Long,
    val expectedUncompressedBytes: Long,
    val isGzipped: Boolean
)

/**
 * Runtime lifecycle state of any model module.
 */
sealed interface ModelStatus {
    data object ComingSoon : ModelStatus
    data object NotDownloaded : ModelStatus
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : ModelStatus {
        val progress: Float
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }

    data class Paused(
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : ModelStatus {
        val progress: Float
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }

    data object Extracting : ModelStatus
    data class Ready(val diskBytes: Long) : ModelStatus
    data class Error(
        val messageFa: String,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L
    ) : ModelStatus
}

/**
 * Unified contract implemented by every AI model module in the app.
 * Provides consistent download, delete, inspect, and execution readiness hooks.
 */
interface AiModelModule {
    val id: String
    val nameFa: String
    val subtitleFa: String
    val descriptionFa: String
    val capability: ModelCapability
    val artifacts: List<ModelArtifact>
    val isComingSoon: Boolean get() = false

    /** Approximate download size shown before download starts. */
    val downloadSizeBytes: Long
        get() = artifacts.sumOf { it.expectedCompressedBytes }

    /** Resolves the final on-disk path of the primary artifact for execution. */
    fun primaryFile(modelsRootDir: File): File? =
        artifacts.firstOrNull()?.let { File(File(modelsRootDir, id), it.finalFileName) }

    /** Returns true when every artifact exists on disk and passes size sanity check. */
    fun isReadyOnDisk(modelsRootDir: File): Boolean {
        if (isComingSoon || artifacts.isEmpty()) return false
        val dir = File(modelsRootDir, id)
        return artifacts.all { artifact ->
            val file = File(dir, artifact.finalFileName)
            val minValidBytes = if (artifact.expectedUncompressedBytes > 10_000_000L) {
                (artifact.expectedUncompressedBytes * 95L) / 100L
            } else {
                1024L
            }
            file.exists() && file.length() >= minValidBytes
        }
    }

    /** Total bytes currently occupied by this module on disk (including partial downloads). */
    fun occupiedDiskBytes(modelsRootDir: File): Long {
        val dir = File(modelsRootDir, id)
        if (!dir.exists()) return 0L
        return dir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
    }

    /** Bytes already downloaded in a `.part` file, enabling instant resume indication. */
    fun partialDownloadBytes(modelsRootDir: File): Long {
        val dir = File(modelsRootDir, id)
        if (!dir.exists()) return 0L
        return artifacts.sumOf { artifact ->
            val part = File(dir, "${artifact.finalFileName}.part")
            if (part.exists()) part.length() else 0L
        }
    }
}
