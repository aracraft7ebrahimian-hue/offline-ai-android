package com.offlineai.app.engine.asr

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.offlineai.app.core.config.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/**
 * Captures 16 kHz mono PCM microphone audio as normalized [-1, 1] floats and emits live RMS
 * amplitude for waveform visualization.
 */
class AudioRecorder {

    companion object {
        private const val SAMPLE_RATE = AppConfig.AUDIO_SAMPLE_RATE
        private const val CHUNK_SAMPLES = 1600 // 100 ms per chunk at 16 kHz
    }

    @SuppressLint("MissingPermission")
    suspend fun recordLoop(
        isPaused: () -> Boolean,
        onAmplitude: (Float) -> Unit,
        onAudioChunk: suspend (samples: FloatArray, length: Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf == AudioRecord.ERROR || minBuf == AudioRecord.ERROR_BAD_VALUE) {
            throw IllegalStateException("میکروفون دستگاه با نرخ ۱۶ کیلوهرتز سازگار نیست.")
        }

        val bufferSizeBytes = maxOf(minBuf * 2, CHUNK_SAMPLES * 4)
        val recorder = createAudioRecord(bufferSizeBytes)
            ?: throw IllegalStateException("امکان دسترسی به میکروفون وجود ندارد.")

        val shortBuffer = ShortArray(CHUNK_SAMPLES)
        val floatBuffer = FloatArray(CHUNK_SAMPLES)

        try {
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw IllegalStateException("شروع ضبط صدا ناموفق بود. ممکن است برنامه دیگری از میکروفون استفاده کند.")
            }

            while (true) {
                currentCoroutineContext().ensureActive()
                val read = recorder.read(shortBuffer, 0, shortBuffer.size)
                if (read < 0) {
                    throw IllegalStateException("خطا در خواندن صدا از میکروفون.")
                }
                if (read == 0) continue

                if (isPaused()) {
                    onAmplitude(0f)
                    continue
                }

                var sumSquares = 0.0
                for (i in 0 until read) {
                    val sample = shortBuffer[i] / 32768f
                    floatBuffer[i] = sample
                    sumSquares += sample * sample
                }
                val rms = sqrt(sumSquares / read).toFloat()
                // Boost perceived mic sensitivity softly for smooth visual bars
                val visualLevel = (rms * 4.5f).coerceIn(0.03f, 1f)
                onAmplitude(visualLevel)

                onAudioChunk(floatBuffer.copyOf(read), read)
            }
        } finally {
            runCatching {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            }
            runCatching { recorder.release() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferSizeBytes: Int): AudioRecord? {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            val rec = runCatching {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes
                )
            }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                return rec
            }
            rec?.release()
        }
        return null
    }
}
