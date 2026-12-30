package com.offlineai.app.model

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/**
 * Resumable HTTP downloader supporting:
 * - Cross-host redirects (Hugging Face & GitHub raw CDN) preserving Range headers
 * - Byte-exact resume via `.part` files
 * - Real-time speed measurement (bytes/sec)
 * - Streaming GZIP extraction & file integrity checks
 */
class ResumableDownloader {

    companion object {
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val BUFFER_SIZE = 64 * 1024
        private const val MAX_REDIRECTS = 10
        private const val USER_AGENT = "Shardy-Android/3.0"
    }

    suspend fun downloadAndPrepare(
        artifact: ModelArtifact,
        moduleDir: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long, bytesPerSecond: Long) -> Unit,
        onExtracting: () -> Unit
    ): File = withContext(Dispatchers.IO) {
        val targetDir = artifact.resolveDir(moduleDir)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw IOException("امکان ایجاد پوشه ذخیره مدل وجود ندارد.")
        }

        val finalFile = artifact.resolveFinalFile(moduleDir)
        val minExpected = when {
            artifact.expectedUncompressedBytes > 10_000_000L -> (artifact.expectedUncompressedBytes * 95L) / 100L
            artifact.expectedUncompressedBytes > 0L -> (artifact.expectedUncompressedBytes * 90L) / 100L
            else -> 1024L
        }
        if (finalFile.exists() && finalFile.length() >= minExpected) {
            return@withContext finalFile
        }

        val partFile = artifact.resolvePartFile(moduleDir)
        var existingBytes = if (partFile.exists()) partFile.length() else 0L

        val alreadyComplete =
            artifact.expectedCompressedBytes > 0L && existingBytes == artifact.expectedCompressedBytes

        if (!alreadyComplete) {
            val connection = openConnectionFollowingRedirects(artifact.downloadUrl, existingBytes)
            try {
                val responseCode = connection.responseCode
                val appendMode: Boolean
                val totalBytes: Long

                when (responseCode) {
                    HttpURLConnection.HTTP_PARTIAL -> {
                        appendMode = true
                        val contentRange = connection.getHeaderField("Content-Range")
                        totalBytes = parseTotalFromContentRange(contentRange)
                            ?: (existingBytes + connection.contentLengthLong.coerceAtLeast(0L))
                                .takeIf { it > 0L }
                            ?: artifact.expectedCompressedBytes
                    }
                    HttpURLConnection.HTTP_OK -> {
                        appendMode = false
                        existingBytes = 0L
                        totalBytes = connection.contentLengthLong
                            .takeIf { it > 0L }
                            ?: artifact.expectedCompressedBytes
                    }
                    416 -> {
                        if (existingBytes >= artifact.expectedCompressedBytes && existingBytes > 0L) {
                            totalBytes = existingBytes
                            appendMode = true
                        } else {
                            partFile.delete()
                            throw IOException("فایل نیمه‌کاره معتبر نبود؛ لطفاً دوباره دانلود را بزنید.")
                        }
                    }
                    else -> {
                        throw IOException("سرور دانلود پاسخ نامعتبر داد (کد $responseCode).")
                    }
                }

                if (responseCode != 416) {
                    var downloaded = existingBytes
                    var windowStartBytes = downloaded
                    var windowStartTime = System.currentTimeMillis()
                    var currentSpeed = 0L
                    onProgress(downloaded, totalBytes, 0L)

                    connection.inputStream.use { rawIn ->
                        BufferedInputStream(rawIn, BUFFER_SIZE).use { input ->
                            FileOutputStream(partFile, appendMode).use { fos ->
                                BufferedOutputStream(fos, BUFFER_SIZE).use { output ->
                                    val buffer = ByteArray(BUFFER_SIZE)
                                    var lastEmitTime = windowStartTime
                                    while (true) {
                                        currentCoroutineContext().ensureActive()
                                        val read = input.read(buffer)
                                        if (read == -1) break
                                        output.write(buffer, 0, read)
                                        downloaded += read
                                        val now = System.currentTimeMillis()
                                        val elapsedWindow = now - windowStartTime
                                        if (elapsedWindow >= 600L) {
                                            val deltaBytes = (downloaded - windowStartBytes).coerceAtLeast(0L)
                                            currentSpeed = (deltaBytes * 1000L) / elapsedWindow.coerceAtLeast(1L)
                                            windowStartBytes = downloaded
                                            windowStartTime = now
                                        }
                                        if (now - lastEmitTime >= 160L || downloaded >= totalBytes) {
                                            onProgress(downloaded, totalBytes, currentSpeed)
                                            lastEmitTime = now
                                        }
                                    }
                                    output.flush()
                                }
                            }
                        }
                    }
                    onProgress(downloaded, totalBytes, currentSpeed)
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                connection.disconnect()
            }
        }

        onExtracting()
        currentCoroutineContext().ensureActive()

        val tempFile = File(targetDir, "${artifact.finalFileName}.tmp")
        if (tempFile.exists()) tempFile.delete()

        if (artifact.isGzipped) {
            try {
                FileInputStream(partFile).use { fis ->
                    BufferedInputStream(fis, BUFFER_SIZE).use { bis ->
                        GZIPInputStream(bis, BUFFER_SIZE).use { gzipIn ->
                            FileOutputStream(tempFile).use { fos ->
                                BufferedOutputStream(fos, BUFFER_SIZE).use { bos ->
                                    val buffer = ByteArray(BUFFER_SIZE)
                                    while (true) {
                                        currentCoroutineContext().ensureActive()
                                        val read = gzipIn.read(buffer)
                                        if (read == -1) break
                                        bos.write(buffer, 0, read)
                                    }
                                    bos.flush()
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                tempFile.delete()
                throw e
            } catch (e: Exception) {
                tempFile.delete()
                partFile.delete()
                throw IOException("فایل دانلودشده سالم نبود و استخراج نشد. لطفاً دوباره دانلود کنید.", e)
            }
        } else {
            val minValid = if (artifact.expectedUncompressedBytes > 10_000_000L) {
                (artifact.expectedUncompressedBytes * 98L) / 100L
            } else {
                (artifact.expectedUncompressedBytes * 80L) / 100L
            }.coerceAtLeast(1024L)
            if (!partFile.exists() || partFile.length() < minValid) {
                throw IOException("دانلود فایل کامل نشده است. می‌توانید ادامه دانلود را از همین نقطه بزنید.")
            }
            if (!partFile.renameTo(tempFile)) {
                partFile.copyTo(tempFile, overwrite = true)
            }
        }

        // Verify optional magic header (e.g. GGUF) before committing
        val magic = artifact.expectedMagicAscii
        if (!magic.isNullOrEmpty()) {
            val header = ByteArray(magic.length)
            FileInputStream(tempFile).use { fis ->
                if (fis.read(header) != magic.length || String(header, Charsets.US_ASCII) != magic) {
                    tempFile.delete()
                    partFile.delete()
                    throw IOException("بررسی سلامت فایل مدل ناموفق بود. لطفاً دوباره دانلود کنید.")
                }
            }
        }

        // Verify optional SHA-256 checksum before committing
        val expectedSha = artifact.expectedSha256
        if (!expectedSha.isNullOrEmpty()) {
            val actualSha = computeFileSha256(tempFile)
            if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                tempFile.delete()
                partFile.delete()
                File(targetDir, "${artifact.finalFileName}.sha256").delete()
                throw IOException("بررسی اصالت فایل دانلودشده ناموفق بود. لطفاً دوباره دانلود کنید.")
            }
        }

        if (finalFile.exists()) finalFile.delete()
        if (!tempFile.renameTo(finalFile)) {
            tempFile.copyTo(finalFile, overwrite = true)
            tempFile.delete()
        }
        if (!expectedSha.isNullOrEmpty()) {
            runCatching { File(targetDir, "${artifact.finalFileName}.sha256").writeText(expectedSha.lowercase()) }
        }
        partFile.delete()

        finalFile
    }

    private fun openConnectionFollowingRedirects(
        startUrl: String,
        rangeStartBytes: Long
    ): HttpURLConnection {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS) {
            val url = URL(currentUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept-Encoding", "identity")
                if (rangeStartBytes > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStartBytes-")
                }
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 || code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("آدرس تغییر مسیر دانلود نامعتبر است.")
                }
                currentUrl = URL(url, location).toString()
            } else {
                return conn
            }
        }
        throw IOException("تعداد تغییر مسیرهای دانلود بیش از حد مجاز بود.")
    }

    private fun parseTotalFromContentRange(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val slash = header.lastIndexOf('/')
        if (slash == -1 || slash + 1 >= header.length) return null
        return header.substring(slash + 1).trim().toLongOrNull()
    }
}
