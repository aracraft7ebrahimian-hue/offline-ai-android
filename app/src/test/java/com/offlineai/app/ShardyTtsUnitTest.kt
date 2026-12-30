package com.offlineai.app

import androidx.test.core.app.ApplicationProvider
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.engine.tts.PersianTtsNormalizer
import com.offlineai.app.engine.tts.PiperVoiceConfig
import com.offlineai.app.engine.tts.ShardyTtsHistoryRepository
import com.offlineai.app.engine.tts.ShardyWavWriter
import com.offlineai.app.model.ModelArtifact
import com.offlineai.app.model.ResumableDownloader
import com.offlineai.app.model.computeFileSha256
import com.offlineai.app.model.modules.PersianTtsModelModule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Comprehensive unit tests for «صدای شاردی» (offline neural TTS integration):
 * - Short, long streaming, empty, mixed Persian+English text normalization
 * - Persian numbers, decimals, negatives, percentages, Jalali/Gregorian dates, times, units
 * - Markdown stripping so chat replies read naturally
 * - Real fa_IR-mana-medium.onnx.json parsing + NFD interleaved phoneme IDs
 * - WAV mono 16-bit PCM header & float clamping
 * - Local TTS history persistence, single delete & clear all
 * - Resumable HTTP 206 download after mid-stream disconnect + SHA-256 integrity validation
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShardyTtsUnitTest {

    @Test
    fun shortAndEmptyTextsHandledCleanly() {
        assertTrue(PersianTtsNormalizer.splitIntoSentences("").isEmpty())
        assertTrue(PersianTtsNormalizer.splitIntoSentences("   \n\t  ").isEmpty())

        val short = PersianTtsNormalizer.splitIntoSentences("سلام، حال شما چطور است؟")
        assertEquals(1, short.size)
        assertTrue(short[0].contains("سلام"))
        assertTrue(short[0].endsWith("?"))
    }

    @Test
    fun longTextChunksIntoStreamingSentences() {
        val paragraph = buildString {
            repeat(6) { idx ->
                append("این جمله شماره ${idx + 1} برای بررسی پخش جمله‌به‌جمله صدای شاردی است. ")
            }
        }
        val chunks = PersianTtsNormalizer.splitIntoSentences(paragraph, maxChunkChars = 140)
        assertTrue("Long text must split into multiple streaming chunks", chunks.size >= 4)
        assertTrue("First chunk must be concise for low startup latency", chunks.first().length <= 140)
    }

    @Test
    fun numbersDatesTimesPercentagesAndUnitsNormalizedToPersianWords() {
        val sample = "جلسه در ۱۴۰۵/۱۰/۰۹ ساعت ۱۴:۳۰ با پیشرفت ۷۵٪ و حجم 60MB و دمای -5 و عدد ۳٫۱۴ برگزار می‌شود."
        val norm = PersianTtsNormalizer.normalizeForSpeech(sample)

        assertTrue("Jalali date expected in: $norm", norm.contains("نهم دی هزار و چهارصد و پنج"))
        assertTrue("Time expected in: $norm", norm.contains("چهارده و سی دقیقه"))
        assertTrue("Percent expected in: $norm", norm.contains("هفتاد و پنج درصد"))
        assertTrue("Unit expected in: $norm", norm.contains("شصت مگابایت"))
        assertTrue("Negative integer expected in: $norm", norm.contains("منفی پنج"))
        assertTrue("Decimal expected in: $norm", norm.contains("سه ممیز چهارده"))
    }

    @Test
    fun mixedPersianAndEnglishSegmentedProperlyWithoutGarbling() {
        val norm = PersianTtsNormalizer.normalizeForSpeech("اپ Shardy روی Android با API آفلاین کار می‌کند.")
        val runs = PersianTtsNormalizer.segmentByLanguage(norm)

        assertTrue("Must detect en-us runs", runs.any { it.voice == "en-us" && it.text.contains("Shardy") })
        assertTrue("Must detect Android as en-us", runs.any { it.voice == "en-us" && it.text.contains("Android") })
        assertTrue("Must detect API as en-us", runs.any { it.voice == "en-us" && it.text.contains("API") })
        assertTrue("Must keep Persian runs as fa", runs.any { it.voice == "fa" && it.text.contains("آفلاین") })
        assertFalse("Must never contain inline (en)/(fa) switch markers", norm.contains("(en)") || norm.contains("(fa)"))
    }

    @Test
    fun markdownAndUrlsStrippedFromChatMessages() {
        val md = "**پاسخ:** به [سایت](https://example.com) بروید و https://foo.bar/test را باز کنید `code()`."
        val norm = PersianTtsNormalizer.normalizeForSpeech(md)
        assertFalse(norm.contains("**"))
        assertFalse(norm.contains("https://"))
        assertTrue(norm.contains("سایت"))
        assertTrue(norm.contains("لینک وب"))
    }

    @Test
    fun realManaPiperConfigParsesAndEncodesInterleavedIds() {
        val json = javaClass.classLoader!!.getResourceAsStream("fa_IR-mana-medium.onnx.json")!!
            .bufferedReader(Charsets.UTF_8).readText()
        val cfg = PiperVoiceConfig.parseJsonString(json)

        assertEquals(22_050, cfg.sampleRate)
        assertTrue(cfg.phonemeIdMap.containsKey("^"))
        assertTrue(cfg.phonemeIdMap.containsKey("$"))
        assertTrue(cfg.phonemeIdMap.containsKey("_"))

        val ids = cfg.encodeIpaToIds("salˈɑm ˈændɹɔɪd")
        assertEquals(1L, ids.first()) // BOS '^'
        assertEquals(0L, ids[1])      // pad '_'
        assertEquals(2L, ids.last())  // EOS '$'
        assertTrue(ids.size > 20)
    }

    @Test
    fun wavWriterProducesValidMonoPcm16HeaderAndClampsSamples() {
        val clamped = ShardyWavWriter.floatToPcm16(floatArrayOf(-2.5f, -0.5f, 0f, 0.5f, 3.0f))
        assertEquals((-32767).toShort(), clamped[0])
        assertEquals(Short.MAX_VALUE, clamped[4])

        val baos = ByteArrayOutputStream()
        ShardyWavWriter.writeWavStream(clamped, 22_050, baos)
        val bytes = baos.toByteArray()
        assertEquals(44 + clamped.size * 2, bytes.size)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        val sr = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
        assertEquals(22_050, sr)
    }

    @Test
    fun ttsHistorySupportsAddDeleteAndClearAll() {
        val ctx = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val repo = ShardyTtsHistoryRepository(ctx)
        repo.clearAll()

        val fakeWav = repo.newWavFile()
        ShardyWavWriter.writeWavFile(ShortArray(2205), 22_050, fakeWav)
        val e1 = repo.addEntry("سلام اول", 0.1f, fakeWav)
        val e2 = repo.addEntry("سلام دوم", 0.2f, null)
        assertEquals(2, repo.entries.value.size)
        assertEquals(e2.id, repo.entries.value.first().id)

        repo.deleteEntry(e1.id)
        assertEquals(1, repo.entries.value.size)
        assertFalse("Deleted history WAV should be cleaned up", fakeWav.exists())

        repo.clearAll()
        assertTrue(repo.entries.value.isEmpty())
    }

    @Test
    fun modelMetadataHasNoThirdPartyNamesInUiLabels() {
        val forbidden = listOf("piper", "mana", "onnx", "espeak", "huggingface", "fa_ir-mana")
        val uiText = "${PersianTtsModelModule.nameFa} ${PersianTtsModelModule.subtitleFa} ${PersianTtsModelModule.descriptionFa}".lowercase()
        forbidden.forEach { term ->
            assertFalse("UI text must not contain '$term'", uiText.contains(term))
        }
        assertEquals("صدای شاردی", PersianTtsModelModule.nameFa)
        assertEquals(AppConfig.TTS_FA_ONNX_BYTES, PersianTtsModelModule.artifacts[0].expectedCompressedBytes)
    }

    @Test
    fun resumableDownloaderResumesAfterDisconnectAndVerifiesSha256(): Unit = runBlocking {
        val payload = ByteArray(12_288) { idx -> (idx * 31 + 7).toByte() }
        val sha256 = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        val partialSplit = 4_096

        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val requestCount = java.util.concurrent.atomic.AtomicInteger(0)
        val serverThread = thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                runCatching {
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.US_ASCII))
                        var rangeHeader: String? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.lowercase().startsWith("range:")) {
                                rangeHeader = line.substringAfter(':').trim()
                            }
                        }
                        requestCount.incrementAndGet()
                        val out = sock.getOutputStream()
                        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                            val start = rangeHeader.removePrefix("bytes=").substringBefore('-').toInt()
                            val slice = payload.copyOfRange(start, payload.size)
                            val hdr = "HTTP/1.1 206 Partial Content\r\n" +
                                "Content-Type: application/octet-stream\r\n" +
                                "Content-Range: bytes $start-${payload.size - 1}/${payload.size}\r\n" +
                                "Content-Length: ${slice.size}\r\n" +
                                "Connection: close\r\n\r\n"
                            out.write(hdr.toByteArray(Charsets.US_ASCII))
                            out.write(slice)
                        } else {
                            val hdr = "HTTP/1.1 200 OK\r\n" +
                                "Content-Length: ${payload.size}\r\n" +
                                "Connection: close\r\n\r\n"
                            out.write(hdr.toByteArray(Charsets.US_ASCII))
                            out.write(payload, 0, partialSplit)
                        }
                        out.flush()
                    }
                }
            }
        }
        try {
            val port = server.localPort
            val tmpDir = File(System.getProperty("java.io.tmpdir"), "shardy_resume_${System.nanoTime()}").apply { mkdirs() }
            val artifact = ModelArtifact(
                id = "test_voice",
                downloadUrl = "http://127.0.0.1:$port/voice.onnx",
                finalFileName = "voice.onnx",
                expectedCompressedBytes = payload.size.toLong(),
                expectedUncompressedBytes = payload.size.toLong(),
                isGzipped = false,
                expectedSha256 = sha256
            )
            // Seed partial file (as after network drop)
            artifact.resolvePartFile(tmpDir).writeBytes(payload.copyOfRange(0, partialSplit))

            val dl = ResumableDownloader()
            val out = dl.downloadAndPrepare(artifact, tmpDir, { _, _, _ -> }, {})
            assertEquals(payload.size.toLong(), out.length())
            assertEquals(sha256, computeFileSha256(out))
            assertEquals("Must resume via HTTP 206 instead of restarting", 1, requestCount.get())

            // Verify corrupted file fails integrity check
            val badRoot = File(tmpDir, "badRoot").apply { mkdirs() }
            val badModDir = PersianTtsModelModule.moduleDir(badRoot).apply { mkdirs() }
            val corrupted = ByteArray(AppConfig.TTS_FA_ONNX_BYTES.toInt().coerceAtMost(2048)) { 0x42 }
            File(badModDir, "fa_IR-mana-medium.onnx").writeBytes(corrupted)
            File(badModDir, "fa_IR-mana-medium.onnx.json").writeText("{\"corrupt\":true}")
            assertFalse("Corrupted SHA-256 must fail verifyIntegrity", PersianTtsModelModule.verifyIntegrity(badRoot))

            tmpDir.deleteRecursively()
        } finally {
            server.close()
            serverThread.join(1000L)
        }
    }

    @Test
    fun downloaderRejectsBadSha256AndCleansTempFile(): Unit = runBlocking {
        val payload = ByteArray(4096) { 0x55 }
        val server = ServerSocket(0, 2, InetAddress.getByName("127.0.0.1"))
        val t = thread(isDaemon = true) {
            runCatching {
                server.accept().use { sock ->
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.US_ASCII))
                    while (true) {
                        val ln = reader.readLine() ?: break
                        if (ln.isEmpty()) break
                    }
                    val out = sock.getOutputStream()
                    out.write("HTTP/1.1 200 OK\r\nContent-Length: ${payload.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    out.write(payload)
                    out.flush()
                }
            }
        }
        try {
            val tmpDir = File(System.getProperty("java.io.tmpdir"), "shardy_badsha_${System.nanoTime()}").apply { mkdirs() }
            val badArtifact = ModelArtifact(
                id = "bad_sha",
                downloadUrl = "http://127.0.0.1:${server.localPort}/voice.onnx",
                finalFileName = "voice.onnx",
                expectedCompressedBytes = payload.size.toLong(),
                expectedUncompressedBytes = payload.size.toLong(),
                isGzipped = false,
                expectedSha256 = "0000000000000000000000000000000000000000000000000000000000000000"
            )
            var threw = false
            try {
                ResumableDownloader().downloadAndPrepare(badArtifact, tmpDir, { _, _, _ -> }, {})
            } catch (_: Exception) {
                threw = true
            }
            assertTrue("Downloader must reject mismatched SHA-256", threw)
            assertFalse("Final file must not exist after bad SHA-256", badArtifact.resolveFinalFile(tmpDir).exists())
            assertFalse("Part file must be removed after bad SHA-256", badArtifact.resolvePartFile(tmpDir).exists())
            tmpDir.deleteRecursively()
        } finally {
            server.close()
            t.join(1000L)
        }
    }
}
