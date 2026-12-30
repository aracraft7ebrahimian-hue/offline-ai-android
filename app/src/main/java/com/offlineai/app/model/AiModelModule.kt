package com.offlineai.app.model

import java.io.File
import java.io.RandomAccessFile

enum class ModelCapability(val titleFa: String) {
    SPEECH_TO_TEXT("تبدیل صدا به متن"),
    VOICE_ACTIVITY_DETECTION("تشخیص گفتار از سکوت"),
    OFFLINE_CHAT("چت آفلاین شاردی"),
    OFFLINE_OCR("خواندن عکس و متن (OCR)"),
    SEMANTIC_SEARCH("جستجوی معنایی آفلاین"),
    TEXT_TO_SPEECH("تبدیل متن به صدا")
}

data class ModelArtifact(
    val id: String,
    val downloadUrl: String,
    val finalFileName: String,
    val expectedCompressedBytes: Long,
    val expectedUncompressedBytes: Long,
    val isGzipped: Boolean,
    /** Optional relative subdirectory inside the module folder (e.g. "tessdata" for OCR). */
    val subDir: String = "",
    /** Optional 4-byte file header magic check (e.g. "GGUF") for integrity validation. */
    val expectedMagicAscii: String? = null
) {
    fun resolveDir(moduleDir: File): File =
        if (subDir.isBlank()) moduleDir else File(moduleDir, subDir)

    fun resolveFinalFile(moduleDir: File): File =
        File(resolveDir(moduleDir), finalFileName)

    fun resolvePartFile(moduleDir: File): File =
        File(resolveDir(moduleDir), "$finalFileName.part")
}

sealed interface ModelStatus {
    data object ComingSoon : ModelStatus
    data object NotDownloaded : ModelStatus
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val bytesPerSecond: Long = 0L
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
    data class Ready(val diskBytes: Long, val verifiedHealthy: Boolean = true) : ModelStatus
    data class Error(
        val messageFa: String,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L
    ) : ModelStatus
}

interface AiModelModule {
    val id: String
    val nameFa: String
    val subtitleFa: String
    val descriptionFa: String
    val capability: ModelCapability
    val artifacts: List<ModelArtifact>
    val isComingSoon: Boolean get() = false

    val downloadSizeBytes: Long
        get() = artifacts.sumOf { it.expectedCompressedBytes }

    fun moduleDir(modelsRootDir: File): File = File(modelsRootDir, id)

    fun primaryFile(modelsRootDir: File): File? =
        artifacts.firstOrNull()?.resolveFinalFile(moduleDir(modelsRootDir))

    fun isReadyOnDisk(modelsRootDir: File): Boolean {
        if (isComingSoon || artifacts.isEmpty()) return false
        val dir = moduleDir(modelsRootDir)
        return artifacts.all { artifact ->
            val file = artifact.resolveFinalFile(dir)
            val minValidBytes = if (artifact.expectedUncompressedBytes > 10_000_000L) {
                (artifact.expectedUncompressedBytes * 95L) / 100L
            } else {
                (artifact.expectedUncompressedBytes * 80L) / 100L
            }.coerceAtLeast(1024L)
            file.exists() && file.length() >= minValidBytes
        }
    }

    /** Deep file integrity check: size threshold + magic header verification where applicable. */
    fun verifyIntegrity(modelsRootDir: File): Boolean {
        if (!isReadyOnDisk(modelsRootDir)) return false
        val dir = moduleDir(modelsRootDir)
        return artifacts.all { artifact ->
            val file = artifact.resolveFinalFile(dir)
            val magic = artifact.expectedMagicAscii
            if (magic.isNullOrEmpty()) {
                true
            } else {
                runCatching {
                    val buf = ByteArray(magic.length)
                    RandomAccessFile(file, "r").use { raf ->
                        if (raf.length() < magic.length) return@runCatching false
                        raf.readFully(buf)
                    }
                    String(buf, Charsets.US_ASCII) == magic
                }.getOrDefault(false)
            }
        }
    }

    fun occupiedDiskBytes(modelsRootDir: File): Long {
        val dir = moduleDir(modelsRootDir)
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun partialDownloadBytes(modelsRootDir: File): Long {
        val dir = moduleDir(modelsRootDir)
        if (!dir.exists()) return 0L
        return artifacts.sumOf { artifact ->
            val part = artifact.resolvePartFile(dir)
            if (part.exists()) part.length() else 0L
        }
    }
}
