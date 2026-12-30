package com.offlineai.app

import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.format.JalaliCalendar
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.security.KeyValueStorage
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.security.TokenCipher
import com.offlineai.app.core.storage.ShardyThemeMode
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.engine.agent.AgentStepStatus
import com.offlineai.app.engine.agent.AgentStepTracker
import com.offlineai.app.engine.agent.OfflineAgentType
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.SrtGenerator
import com.offlineai.app.engine.asr.TranscriptSegment
import com.offlineai.app.engine.asr.WordTimestamp
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.engine.chat.QwenPromptFormatter
import com.offlineai.app.engine.search.SemanticSearchEngine
import com.offlineai.app.floating.ClipboardWriter
import com.offlineai.app.floating.FloatingClipboardHelper
import com.offlineai.app.floating.SilenceAutoStopTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CoreUtilitiesTest {

    // -------------------------------------------------------------------------
    // 1. RAM-based Context Selection (4 GB vs 6 GB+ phones)
    // -------------------------------------------------------------------------
    @Test
    fun ramContextSelectionConfigures4GbAnd6GbDevicesProperly() {
        val fourGbBytes = 4L * 1024L * 1024L * 1024L
        val twoGbAvail = 2000L * 1024L * 1024L
        val profile4Gb = LlamaEngine.selectMemoryProfile(
            totalRamBytes = fourGbBytes,
            availRamBytes = twoGbAvail,
            systemLowMemory = false
        )
        assertEquals(2048, profile4Gb.contextTokens)
        assertTrue(profile4Gb.lowMemoryMode)
        assertTrue(profile4Gb.isLowRamWarning)
        assertTrue(profile4Gb.hasEnoughRamToLoad)

        val sixGbBytes = (5.6 * 1024 * 1024 * 1024).toLong()
        val threeGbAvail = 3000L * 1024L * 1024L
        val profile6Gb = LlamaEngine.selectMemoryProfile(
            totalRamBytes = sixGbBytes,
            availRamBytes = threeGbAvail,
            systemLowMemory = false
        )
        assertEquals(4096, profile6Gb.contextTokens)
        assertFalse(profile6Gb.lowMemoryMode)
        assertFalse(profile6Gb.isLowRamWarning)
        assertTrue(profile6Gb.hasEnoughRamToLoad)

        // Low available RAM (< 850 MB) must block loading safely instead of crashing OOM
        val lowAvailBytes = 600L * 1024L * 1024L
        val blocked = LlamaEngine.selectMemoryProfile(
            totalRamBytes = fourGbBytes,
            availRamBytes = lowAvailBytes,
            systemLowMemory = false
        )
        assertFalse(blocked.hasEnoughRamToLoad)
    }

    // -------------------------------------------------------------------------
    // 2. History & Semantic Search Normalization, Similarity & Highlighting
    // -------------------------------------------------------------------------
    @Test
    fun semanticSearchNormalizesPersianAndComputesSimilarityAndSnippet() {
        val norm = SemanticSearchEngine.normalizePersian("  كِتابِ   مُهِمّ   يادداشت‌برداري  ")
        assertEquals("کتاب مهم یادداشت برداری", norm)

        // Identical unit vectors have dot product 1.0; orthogonal have 0.0
        val v1 = floatArrayOf(0.6f, 0.8f)
        val v2 = floatArrayOf(0.6f, 0.8f)
        val vOrth = floatArrayOf(-0.8f, 0.6f)
        assertEquals(1.0f, SemanticSearchEngine.cosineDot(v1, v2), 0.001f)
        assertEquals(0.0f, SemanticSearchEngine.cosineDot(v1, vOrth), 0.001f)

        val overlapExact = SemanticSearchEngine.lexicalOverlapScore("گزارش جلسه", "متن کامل گزارش جلسه امروز")
        val overlapNone = SemanticSearchEngine.lexicalOverlapScore("خرید میوه", "برنامه‌نویسی اندروید آفلاین")
        assertTrue(overlapExact > 0.9f)
        assertEquals(0f, overlapNone, 0.001f)

        val longDoc = "مقدمه طولانی درباره پروژه جدید و هماهنگی‌های تیم فنی در هفته اول کاری " +
            "که در آن قرار شد نسخه سوم شاردی با قابلیت جستجوی معنایی و ایجنت آفلاین آماده شود و سپس تست نهایی انجام بگیرد."
        val snippet = SemanticSearchEngine.extractSnippet(longDoc, listOf("جستجوی", "معنایی"), maxLen = 80)
        assertTrue(snippet.contains("جستجوی معنایی"))
        assertTrue(snippet.length <= 90)
    }

    // -------------------------------------------------------------------------
    // 3. SRT Subtitle Generation
    // -------------------------------------------------------------------------
    @Test
    fun srtGeneratorFormatsTimestampsAndSegmentsAccurately() {
        assertEquals("00:00:00,000", SrtGenerator.formatSrtTimestamp(0f))
        assertEquals("00:01:05,250", SrtGenerator.formatSrtTimestamp(65.25f))
        assertEquals("01:02:03,500", SrtGenerator.formatSrtTimestamp(3723.5f))

        val segments = listOf(
            TranscriptSegment("سلام به همه دوستان.", 0.0f, 2.4f, emptyList()),
            TranscriptSegment("   ", 2.5f, 3.0f, emptyList()), // blank skipped
            TranscriptSegment("این یک زیرنویس آفلاین فارسی است.", 3.1f, 3.2f, emptyList()) // min 0.4s floor
        )
        val srt = SrtGenerator.generateSrt(segments)
        assertTrue(srt.contains("1\n00:00:00,000 --> 00:00:02,400\nسلام به همه دوستان."))
        assertTrue(srt.contains("2\n00:00:03,100 --> 00:00:03,500\nاین یک زیرنویس آفلاین فارسی است."))
        assertFalse(srt.contains("\n3\n"))
    }

    // -------------------------------------------------------------------------
    // 4. Offline Agent Step Pipeline & Partial Save on Stop
    // -------------------------------------------------------------------------
    @Test
    fun agentStepTrackerTransitionsAndBuildsPartialReportOnStop() {
        var steps = AgentStepTracker.initialSteps(OfflineAgentType.NOTE_AGENT)
        assertEquals(4, steps.size)
        assertTrue(steps.all { it.status == AgentStepStatus.PENDING })

        steps = AgentStepTracker.markRunning(steps, 0)
        assertEquals(AgentStepStatus.RUNNING, steps[0].status)

        steps = AgentStepTracker.markDone(steps, 0, "متن کامل ضبط‌شده جلسه.")
        steps = AgentStepTracker.markRunning(steps, 1)
        steps = AgentStepTracker.markDone(steps, 1, "خلاصه: تحویل نسخه جدید تا جمعه.")

        // Stop during step 2 -> step 2 & step 3 become STOPPED while preserving partial output
        steps = AgentStepTracker.markStoppedFrom(steps, 2, partialOutput = "- بررسی گزارش")
        assertEquals(AgentStepStatus.DONE, steps[0].status)
        assertEquals(AgentStepStatus.DONE, steps[1].status)
        assertEquals(AgentStepStatus.STOPPED, steps[2].status)
        assertEquals(AgentStepStatus.STOPPED, steps[3].status)

        val report = AgentStepTracker.buildCombinedReport(OfflineAgentType.NOTE_AGENT, steps, wasStopped = true)
        assertTrue(report.contains("ایجنت یادداشت"))
        assertTrue(report.contains("نتیجه ناقص"))
        assertTrue(report.contains("متن کامل ضبط‌شده جلسه."))
        assertTrue(report.contains("- بررسی گزارش"))
    }

    // -------------------------------------------------------------------------
    // 5. Four Theme Selection & Fallback
    // -------------------------------------------------------------------------
    @Test
    fun themeSelectionResolvesAllFourModesAndFallsBackToNavyDark() {
        assertEquals(ShardyThemeMode.NAVY_DARK, ShardyThemeMode.fromId("navy_dark"))
        assertEquals(ShardyThemeMode.AMOLED_DARK, ShardyThemeMode.fromId("amoled_dark"))
        assertEquals(ShardyThemeMode.CLEAN_LIGHT, ShardyThemeMode.fromId("clean_light"))
        assertEquals(ShardyThemeMode.WARM_CREAM, ShardyThemeMode.fromId("warm_cream"))
        assertEquals(ShardyThemeMode.NAVY_DARK, ShardyThemeMode.fromId(null))
        assertEquals(ShardyThemeMode.NAVY_DARK, ShardyThemeMode.fromId("unknown_theme"))

        assertTrue(ShardyThemeMode.NAVY_DARK.isDark)
        assertTrue(ShardyThemeMode.AMOLED_DARK.isDark)
        assertFalse(ShardyThemeMode.CLEAN_LIGHT.isDark)
        assertFalse(ShardyThemeMode.WARM_CREAM.isDark)
    }

    // -------------------------------------------------------------------------
    // 6. Secure Token Store: Encrypt, Save, Read, Endpoint & Genuine Deletion
    // -------------------------------------------------------------------------
    @Test
    fun secureTokenStoreEncryptsSavesAndGenuinelyDeletesToken() {
        val backingMap = mutableMapOf<String, String>()
        val memoryStorage = object : KeyValueStorage {
            override fun getString(key: String): String? = backingMap[key]
            override fun putString(key: String, value: String) { backingMap[key] = value }
            override fun remove(key: String) { backingMap.remove(key) }
        }
        val fakeCipher = object : TokenCipher {
            override fun encrypt(plainText: String): String = "ENC:" + plainText.reversed()
            override fun decrypt(cipherText: String): String? =
                if (cipherText.startsWith("ENC:")) cipherText.removePrefix("ENC:").reversed() else null
        }

        val store = SecureTokenStore(memoryStorage, fakeCipher)
        assertFalse(store.hasToken())
        assertFalse(store.hasTokenFlow.value)
        assertNull(store.getToken())

        store.saveToken("  shardy_live_secret_123  ", "https://api.shardy.app/v1/")
        assertTrue(store.hasToken())
        assertTrue(store.hasTokenFlow.value)
        assertEquals("shardy_live_secret_123", store.getToken())
        assertEquals("https://api.shardy.app/v1", store.getEndpointUrl())
        // Verify raw token is NOT stored in plaintext
        assertTrue(backingMap.values.none { it.contains("shardy_live_secret_123") })

        // Genuine deletion
        store.clearToken()
        assertFalse(store.hasToken())
        assertFalse(store.hasTokenFlow.value)
        assertNull(store.getToken())
        assertTrue(backingMap.isEmpty())
        assertEquals(AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL, store.getEndpointUrl())
    }

    // -------------------------------------------------------------------------
    // 7. Floating Voice: Silence Auto-Stop & Clipboard Auto-Copy
    // -------------------------------------------------------------------------
    @Test
    fun silenceAutoStopTrackerStopsOnlyAfterSpeechFollowedByConfiguredSilence() {
        val tracker = SilenceAutoStopTracker(
            silenceThresholdMs = 3_000L,
            rmsSpeechThreshold = 0.035f,
            initialNoSpeechTimeoutMs = 15_000L
        )
        tracker.reset(nowMs = 1_000L)

        // Quiet before speaking -> should NOT stop at 4s
        assertFalse(tracker.onSample(nowMs = 4_000L, audioRms = 0.01f, currentText = ""))
        assertFalse(tracker.hasSpeech())

        // Speech starts at 5s
        assertFalse(tracker.onSample(nowMs = 5_000L, audioRms = 0.12f, currentText = "سلام"))
        assertTrue(tracker.hasSpeech())

        // 2.5s of silence -> still waiting
        assertFalse(tracker.onSample(nowMs = 7_500L, audioRms = 0.01f, currentText = "سلام"))

        // 3.0s of silence -> triggers auto-stop!
        assertTrue(tracker.onSample(nowMs = 8_000L, audioRms = 0.01f, currentText = "سلام"))
    }

    @Test
    fun floatingClipboardHelperCopiesAndReturnsPersianConfirmation() {
        var lastCopied: String? = null
        val writer = object : ClipboardWriter {
            override fun copyText(label: String, text: String): Boolean {
                lastCopied = text
                return true
            }
        }

        val ok = FloatingClipboardHelper.finalizeText("  سلام   دنیا  ", autoCopyEnabled = true, writer = writer)
        assertTrue(ok.copied)
        assertEquals("سلام دنیا", ok.sanitizedText)
        assertEquals("سلام دنیا", lastCopied)
        assertEquals("کپی شد، بچسبان و بفرست", ok.userMessageFa)

        val noCopy = FloatingClipboardHelper.finalizeText("فقط ذخیره", autoCopyEnabled = false, writer = writer)
        assertFalse(noCopy.copied)
        assertEquals("فقط ذخیره", noCopy.sanitizedText)
        assertEquals("متن در تاریخچه ذخیره شد", noCopy.userMessageFa)

        val empty = FloatingClipboardHelper.finalizeText("   ", autoCopyEnabled = true, writer = writer)
        assertFalse(empty.copied)
        assertEquals("صدایی تشخیص داده نشد", empty.userMessageFa)
    }

    // -------------------------------------------------------------------------
    // 8. Persian Formatting, Jalali Calendar, ASR & Prompt Formatting
    // -------------------------------------------------------------------------
    @Test
    fun persianDigitsSizesSpeedAndJalaliCalendarWorkCorrectly() {
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianFormat.digitsOnly("1234567890"))
        assertEquals("۳۴٫۲ مگابایت", PersianFormat.bytes(35_815_690L))
        assertEquals("۱٫۱۹ گیگابایت", PersianFormat.bytes(1_280_835_840L))
        assertEquals("۲٫۵ مگابایت/ثانیه", PersianFormat.speed((2.5 * 1024 * 1024).toLong()))
        assertEquals("۰۱:۰۵", PersianFormat.durationSeconds(65f))
        assertEquals("۷۵٪", PersianFormat.percent(0.75f))

        val nowruz = JalaliCalendar.fromGregorian(2026, 3, 21)
        assertEquals(JalaliCalendar.JalaliDate(1405, 1, 1), nowruz)

        val cal1 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 30, 9, 0, 0) }
        val cal2 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 30, 22, 15, 0) }
        val cal3 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 31, 8, 0, 0) }
        assertTrue(JalaliCalendar.isSameLocalDay(cal1.timeInMillis, cal2.timeInMillis))
        assertFalse(JalaliCalendar.isSameLocalDay(cal1.timeInMillis, cal3.timeInMillis))
    }

    @Test
    fun wordsToTextAndPromptFormatterBehaveCorrectly() {
        val words = listOf(
            WordTimestamp("سلام،", 0.0f, 0.4f, join = false),
            WordTimestamp("خوبی؟", 0.45f, 0.9f, join = false),
            WordTimestamp("\n", 0.9f, 0.9f, join = true),
            WordTimestamp("ممنون.", 1.0f, 1.4f, join = false)
        )
        assertEquals("سلام، خوبی؟\nممنون.", AsrJsonCodec.wordsToText(words))

        val history = listOf(
            ChatMessageEntity(id = 1, sessionId = 1, role = "user", content = "سلام، خوبی؟")
        )
        val prompt = QwenPromptFormatter.buildPrompt(history, continuationPrefix = "سلام! ")
        assertTrue(prompt.startsWith("<|im_start|>system\n"))
        assertTrue(prompt.contains("<|im_start|>user\nسلام، خوبی؟<|im_end|>\n"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\nسلام! "))
    }
}
