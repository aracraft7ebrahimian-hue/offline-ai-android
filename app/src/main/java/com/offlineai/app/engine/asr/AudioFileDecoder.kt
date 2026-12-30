package com.offlineai.app.engine.asr

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.offlineai.app.core.config.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder

class InvalidAudioFileException(messageFa: String, cause: Throwable? = null) :
    Exception(messageFa, cause)

data class AudioFileMetadata(
    val displayName: String,
    val sizeBytes: Long,
    val durationSeconds: Float
)

/**
 * Decodes Android-supported audio formats (MP3, M4A, AAC, WAV, OGG/Opus, FLAC, AMR, MP4 audio)
 * into streamed 16 kHz mono float32 PCM chunks with bounded memory usage.
 */
object AudioFileDecoder {

    private const val TARGET_SAMPLE_RATE = AppConfig.AUDIO_SAMPLE_RATE
    private const val DEQUEUE_TIMEOUT_US = 10_000L
    private const val OUTPUT_CHUNK_SIZE = 16_000 // ~1 second chunks at 16 kHz

    suspend fun inspectMetadata(context: Context, uri: Uri): AudioFileMetadata =
        withContext(Dispatchers.IO) {
            var displayName = "فایل صوتی"
            var sizeBytes = 0L

            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
            }

            var durationSec = 0f
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                val audioTrack = findAudioTrackIndex(extractor)
                if (audioTrack < 0) {
                    throw InvalidAudioFileException("این فایل شامل هیچ مسیر صوتی معتبری نیست.")
                }
                val format = extractor.getTrackFormat(audioTrack)
                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    durationSec = (format.getLong(MediaFormat.KEY_DURATION) / 1_000_000f).coerceAtLeast(0f)
                }
            } catch (e: InvalidAudioFileException) {
                throw e
            } catch (e: Exception) {
                throw InvalidAudioFileException(
                    "فایل انتخاب‌شده معتبر نیست یا فرمت آن پشتیبانی نمی‌شود.",
                    e
                )
            } finally {
                runCatching { extractor.release() }
            }

            if (durationSec <= 0f) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    durationSec = (ms / 1000f).coerceAtLeast(0f)
                } catch (_: Exception) {
                    // Leave durationSec as 0f if unavailable; decoder will compute actual length
                } finally {
                    runCatching { retriever.release() }
                }
            }

            AudioFileMetadata(
                displayName = displayName,
                sizeBytes = sizeBytes,
                durationSeconds = durationSec
            )
        }

    /**
     * Streams decoded 16 kHz mono float32 audio chunks to [onChunk].
     * Returns total decoded duration in seconds.
     */
    suspend fun decodeTo16kMonoStream(
        context: Context,
        uri: Uri,
        onChunk: suspend (samples: FloatArray, length: Int, totalSamplesSoFar: Long) -> Unit
    ): Float = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null

        try {
            try {
                extractor.setDataSource(context, uri, null)
            } catch (e: Exception) {
                throw InvalidAudioFileException("امکان خواندن این فایل صوتی وجود ندارد.", e)
            }

            val trackIndex = findAudioTrackIndex(extractor)
            if (trackIndex < 0) {
                throw InvalidAudioFileException("در فایل انتخاب‌شده صدای معتبری پیدا نشد.")
            }

            extractor.selectTrack(trackIndex)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw InvalidAudioFileException("فرمت صوتی این فایل قابل تشخیص نیست.")

            var srcSampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var srcChannels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            var pcmEncoding = if (inputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                inputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }

            codec = try {
                MediaCodec.createDecoderByType(mime).apply {
                    configure(inputFormat, null, null, 0)
                    start()
                }
            } catch (e: Exception) {
                throw InvalidAudioFileException(
                    "کدک صوتی این فایل ($mime) در این گوشی پشتیبانی نمی‌شود.",
                    e
                )
            }

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            val outAccum = FloatArray(OUTPUT_CHUNK_SIZE)
            var outCount = 0
            var totalOutSamples = 0L

            // Continuous-phase linear resampler state
            var resamplePhase = 0.0
            var hasPrevSample = false
            var prevSample = 0f

            while (!outputDone) {
                currentCoroutineContext().ensureActive()

                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(DEQUEUE_TIMEOUT_US)
                    if (inIndex >= 0) {
                        val inBuffer = codec.getInputBuffer(inIndex)
                        if (inBuffer != null) {
                            val sampleSize = extractor.readSampleData(inBuffer, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIndex,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(
                                    inIndex,
                                    0,
                                    sampleSize,
                                    extractor.sampleTime.coerceAtLeast(0L),
                                    0
                                )
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, DEQUEUE_TIMEOUT_US)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = newFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                    outIndex >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIndex)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)

                            val monoChunk = decodeToMonoFloats(outBuf, bufferInfo.size, srcChannels, pcmEncoding)
                            if (monoChunk.isNotEmpty()) {
                                val ratio = srcSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()

                                if (srcSampleRate == TARGET_SAMPLE_RATE) {
                                    for (s in monoChunk) {
                                        outAccum[outCount++] = s
                                        if (outCount == outAccum.size) {
                                            totalOutSamples += outCount
                                            onChunk(outAccum.copyOf(outCount), outCount, totalOutSamples)
                                            outCount = 0
                                        }
                                    }
                                } else {
                                    // Linear interpolation across chunk boundaries
                                    val combined = if (hasPrevSample) {
                                        FloatArray(monoChunk.size + 1).also { arr ->
                                            arr[0] = prevSample
                                            System.arraycopy(monoChunk, 0, arr, 1, monoChunk.size)
                                        }
                                    } else {
                                        monoChunk
                                    }

                                    val startOffset = if (hasPrevSample) 1.0 else 0.0
                                    var pos = startOffset + resamplePhase
                                    val limit = (combined.size - 1).toDouble()

                                    while (pos <= limit) {
                                        val idx = pos.toInt()
                                        val frac = (pos - idx).toFloat()
                                        val s0 = combined[idx]
                                        val s1 = if (idx + 1 < combined.size) combined[idx + 1] else s0
                                        outAccum[outCount++] = s0 + (s1 - s0) * frac
                                        if (outCount == outAccum.size) {
                                            totalOutSamples += outCount
                                            onChunk(outAccum.copyOf(outCount), outCount, totalOutSamples)
                                            outCount = 0
                                        }
                                        pos += ratio
                                    }

                                    resamplePhase = pos - combined.size.toDouble()
                                    prevSample = combined.last()
                                    hasPrevSample = true
                                }
                            }
                        }

                        codec.releaseOutputBuffer(outIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (outCount > 0) {
                totalOutSamples += outCount
                onChunk(outAccum.copyOf(outCount), outCount, totalOutSamples)
            }

            if (totalOutSamples == 0L) {
                throw InvalidAudioFileException("فایل صوتی خالی است یا هیچ صدای قابل پردازشی در آن وجود ندارد.")
            }

            totalOutSamples.toFloat() / TARGET_SAMPLE_RATE.toFloat()
        } catch (e: InvalidAudioFileException) {
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            throw InvalidAudioFileException(
                "خطا در خواندن فایل صوتی. ممکن است فایل خراب یا نامعتبر باشد.",
                e
            )
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return -1
    }

    private fun decodeToMonoFloats(
        buf: java.nio.ByteBuffer,
        sizeBytes: Int,
        channels: Int,
        pcmEncoding: Int
    ): FloatArray {
        return when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floatCount = sizeBytes / 4
                val frames = floatCount / channels
                val out = FloatArray(frames)
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until channels) {
                        sum += buf.float
                    }
                    out[f] = (sum / channels).coerceIn(-1f, 1f)
                }
                out
            }
            AudioFormat.ENCODING_PCM_8BIT -> {
                val frames = sizeBytes / channels
                val out = FloatArray(frames)
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until channels) {
                        val u = buf.get().toInt() and 0xFF
                        sum += (u - 128) / 128f
                    }
                    out[f] = (sum / channels).coerceIn(-1f, 1f)
                }
                out
            }
            else -> {
                // Default 16-bit signed PCM
                val shortCount = sizeBytes / 2
                val frames = shortCount / channels
                val out = FloatArray(frames)
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until channels) {
                        sum += buf.short / 32768f
                    }
                    out[f] = (sum / channels).coerceIn(-1f, 1f)
                }
                out
            }
        }
    }
}
