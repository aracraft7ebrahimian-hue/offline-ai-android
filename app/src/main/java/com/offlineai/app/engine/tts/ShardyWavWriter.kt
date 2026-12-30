package com.offlineai.app.engine.tts

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Mono 16-bit PCM WAV writer, exporter to Downloads/Shardy/, and FileProvider share helper.
 */
object ShardyWavWriter {

    fun floatToPcm16(samples: FloatArray): ShortArray {
        val out = ShortArray(samples.size)
        for (i in samples.indices) {
            val clamped = samples[i].coerceIn(-1f, 1f)
            out[i] = (clamped * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    fun writeWavFile(samples: ShortArray, sampleRate: Int, outFile: File) {
        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { fos ->
            BufferedOutputStream(fos, 32 * 1024).use { bos ->
                writeWavStream(samples, sampleRate, bos)
                bos.flush()
            }
        }
    }

    fun writeWavStream(samples: ShortArray, sampleRate: Int, out: OutputStream) {
        val dataBytes = samples.size * 2
        val header = buildWavHeader(dataBytes, sampleRate, channels = 1, bitsPerSample = 16)
        out.write(header)
        val chunk = ByteBuffer.allocate(minOf(maxOf(dataBytes, 2), 64 * 1024)).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            if (chunk.remaining() < 2) {
                out.write(chunk.array(), 0, chunk.position())
                chunk.clear()
            }
            chunk.putShort(s)
        }
        if (chunk.position() > 0) {
            out.write(chunk.array(), 0, chunk.position())
        }
    }

    fun buildWavHeader(
        pcmDataBytes: Int,
        sampleRate: Int,
        channels: Int = 1,
        bitsPerSample: Int = 16
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val buf = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + pcmDataBytes)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16) // PCM chunk size
        buf.putShort(1) // AudioFormat = PCM
        buf.putShort(channels.toShort())
        buf.putInt(sampleRate)
        buf.putInt(byteRate)
        buf.putShort(blockAlign.toShort())
        buf.putShort(bitsPerSample.toShort())
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(pcmDataBytes)
        return buf.array()
    }

    /**
     * Saves a WAV file into public `Downloads/Shardy/` on Android 10+ via MediaStore
     * (no storage permission required) or app-external Downloads on older Android.
     */
    fun saveToDownloads(context: Context, sourceWav: File, displayName: String): Result<String> = runCatching {
        val safeName = displayName.replace(Regex("""[^a-zA-Z0-9_\-]"""), "_").ifBlank { "shardy_voice" } + ".wav"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, "audio/wav")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Shardy")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("امکان ذخیره فایل صوتی وجود ندارد.")
            resolver.openOutputStream(uri)?.use { out ->
                sourceWav.inputStream().use { inp -> inp.copyTo(out) }
            } ?: throw IllegalStateException("امکان نوشتن فایل صوتی وجود ندارد.")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/Shardy/$safeName"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Shardy").apply { mkdirs() }
            val dest = File(dir, safeName)
            sourceWav.copyTo(dest, overwrite = true)
            dest.absolutePath
        }
    }

    fun buildShareIntent(context: Context, wavFile: File, title: String = "اشتراک‌گذاری صدای شاردی"): Intent {
        val exportDir = File(context.cacheDir, "tts_exports").apply { mkdirs() }
        val shareCopy = File(exportDir, wavFile.name)
        if (wavFile.canonicalPath != shareCopy.canonicalPath) {
            wavFile.copyTo(shareCopy, overwrite = true)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareCopy)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
