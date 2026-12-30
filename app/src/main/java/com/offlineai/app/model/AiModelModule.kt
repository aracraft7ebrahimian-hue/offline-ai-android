package com.offlineai.app.model

import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

enum class ModelCapability(val titleFa: String) {
    SPEECH_TO_TEXT("صوت به متن"),
    VOICE_ACTIVITY_DETECTION("تشخیص گفتار از سکوت"),
    OFFLINE_CHAT("چت آفلاین"),
    OFFLINE_OCR("خواندن عکس و متن"),
    SEMANTIC_SEARCH("جستجوی معنایی"),
    TEXT_TO_SPEECH("صدای شاردی")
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
    val expectedMagicAscii: String? = null,
    /** Optional SHA-256 hex digest (lowercase) verified after download and during health checks. */
    val expectedSha256: String? = null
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

    /** Short single-word Persian tier label (e.g. «سریع», «دقیق», «سنگین», «استدلال»). */
    val shortTierFa: String get() = ""
    /** Required device RAM summary (e.g. «۴ گیگ», «۶ گیگ+»). */
    val ramRequiredFa: String get() = "۴ گیگ"
    /** Short speed label. */
    val speedLabelFa: String get() = "سریع"
    /** Short accuracy label. */
    val accuracyLabelFa: String get() = "بالا"
    /** True for 6 GB+ heavy models that show a Persian warning dialog before download. */
    val requiresHighRamWarning: Boolean get() = false
    /** Custom high-RAM warning body shown before downloading heavy models. */
    val highRamWarningFa: String
        get() = "این بسته حجم زیادی دارد و برای گوشی‌های دارای ۶ گیگابایت رم به بالا طراحی شده است. روی گوشی‌های ضعیف‌تر ممکن است کند اجرا شود یا حافظه کافی نباشد."
    /** True for the default model in ASR or Chat group. */
    val isDefaultInGroup: Boolean get() = false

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
            val minValidBytes = when {
                artifact.expectedUncompressedBytes > 10_000_000L -> (artifact.expectedUncompressedBytes * 95L) / 100L
                artifact.expectedUncompressedBytes > 0L -> (artifact.expectedUncompressedBytes * 80L) / 100L
                else -> 1024L
            }.coerceAtLeast(1024L)
            file.exists() && file.length() >= minValidBytes
        }
    }

    /** Deep file integrity check: size threshold + magic header + SHA-256 verification where applicable. */
    fun verifyIntegrity(modelsRootDir: File): Boolean {
        if (!isReadyOnDisk(modelsRootDir)) return false
        val dir = moduleDir(modelsRootDir)
        return artifacts.all { artifact ->
            val file = artifact.resolveFinalFile(dir)
            val magicOk = artifact.expectedMagicAscii.isNullOrEmpty() || runCatching {
                val magic = artifact.expectedMagicAscii!!
                val buf = ByteArray(magic.length)
                RandomAccessFile(file, "r").use { raf ->
                    if (raf.length() < magic.length) return@runCatching false
                    raf.readFully(buf)
                }
                String(buf, Charsets.US_ASCII) == magic
            }.getOrDefault(false)
            if (!magicOk) return@all false

            val sha = artifact.expectedSha256
            if (sha.isNullOrEmpty()) {
                true
            } else {
                val sidecar = File(file.parentFile, "${file.name}.sha256")
                if (sidecar.exists() && sidecar.readText().trim().equals(sha, ignoreCase = true) &&
                    file.length() == artifact.expectedUncompressedBytes
                ) {
                    true
                } else {
                    val computed = computeFileSha256(file)
                    val match = computed.equals(sha, ignoreCase = true)
                    if (match) runCatching { sidecar.writeText(sha.lowercase()) }
                    match
                }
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

fun computeFileSha256(file: File): String {
    if (!file.exists()) return ""
    return runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        FileInputStream(file).use { fis ->
            while (true) {
                val read = fis.read(buf)
                if (read == -1) break
                digest.update(buf, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")
}
