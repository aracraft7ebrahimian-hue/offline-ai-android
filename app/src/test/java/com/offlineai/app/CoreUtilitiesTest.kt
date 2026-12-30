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
import com.offlineai.app.engine.skin.MinecraftSkinGenerator
import com.offlineai.app.floating.ClipboardWriter
import com.offlineai.app.floating.DirectTextInserter
import com.offlineai.app.floating.DirectTextInsertionHelper
import com.offlineai.app.floating.FloatingClipboardHelper
import com.offlineai.app.floating.FloatingDeliveryMode
import com.offlineai.app.floating.SilenceAutoStopTracker
import com.offlineai.app.floating.SmartCleanupOptions
import com.offlineai.app.floating.SmartSpeechCleaner
import com.offlineai.app.floating.TargetAppTone
import com.offlineai.app.floating.VoiceEditCommandType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CoreUtilitiesTest {

    // 1. RAM-based Context Selection (4 GB vs 6 GB+ phones)
    @Test
    fun ramContextSelectionConfigures4GbAnd6GbDevicesProperly() {
        val fourGbBytes = 4L * 1024L * 1024L * 1024L
        val twoGbAvail = 2000L * 1024L * 1024L
        val profile4Gb = LlamaEngine.selectMemoryProfile(fourGbBytes, twoGbAvail, false)
        assertEquals(2048, profile4Gb.contextTokens)
        assertTrue(profile4Gb.lowMemoryMode)
        assertTrue(profile4Gb.isLowRamWarning)
        assertTrue(profile4Gb.hasEnoughRamToLoad)

        val sixGbBytes = (5.6 * 1024 * 1024 * 1024).toLong()
        val threeGbAvail = 3000L * 1024L * 1024L
        val profile6Gb = LlamaEngine.selectMemoryProfile(sixGbBytes, threeGbAvail, false)
        assertEquals(4096, profile6Gb.contextTokens)
        assertFalse(profile6Gb.lowMemoryMode)
        assertFalse(profile6Gb.isLowRamWarning)
        assertTrue(profile6Gb.hasEnoughRamToLoad)

        val lowAvailBytes = 600L * 1024L * 1024L
        val blocked = LlamaEngine.selectMemoryProfile(fourGbBytes, lowAvailBytes, false)
        assertFalse(blocked.hasEnoughRamToLoad)
    }

    // 2. History & Semantic Search Normalization, Similarity & Highlighting
    @Test
    fun semanticSearchNormalizesPersianAndComputesSimilarityAndSnippet() {
        val norm = SemanticSearchEngine.normalizePersian("  كِتابِ   مُهِمّ   يادداشت‌برداري  ")
        assertEquals("کتاب مهم یادداشت برداری", norm)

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

    // 3. SRT Subtitle Generation
    @Test
    fun srtGeneratorFormatsTimestampsAndSegmentsAccurately() {
        assertEquals("00:00:00,000", SrtGenerator.formatSrtTimestamp(0f))
        assertEquals("00:01:05,250", SrtGenerator.formatSrtTimestamp(65.25f))
        assertEquals("01:02:03,500", SrtGenerator.formatSrtTimestamp(3723.5f))

        val segments = listOf(
            TranscriptSegment("سلام به همه دوستان.", 0.0f, 2.4f, emptyList()),
            TranscriptSegment("   ", 2.5f, 3.0f, emptyList()),
            TranscriptSegment("این یک زیرنویس آفلاین فارسی است.", 3.1f, 3.2f, emptyList())
        )
        val srt = SrtGenerator.generateSrt(segments)
        assertTrue(srt.contains("1\n00:00:00,000 --> 00:00:02,400\nسلام به همه دوستان."))
        assertTrue(srt.contains("2\n00:00:03,100 --> 00:00:03,500\nاین یک زیرنویس آفلاین فارسی است."))
        assertFalse(srt.contains("\n3\n"))
    }

    // 4. Offline Agent Step Pipeline & Partial Save on Stop
    @Test
    fun agentStepTrackerTransitionsAndBuildsPartialReportOnStop() {
        var steps = AgentStepTracker.initialSteps(OfflineAgentType.NOTE_AGENT)
        assertEquals(4, steps.size)
        steps = AgentStepTracker.markRunning(steps, 0)
        assertEquals(AgentStepStatus.RUNNING, steps[0].status)
        steps = AgentStepTracker.markDone(steps, 0, "متن کامل ضبط‌شده جلسه.")
        steps = AgentStepTracker.markDone(steps, 1, "خلاصه: تحویل نسخه جدید تا جمعه.")
        steps = AgentStepTracker.markStoppedFrom(steps, 2, partialOutput = "- بررسی گزارش")
        assertEquals(AgentStepStatus.STOPPED, steps[2].status)
        assertEquals(AgentStepStatus.STOPPED, steps[3].status)

        val report = AgentStepTracker.buildCombinedReport(OfflineAgentType.NOTE_AGENT, steps, wasStopped = true)
        assertTrue(report.contains("ایجنت یادداشت"))
        assertTrue(report.contains("نتیجه ناقص"))
        assertTrue(report.contains("- بررسی گزارش"))
    }

    // 5. Four Theme Modes (2 Dark + 2 Light) & Fallback
    @Test
    fun themeSelectionResolvesAllFourModesAndFallsBackToNavyDark() {
        assertEquals(ShardyThemeMode.NAVY_DARK, ShardyThemeMode.fromId("navy_dark"))
        assertEquals(ShardyThemeMode.AMOLED_DARK, ShardyThemeMode.fromId("amoled_dark"))
        assertEquals(ShardyThemeMode.CLEAN_LIGHT, ShardyThemeMode.fromId("clean_light"))
        assertEquals(ShardyThemeMode.WARM_CREAM, ShardyThemeMode.fromId("warm_cream"))
        assertEquals(ShardyThemeMode.NAVY_DARK, ShardyThemeMode.fromId(null))
        assertTrue(ShardyThemeMode.NAVY_DARK.isDark)
        assertTrue(ShardyThemeMode.AMOLED_DARK.isDark)
        assertFalse(ShardyThemeMode.CLEAN_LIGHT.isDark)
        assertFalse(ShardyThemeMode.WARM_CREAM.isDark)
    }

    // 6. Secure Token Store: Built-in Hidden Fallback + User Token Priority + Genuine Deletion
    @Test
    fun secureTokenStorePrioritizesUserTokenAndRestoresBuiltInFallbackOnDelete() {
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
        // Before user enters any token, personal token is null, but built-in hidden key is ready!
        assertFalse(store.hasToken())
        assertNull(store.getToken())
        val fallbackKey = store.getEffectiveOnlineToken()
        assertTrue(fallbackKey.length > 20)

        // User enters personal token -> strictly overrides built-in key & encrypted at rest
        store.saveToken("  user_personal_token_999  ", "https://custom.shardy.app/v1/")
        assertTrue(store.hasToken())
        assertTrue(store.isUsingPersonalToken())
        assertEquals("user_personal_token_999", store.getToken())
        assertEquals("user_personal_token_999", store.getEffectiveOnlineToken())
        assertEquals("https://custom.shardy.app/v1", store.getEndpointUrl())
        assertTrue(backingMap.values.none { it.contains("user_personal_token_999") })

        // Deleting personal token genuinely wipes storage and restores built-in fallback
        store.clearToken()
        assertFalse(store.hasToken())
        assertNull(store.getToken())
        assertTrue(backingMap.isEmpty())
        assertEquals(fallbackKey, store.getEffectiveOnlineToken())
        assertEquals(AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL, store.getEndpointUrl())
    }

    // 7. Floating Voice: Direct Text Insertion at Cursor + Clipboard Fallback + Optional Silence Stop
    @Test
    fun directTextInsertionMergesAtCursorAndFallsBackToClipboardWhenNoInputFocused() {
        // Cursor in middle of existing Persian text
        val merged = DirectTextInsertionHelper.mergeTextAtCursor(
            existingText = "سلام عزیز",
            selectionStart = 4,
            selectionEnd = 4,
            textToInsert = "دوست"
        )
        assertEquals("سلام دوست عزیز", merged.mergedText)
        assertEquals(9, merged.newCursorPosition)

        var copiedText: String? = null
        val writer = object : ClipboardWriter {
            override fun copyText(label: String, text: String): Boolean {
                copiedText = text
                return true
            }
        }

        // Case A: Direct Insert succeeds
        var insertedText: String? = null
        val okInserter = object : DirectTextInserter {
            override fun insertAtCursor(text: String): Boolean {
                insertedText = text
                return true
            }
        }
        val directRes = FloatingClipboardHelper.finalizeText(
            rawText = "  متن مستقیم  ",
            autoCopyEnabled = true,
            writer = writer,
            deliveryMode = FloatingDeliveryMode.DIRECT_INSERT,
            directInserter = okInserter
        )
        assertTrue(directRes.insertedDirectly)
        assertFalse(directRes.copied)
        assertEquals("متن مستقیم", insertedText)
        assertEquals("متن مستقیم درج شد", directRes.userMessageFa)

        // Case B: No editable field focused -> automatic fallback to clipboard!
        val failingInserter = object : DirectTextInserter {
            override fun insertAtCursor(text: String): Boolean = false
        }
        val fallbackRes = FloatingClipboardHelper.finalizeText(
            rawText = "متن جایگزین",
            autoCopyEnabled = true,
            writer = writer,
            deliveryMode = FloatingDeliveryMode.DIRECT_INSERT,
            directInserter = failingInserter
        )
        assertFalse(fallbackRes.insertedDirectly)
        assertTrue(fallbackRes.copied)
        assertEquals("متن جایگزین", copiedText)
        assertEquals("کپی شد، بچسبان و بفرست", fallbackRes.userMessageFa)
    }

    @Test
    fun silenceAutoStopTrackerStopsAfterSpeechAndConfiguredSilence() {
        val tracker = SilenceAutoStopTracker(silenceThresholdMs = 3_000L, rmsSpeechThreshold = 0.035f)
        tracker.reset(nowMs = 1_000L)
        assertFalse(tracker.onSample(4_000L, 0.01f, ""))
        assertFalse(tracker.onSample(5_000L, 0.12f, "سلام"))
        assertFalse(tracker.onSample(7_500L, 0.01f, "سلام"))
        assertTrue(tracker.onSample(8_000L, 0.01f, "سلام"))
    }

    // 8. Minecraft 64x64 Skin Generator (Persian & English prompts)
    @Test
    fun minecraftSkinGeneratorProducesValid64x64PixelsFromPersianAndEnglishPrompts() {
        val knight = MinecraftSkinGenerator.generatePixels("شوالیه سایبرپانک با زره سرمه‌ای، تاج طلایی و چشم فیروزه‌ای")
        assertEquals(64, knight.width)
        assertEquals(64, knight.height)
        assertEquals(64 * 64, knight.argb.size)
        assertTrue(knight.blueprint.hasHelmet)
        assertTrue(knight.blueprint.hasCrown)
        assertTrue(knight.blueprint.hasVisor)
        // Verify front head face pixel is opaque
        val faceCenterAlpha = (knight.argb[12 * 64 + 12] ushr 24) and 0xFF
        assertEquals(255, faceCenterAlpha)

        val ninja = MinecraftSkinGenerator.generatePixels("black ninja with red mask")
        assertTrue(ninja.blueprint.hasMask)
        assertNotEquals(knight.blueprint.primaryOutfit, ninja.blueprint.primaryOutfit)
    }

    // 9. Persian Formatting, Jalali Calendar, ASR & Prompt Formatting
    @Test
    fun persianDigitsSizesSpeedAndJalaliCalendarWorkCorrectly() {
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianFormat.digitsOnly("1234567890"))
        assertEquals("۳۴٫۲ مگابایت", PersianFormat.bytes(35_815_690L))
        assertEquals("۲٫۵ مگابایت/ثانیه", PersianFormat.speed((2.5 * 1024 * 1024).toLong()))
        assertEquals(JalaliCalendar.JalaliDate(1405, 1, 1), JalaliCalendar.fromGregorian(2026, 3, 21))

        val cal1 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 30, 9, 0, 0) }
        val cal2 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 30, 22, 15, 0) }
        assertTrue(JalaliCalendar.isSameLocalDay(cal1.timeInMillis, cal2.timeInMillis))

        val words = listOf(WordTimestamp("سلام،", 0f, 0.4f), WordTimestamp("خوبی؟", 0.45f, 0.9f))
        assertEquals("سلام، خوبی؟", AsrJsonCodec.wordsToText(words))

        val prompt = QwenPromptFormatter.buildPrompt(
            listOf(ChatMessageEntity(id = 1, sessionId = 1, role = "user", content = "سلام")),
            continuationPrefix = "سلام! "
        )
        assertTrue(prompt.endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\nسلام! "))
    }

    // 10. Smart Speech Cleaner: Fillers, Self-Correction, Lists, Dictionary, Shortcuts, Tone, Voice Edit Commands
    @Test
    fun smartSpeechCleanerRemovesFillersRepetitionsAndHandlesSelfCorrection() {
        val cleaned = SmartSpeechCleaner.clean("اِم من من یعنی می‌خواستم بگم سلام چطور هستی")
        assertFalse(cleaned.contains("اِم"))
        assertFalse(cleaned.contains("من من"))
        assertFalse(cleaned.contains("یعنی"))
        assertTrue(cleaned.endsWith(".") || cleaned.endsWith("؟"))

        // Mid-sentence self-correction: "سه‌شنبه بفرست، نه چهارشنبه" -> "چهارشنبه بفرست."
        val corrected = SmartSpeechCleaner.clean("سه‌شنبه بفرست، نه چهارشنبه")
        assertEquals("چهارشنبه بفرست.", corrected)
    }

    @Test
    fun smartSpeechCleanerFormatsSpokenListsIntoNumberedPersianList() {
        val listText = SmartSpeechCleaner.clean("اول خرید نان دوم تماس با مشتری سوم ارسال گزارش")
        assertTrue(listText.contains("۱. خرید نان"))
        assertTrue(listText.contains("۲. تماس با مشتری"))
        assertTrue(listText.contains("۳. ارسال گزارش"))
    }

    @Test
    fun smartSpeechCleanerAppliesPersonalDictionaryLearningAndVoiceShortcuts() {
        // Auto-learning from user edit
        val learned = SmartSpeechCleaner.learnCorrectionsFromEdit(
            originalText = "سلام آقا ابراهیم فایل شار دی آماده شد",
            editedText = "سلام آقا ابراهیمیان فایل شاردی آماده شد"
        )
        assertTrue(learned.contains("ابراهیم" to "ابراهیمیان"))

        val withDict = SmartSpeechCleaner.clean(
            rawText = "فایل ابراهیم آماده است",
            options = SmartCleanupOptions(personalDictionary = mapOf("ابراهیم" to "ابراهیمیان"))
        )
        assertTrue(withDict.contains("ابراهیمیان"))

        val expanded = SmartSpeechCleaner.clean(
            rawText = "آدرس من",
            options = SmartCleanupOptions(
                voiceShortcuts = mapOf("آدرس من" to "تهران، خیابان ولیعصر، پلاک ۱۲")
            )
        )
        assertEquals("تهران، خیابان ولیعصر، پلاک ۱۲", expanded)
    }

    @Test
    fun smartSpeechCleanerAdaptsToneByTargetAppAndParsesVoiceEditCommands() {
        assertEquals(TargetAppTone.FORMAL_EMAIL, SmartSpeechCleaner.classifyAppTone("com.google.android.gm"))
        assertEquals(TargetAppTone.CASUAL_MESSENGER, SmartSpeechCleaner.classifyAppTone("org.telegram.messenger"))
        assertEquals(TargetAppTone.NEUTRAL, SmartSpeechCleaner.classifyAppTone("com.android.chrome"))

        val emailFormal = SmartSpeechCleaner.clean(
            rawText = "سلام می‌خوام فایل رو بفرست ممنون",
            options = SmartCleanupOptions(
                adaptToneToTargetApp = true,
                targetPackageName = "com.google.android.gm"
            )
        )
        assertTrue(emailFormal.contains("با سلام و احترام"))
        assertTrue(emailFormal.contains("می‌خواهم"))
        assertTrue(emailFormal.contains("ارسال فرمایید"))

        // Voice edit commands on last delivered text
        assertEquals(VoiceEditCommandType.SHORTEN, SmartSpeechCleaner.detectVoiceEditCommand("کوتاه کن"))
        assertEquals(VoiceEditCommandType.MAKE_FORMAL, SmartSpeechCleaner.detectVoiceEditCommand("رسمی‌اش کن"))
        assertEquals(VoiceEditCommandType.TRANSLATE_ENGLISH, SmartSpeechCleaner.detectVoiceEditCommand("به انگلیسی ترجمه کن"))

        val shortened = SmartSpeechCleaner.applyOfflineVoiceEdit(
            "گزارش کامل امروز آماده شده است. لطفاً تا عصر آن را بررسی کنید و خبر دهید.",
            VoiceEditCommandType.SHORTEN
        )
        assertEquals("گزارش کامل امروز آماده شده است.", shortened)
    }
}
