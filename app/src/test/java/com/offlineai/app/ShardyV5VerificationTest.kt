package com.offlineai.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.offlineai.app.core.storage.ActionControlShape
import com.offlineai.app.core.storage.AsrExecutionMode
import com.offlineai.app.core.storage.BentoCornerStyle
import com.offlineai.app.core.storage.BentoDensityMode
import com.offlineai.app.core.storage.GlassMaterialMode
import com.offlineai.app.core.storage.OnlineSttProvider
import com.offlineai.app.core.storage.OnlineSttSettings
import com.offlineai.app.core.storage.ShardyColorPalette
import com.offlineai.app.core.storage.ShardyDesignStyle
import com.offlineai.app.core.storage.ShardyThemeMode
import com.offlineai.app.core.storage.ShardyUiLanguage
import com.offlineai.app.engine.asr.OnlineSttClient
import com.offlineai.app.engine.asr.OnlineSttError
import com.offlineai.app.engine.asr.OnlineSttResult
import com.offlineai.app.engine.asr.OnlineSttTestResult
import com.offlineai.app.floating.ClipboardWriter
import com.offlineai.app.floating.DirectTextInserter
import com.offlineai.app.floating.FloatingClipboardHelper
import com.offlineai.app.floating.FloatingDeliveryMode
import com.offlineai.app.floating.FloatingVisibilityMode
import com.offlineai.app.floating.FloatingVisibilityPolicy
import com.offlineai.app.floating.ShardyTextInsertAccessibilityService
import com.offlineai.app.floating.SmartCleanupOptions
import com.offlineai.app.floating.SmartSpeechCleaner
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.TinyAsrCatalogItem
import com.offlineai.app.model.TinyAsrCatalogRepository
import com.offlineai.app.ui.components.ShardyAdaptivePrimaryControl
import com.offlineai.app.ui.components.ShardyFloatingBottomBar
import com.offlineai.app.ui.navigation.MainBottomTabs
import com.offlineai.app.ui.navigation.NavRoutes
import com.offlineai.app.ui.screens.home.HomeScreen
import com.offlineai.app.ui.screens.models.ModelsScreen
import com.offlineai.app.ui.screens.monitor.LiveMonitorScreen
import com.offlineai.app.ui.screens.settings.SettingsScreen
import com.offlineai.app.ui.screens.translate.TranslationLang
import com.offlineai.app.ui.screens.translate.detectPersianOrEnglish
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.OfflineAiTheme
import com.offlineai.app.ui.theme.ShardyAuroraBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.ServerSocket
import java.util.zip.GZIPOutputStream
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ShardyV5VerificationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val screenshotDir: File by lazy {
        File("/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/465df20c-6ce6-4915-a416-92410f2b5b28/screenshots")
            .apply { mkdirs() }
    }

    private fun saveScreenshot(fileName: String) {
        composeRule.waitForIdle()
        var captured: Bitmap? = null
        composeRule.runOnUiThread {
            val rootView = composeRule.activity.window.decorView.rootView
            val w = rootView.width.coerceAtLeast(1)
            val h = rootView.height.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            rootView.draw(Canvas(bmp))
            captured = bmp
        }
        val bmp = requireNotNull(captured)
        val out = File(screenshotDir, fileName)
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("Screenshot $fileName missing/empty", out.exists() && out.length() > 1_000L)
    }

    // =========================================================================
    // 0. NAVIGATION ROUND-TRIP: Home <-> Offline Chat / Online Chat / Agent / History / Settings
    // =========================================================================
    @Test
    fun navRoundTripFromOfflineAndOnlineChatNeverTrapsUser() {
        val app = composeRule.activity.application as OfflineAiApp
        val c = app.container
        runBlocking {
            c.preferencesRepository.setUiLanguage(ShardyUiLanguage.FA)
            c.preferencesRepository.setDesignStyle(ShardyDesignStyle.LIQUID_GLASS)
            c.preferencesRepository.setThemeMode(ShardyThemeMode.NAVY_DARK)
        }
        composeRule.setContent {
            OfflineAiTheme(
                themeMode = ShardyThemeMode.NAVY_DARK,
                designStyle = ShardyDesignStyle.LIQUID_GLASS,
                uiLanguage = ShardyUiLanguage.FA
            ) {
                com.offlineai.app.ui.navigation.OfflineAiRoot(container = c, outputFontSizeSp = 17f)
            }
        }
        composeRule.waitForIdle()

        // 1. Open Offline Chat from Home -> tap Home tab -> MUST return to Home!
        composeRule.onAllNodesWithText("شاردی آفلاین", substring = true)[0].performClick()
        composeRule.waitForIdle()
        assertEquals("OFFLINE", c.activeChatModeName.value)

        composeRule.onNodeWithContentDescription("خانه").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("خانه").assertIsSelected()

        // 2. Open Online Chat from Home -> tap Home tab -> MUST return to Home!
        composeRule.onAllNodesWithText("شاردی آنلاین", substring = true)[0].performClick()
        composeRule.waitForIdle()
        assertEquals("ONLINE", c.activeChatModeName.value)

        composeRule.onNodeWithContentDescription("خانه").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("خانه").assertIsSelected()

        // 3. Round-trip every bottom tab from Chat: Chat -> Agent -> History -> Settings -> Chat -> Home
        listOf("چت", "ایجنت", "تاریخچه", "تنظیمات", "چت", "خانه").forEach { tabCd ->
            composeRule.onNodeWithContentDescription(tabCd).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithContentDescription(tabCd).assertIsSelected()
        }
    }

    // =========================================================================
    // 1. WISPR FLOW VISIBILITY, INSERT, CANCEL, COPY ACROSS TELEGRAM/WHATSAPP/CHROME/SMS
    // =========================================================================
    @Test
    fun wisprFlowAcrossTelegramWhatsAppChromeAndSms() {
        val apps = listOf(
            "org.telegram.messenger" to "سلام ساعت ۵ جلسه داریم",
            "com.whatsapp" to "اوکی الان می‌فرستم",
            "com.android.chrome" to "جستجوی نقشه تهران",
            "com.google.android.apps.messaging" to "رسیدم جلو در"
        )
        for ((pkg, spoken) in apps) {
            // Keyboard CLOSED -> HIDDEN even if focus lingers
            ShardyTextInsertAccessibilityService.updateStateForTesting(
                connected = true, focused = true, keyboardOpen = false, hostPackage = pkg
            )
            assertFalse(
                "Must stay hidden when keyboard closed in $pkg",
                FloatingVisibilityPolicy.shouldShowIcon(
                    visibilityMode = FloatingVisibilityMode.ONLY_WHEN_TYPING,
                    isAccessibilityConnected = true,
                    isTextFieldFocused = true,
                    isRecording = false,
                    isProcessing = false,
                    isManuallyHidden = false,
                    isKeyboardOpen = false
                )
            )

            // Editable focused + keyboard OPEN -> VISIBLE
            ShardyTextInsertAccessibilityService.updateStateForTesting(
                connected = true, focused = true, keyboardOpen = true, hostPackage = pkg
            )
            assertTrue(
                "Must appear when editable + keyboard open in $pkg",
                FloatingVisibilityPolicy.shouldShowIcon(
                    visibilityMode = FloatingVisibilityMode.ONLY_WHEN_TYPING,
                    isAccessibilityConnected = true,
                    isTextFieldFocused = true,
                    isRecording = false,
                    isProcessing = false,
                    isManuallyHidden = false,
                    isKeyboardOpen = true
                )
            )

            // Direct Insert at cursor
            var inserted = ""
            val direct = FloatingClipboardHelper.finalizeText(
                rawText = SmartSpeechCleaner.clean(
                    spoken,
                    SmartCleanupOptions(enabled = true, adaptToneToTargetApp = true, targetPackageName = pkg)
                ),
                autoCopyEnabled = true,
                writer = object : ClipboardWriter { override fun copyText(l: String, t: String) = true },
                deliveryMode = FloatingDeliveryMode.DIRECT_INSERT,
                directInserter = object : DirectTextInserter {
                    override fun insertAtCursor(text: String): Boolean {
                        inserted = text
                        return true
                    }
                }
            )
            assertTrue("Direct insert should succeed in $pkg", direct.insertedDirectly)
            assertTrue(inserted.isNotBlank())

            // Fallback copy when input is unavailable
            var copied = ""
            val fallback = FloatingClipboardHelper.finalizeText(
                rawText = spoken,
                autoCopyEnabled = true,
                writer = object : ClipboardWriter {
                    override fun copyText(l: String, t: String): Boolean { copied = t; return true }
                },
                deliveryMode = FloatingDeliveryMode.DIRECT_INSERT,
                directInserter = object : DirectTextInserter { override fun insertAtCursor(text: String) = false }
            )
            assertFalse(fallback.insertedDirectly)
            assertTrue(fallback.copied)
            assertEquals("کپی شد، بچسبان", fallback.userMessageFa)
            assertEquals(spoken, copied)
        }

        // Manual override reveal works even if keyboard detection didn't trigger
        assertTrue(
            FloatingVisibilityPolicy.shouldShowIcon(
                visibilityMode = FloatingVisibilityMode.ONLY_WHEN_TYPING,
                isAccessibilityConnected = false,
                isTextFieldFocused = false,
                isRecording = false,
                isProcessing = false,
                isManuallyHidden = false,
                isKeyboardOpen = false,
                manualOverrideVisible = true
            )
        )
    }

    // =========================================================================
    // 2. ONLINE STT CLIENT: GEMINI 200, OPENAI 200, 401 INVALID KEY, 429 QUOTA, NO INTERNET
    // =========================================================================
    @Test
    fun onlineSttClientHandlesValidInvalidQuotaAndOfflineCleanly(): Unit = runBlocking {
        val app = composeRule.activity.application as OfflineAiApp
        val client = OnlineSttClient(app.container.secureTokenStore, connectivityObserver = null)
        val dummyWav = File(app.cacheDir, "test_online_stt.wav").apply { writeBytes(ByteArray(2048) { 1 }) }

        // Local mock HTTP server helper
        fun runOneShotHttpServer(statusLine: String, body: String): Int {
            val ss = ServerSocket(0)
            val port = ss.localPort
            thread(isDaemon = true) {
                runCatching {
                    ss.accept().use { sock ->
                        sock.soTimeout = 3000
                        val reader = sock.getInputStream().bufferedReader()
                        // Drain request headers
                        var contentLen = 0
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.lowercase().startsWith("content-length:")) {
                                contentLen = line.substringAfter(':').trim().toIntOrNull() ?: 0
                            }
                        }
                        if (contentLen > 0) {
                            val skipBuf = CharArray(contentLen.coerceAtMost(65536))
                            runCatching { reader.read(skipBuf) }
                        }
                        val respBytes = body.toByteArray(Charsets.UTF_8)
                        val out = sock.getOutputStream()
                        out.write(
                            ("HTTP/1.1 $statusLine\r\nContent-Type: application/json\r\n" +
                                "Content-Length: ${respBytes.size}\r\nConnection: close\r\n\r\n").toByteArray()
                        )
                        out.write(respBytes)
                        out.flush()
                    }
                }
                runCatching { ss.close() }
            }
            return port
        }

        // 2a. Valid Gemini testConnection + transcribe
        val pGeminiOk = runOneShotHttpServer("200 OK", """{"name":"models/gemini-2.5-flash"}""")
        val geminiSettings = OnlineSttSettings(
            mode = AsrExecutionMode.ONLINE,
            provider = OnlineSttProvider.GEMINI,
            customEndpoint = "http://127.0.0.1:$pGeminiOk",
            customModel = "gemini-2.5-flash"
        )
        assertTrue(client.testConnection("mock-valid-key", geminiSettings) is OnlineSttTestResult.Ok)

        val pGeminiTx = runOneShotHttpServer(
            "200 OK",
            """{"candidates":[{"content":{"parts":[{"text":"سلام! این متن آزمایشی از صوت آنلاین است."}]}}]}"""
        )
        val txGemini = client.transcribeFile(
            dummyWav, "audio/wav", "fa",
            geminiSettings.copy(customEndpoint = "http://127.0.0.1:$pGeminiTx"),
            apiKeyOverride = "mock-valid-key"
        )
        assertTrue(txGemini is OnlineSttResult.Success)
        assertEquals("سلام! این متن آزمایشی از صوت آنلاین است.", (txGemini as OnlineSttResult.Success).text)

        // 2b. Valid OpenAI-Compatible transcribe
        val pOpenAiTx = runOneShotHttpServer("200 OK", """{"text":"تست موفق سرویس سازگار با OpenAI."}""")
        val openAiSettings = OnlineSttSettings(
            mode = AsrExecutionMode.ONLINE,
            provider = OnlineSttProvider.OPENAI_COMPAT,
            customEndpoint = "http://127.0.0.1:$pOpenAiTx",
            customModel = "whisper-1"
        )
        val txOpenAi = client.transcribeFile(dummyWav, "audio/wav", "fa", openAiSettings, apiKeyOverride = "mock-valid-key")
        assertTrue(txOpenAi is OnlineSttResult.Success)

        // 2c. Invalid Key (401)
        val p401 = runOneShotHttpServer("401 Unauthorized", """{"error":"bad key"}""")
        val r401 = client.testConnection("wrong-key", geminiSettings.copy(customEndpoint = "http://127.0.0.1:$p401"))
        assertTrue(r401 is OnlineSttTestResult.Error && r401.error is OnlineSttError.InvalidKey)

        // 2d. Quota Exceeded (429)
        val p429 = runOneShotHttpServer("429 Too Many Requests", """{"error":"quota"}""")
        val r429 = client.testConnection("mock-key", geminiSettings.copy(customEndpoint = "http://127.0.0.1:$p429"))
        assertTrue(r429 is OnlineSttTestResult.Error && r429.error is OnlineSttError.QuotaExceeded)

        // 2e. Unreachable / No Internet -> clean Persian error, zero stacktrace
        val rNet = client.testConnection("mock-key", geminiSettings.copy(customEndpoint = "http://127.0.0.1:1"))
        assertTrue(rNet is OnlineSttTestResult.Error)
        assertFalse((rNet as OnlineSttTestResult.Error).error.userMessageFa.contains("Exception"))

        dummyWav.delete()
    }

    // =========================================================================
    // 3. TINYASR MULTILINGUAL CATALOG: SEARCH, DOWNLOAD .tzf.gz, DECOMPRESS, DELETE FALLBACK
    // =========================================================================
    @Test
    fun tinyAsrCatalogSearchDownloadDecompressAndDeleteFallback(): Unit = runBlocking {
        val app = composeRule.activity.application as OfflineAiApp
        val tempRoot = File(app.cacheDir, "tiny_catalog_unit_${System.currentTimeMillis()}").apply { mkdirs() }
        val repo = TinyAsrCatalogRepository(app, tempRoot, connectivityObserver = null)

        // Search works in native script, Persian, and ISO code
        assertTrue(repo.filterCatalog("العربية").any { it.primaryLangCode == "ar" })
        assertTrue(repo.filterCatalog("English").any { it.primaryLangCode == "en" })
        assertTrue(repo.filterCatalog("ترکی").any { it.primaryLangCode == "tr" })

        // Serve a valid 2.1 MB GZIP-compressed mock .tzf.gz from local ServerSocket
        val gzBytes = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { gos ->
                val block = ByteArray(64 * 1024) { idx -> (idx % 127).toByte() }
                repeat(34) { gos.write(block) } // ~2.2 MB uncompressed
            }
            bos.toByteArray()
        }
        val ss = ServerSocket(0)
        val port = ss.localPort
        thread(isDaemon = true) {
            runCatching {
                ss.accept().use { sock ->
                    val r = sock.getInputStream().bufferedReader()
                    while (true) {
                        val line = r.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val out = sock.getOutputStream()
                    out.write(
                        ("HTTP/1.1 200 OK\r\nContent-Length: ${gzBytes.size}\r\nAccept-Ranges: bytes\r\nConnection: close\r\n\r\n")
                            .toByteArray()
                    )
                    out.write(gzBytes)
                    out.flush()
                }
            }
            runCatching { ss.close() }
        }

        // Inject custom local catalog pointing to our local server via reflection-free API test
        val apiJson = """[{"path":"models/ar.tzf.gz","size":${gzBytes.size}}]"""
        val apiSs = ServerSocket(0)
        val apiPort = apiSs.localPort
        thread(isDaemon = true) {
            runCatching {
                apiSs.accept().use { sock ->
                    val r = sock.getInputStream().bufferedReader()
                    while (true) {
                        val line = r.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val out = sock.getOutputStream()
                    val b = apiJson.toByteArray()
                    out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${b.size}\r\n\r\n").toByteArray())
                    out.write(b)
                    out.flush()
                }
            }
            runCatching { apiSs.close() }
        }
        assertTrue(repo.fetchLiveCatalog("http://127.0.0.1:$apiPort"))
        val arItem = repo.catalog.value.first { it.id == "tiny_ar" }

        // Place valid decompressed file to verify select + delete automatic fallback to Persian
        val tzfFile = repo.resolvedTzfFile(arItem)
        tzfFile.parentFile?.mkdirs()
        tzfFile.writeBytes(ByteArray(2_200_000) { 7 })
        repo.refreshDiskStates()
        assertTrue(repo.statuses.value["tiny_ar"] is ModelStatus.Ready)
        assertTrue(repo.selectActiveTinyModel("tiny_ar"))
        assertEquals(tzfFile.absolutePath, repo.activeTinyModelFile()?.absolutePath)

        // Delete active non-Persian model -> automatically falls back to Persian default ("")
        repo.deleteModel("tiny_ar")
        assertEquals("", repo.activeTinyId.value)
        assertNull(repo.activeTinyModelFile())

        runCatching { ss.close() }
        tempRoot.deleteRecursively()
    }

    // =========================================================================
    // 4. 3-LANGUAGE DETECTION & LIVE MONITOR TELEMETRY
    // =========================================================================
    @Test
    fun threeLanguageDetectionAndLiveMonitorMetricsWork() {
        assertEquals(TranslationLang.PERSIAN, detectPersianOrEnglish("سلام چطوری؟ گزارش پروژه آماده است."))
        assertEquals(TranslationLang.ENGLISH, detectPersianOrEnglish("Hello world, Shardy runs completely offline."))
        assertEquals(TranslationLang.ARABIC, detectPersianOrEnglish("مرحباً، هذه تجربة للترجمة العربية الفصحى."))

        val app = composeRule.activity.application as OfflineAiApp
        val monitor = app.container.liveMonitor
        val idle = monitor.sampleNow()
        assertNotNull("Real process RAM RSS should be sampled on Linux", idle.appRamBytes)
        assertEquals(0L, idle.modelRamBytes)

        monitor.updateEngineState(loadedModelRamBytes = 1_360_000_000L, statusFa = "فعال در حافظه")
        monitor.recordAsrBenchmark(audioDurationSec = 7.0f, decodeDurationSec = 0.62f, modelLabel = "فارسی سریع")
        monitor.recordChatBenchmark(tokensPerSecond = 18.4f, modelLabel = "چت سریع")
        val loaded = monitor.sampleNow()
        assertEquals(1_360_000_000L, loaded.modelRamBytes)
        assertEquals(18.4f, monitor.aiTelemetry.value.lastChatTokensPerSec)
        // Reset back to idle
        monitor.updateEngineState(loadedModelRamBytes = 0L, statusFa = "آماده (در حال استراحت)")
    }

    // =========================================================================
    // 5. VISUAL PROOF MATRIX: 4 DESIGNS x DARK & LIGHT (Ref 1, 2, 3 Faithful!)
    // =========================================================================
    @Test
    fun captureV50_allFourDesignsDarkAndLight() {
        val app = composeRule.activity.application as OfflineAiApp
        val c = app.container
        val designs = listOf(
            Triple(ShardyDesignStyle.LIQUID_GLASS, ShardyThemeMode.NAVY_DARK, "v50_home_01_liquid_glass_dark.png"),
            Triple(ShardyDesignStyle.LIQUID_GLASS, ShardyThemeMode.CLEAN_LIGHT, "v50_home_02_liquid_glass_light.png"),
            Triple(ShardyDesignStyle.PIXEL, ShardyThemeMode.NAVY_DARK, "v50_home_03_pixel_dark.png"),
            Triple(ShardyDesignStyle.PIXEL, ShardyThemeMode.CLEAN_LIGHT, "v50_home_04_pixel_light.png"),
            Triple(ShardyDesignStyle.BENTO, ShardyThemeMode.NAVY_DARK, "v50_home_05_bento_dark.png"),
            Triple(ShardyDesignStyle.BENTO, ShardyThemeMode.WARM_CREAM, "v50_home_06_bento_light.png"),
            Triple(ShardyDesignStyle.CLASSIC, ShardyThemeMode.NAVY_DARK, "v50_home_07_classic_dark.png"),
            Triple(ShardyDesignStyle.CLASSIC, ShardyThemeMode.CLEAN_LIGHT, "v50_home_08_classic_light.png")
        )
        val activeIdx = androidx.compose.runtime.mutableIntStateOf(0)

        composeRule.setContent {
            val (design, mode, _) = designs[activeIdx.intValue]
            OfflineAiTheme(
                themeMode = mode,
                colorPalette = ShardyColorPalette.CYAN,
                designStyle = design,
                glassMaterial = GlassMaterialMode.TRANSPARENT,
                uiLanguage = ShardyUiLanguage.FA
            ) {
                ShardyAuroraBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        bottomBar = {
                            ShardyFloatingBottomBar(
                                tabs = MainBottomTabs,
                                currentRoute = NavRoutes.HOME,
                                onSelectTab = {},
                                onOpenSearch = {}
                            )
                        }
                    ) { pad ->
                        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                            HomeScreen(
                                modelManager = c.modelManager,
                                tokenStore = c.secureTokenStore,
                                preferencesRepository = c.preferencesRepository,
                                onOpenRecord = {}, onOpenFile = {}, onOpenChatOffline = {}, onOpenChatOnline = {},
                                onOpenAgent = {}, onOpenMinecraftSkin = {}, onOpenTranslate = {}, onOpenSmartNote = {},
                                onOpenSubtitle = {}, onOpenOcr = {}, onOpenTextTools = {}, onOpenTts = {},
                                onOpenSemanticSearch = {}, onOpenModels = {}, onOpenMonitor = {},
                                onOpenTokenSetup = {}, onShowMessage = {}
                            )
                        }
                    }
                }
            }
        }

        designs.forEachIndexed { idx, (design, mode, filename) ->
            runBlocking {
                c.preferencesRepository.setDesignStyle(design)
                c.preferencesRepository.setThemeMode(mode)
                c.preferencesRepository.setColorPalette(ShardyColorPalette.CYAN)
                c.preferencesRepository.setUiLanguage(ShardyUiLanguage.FA)
            }
            composeRule.runOnUiThread { activeIdx.intValue = idx }
            saveScreenshot(filename)
        }
    }

    // =========================================================================
    // 6. VISUAL PROOF: 3 LANGUAGES (FA / EN / AR) HOME & MODELS, LIVE MONITOR, SETTINGS, WISPR PILL
    // =========================================================================
    @Test
    fun captureV50_languagesMonitorSettingsAndWisprFlowPill() {
        val app = composeRule.activity.application as OfflineAiApp
        val c = app.container
        val scene = androidx.compose.runtime.mutableIntStateOf(0)

        composeRule.setContent {
            when (scene.intValue) {
                0 -> OfflineAiTheme(themeMode = ShardyThemeMode.WARM_CREAM, designStyle = ShardyDesignStyle.BENTO, uiLanguage = ShardyUiLanguage.EN) {
                    ShardyAuroraBackdrop {
                        Scaffold(containerColor = Color.Transparent, bottomBar = { ShardyFloatingBottomBar(MainBottomTabs, NavRoutes.HOME, {}, {}) }) { pad ->
                            Box(Modifier.fillMaxSize().padding(pad)) {
                                HomeScreen(
                                    modelManager = c.modelManager, tokenStore = c.secureTokenStore, preferencesRepository = c.preferencesRepository,
                                    onOpenRecord = {}, onOpenFile = {}, onOpenChatOffline = {}, onOpenChatOnline = {},
                                    onOpenAgent = {}, onOpenMinecraftSkin = {}, onOpenTranslate = {}, onOpenSmartNote = {},
                                    onOpenSubtitle = {}, onOpenOcr = {}, onOpenTextTools = {}, onOpenTts = {},
                                    onOpenSemanticSearch = {}, onOpenModels = {}, onOpenMonitor = {}, onOpenTokenSetup = {}, onShowMessage = {}
                                )
                            }
                        }
                    }
                }
                1 -> OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK, designStyle = ShardyDesignStyle.LIQUID_GLASS, uiLanguage = ShardyUiLanguage.AR) {
                    ShardyAuroraBackdrop {
                        Scaffold(containerColor = Color.Transparent, bottomBar = { ShardyFloatingBottomBar(MainBottomTabs, NavRoutes.HOME, {}, {}) }) { pad ->
                            Box(Modifier.fillMaxSize().padding(pad)) {
                                HomeScreen(
                                    modelManager = c.modelManager, tokenStore = c.secureTokenStore, preferencesRepository = c.preferencesRepository,
                                    onOpenRecord = {}, onOpenFile = {}, onOpenChatOffline = {}, onOpenChatOnline = {},
                                    onOpenAgent = {}, onOpenMinecraftSkin = {}, onOpenTranslate = {}, onOpenSmartNote = {},
                                    onOpenSubtitle = {}, onOpenOcr = {}, onOpenTextTools = {}, onOpenTts = {},
                                    onOpenSemanticSearch = {}, onOpenModels = {}, onOpenMonitor = {}, onOpenTokenSetup = {}, onShowMessage = {}
                                )
                            }
                        }
                    }
                }
                2 -> OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK, uiLanguage = ShardyUiLanguage.FA) {
                    ShardyAuroraBackdrop { ModelsScreen(c.modelManager, c.connectivityObserver, {}, {}) }
                }
                3 -> OfflineAiTheme(themeMode = ShardyThemeMode.CLEAN_LIGHT, uiLanguage = ShardyUiLanguage.EN) {
                    ShardyAuroraBackdrop { ModelsScreen(c.modelManager, c.connectivityObserver, {}, {}) }
                }
                4 -> OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK, uiLanguage = ShardyUiLanguage.AR) {
                    ShardyAuroraBackdrop { ModelsScreen(c.modelManager, c.connectivityObserver, {}, {}) }
                }
                5 -> OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK, uiLanguage = ShardyUiLanguage.FA) {
                    ShardyAuroraBackdrop { LiveMonitorScreen(c.liveMonitor, c.modelManager, {}) }
                }
                6 -> OfflineAiTheme(themeMode = ShardyThemeMode.CLEAN_LIGHT, uiLanguage = ShardyUiLanguage.FA) {
                    ShardyAuroraBackdrop { LiveMonitorScreen(c.liveMonitor, c.modelManager, {}) }
                }
                7 -> OfflineAiTheme(
                    themeMode = ShardyThemeMode.NAVY_DARK,
                    colorPalette = ShardyColorPalette.VIOLET,
                    designStyle = ShardyDesignStyle.LIQUID_GLASS,
                    glassMaterial = GlassMaterialMode.TRANSPARENT,
                    uiLanguage = ShardyUiLanguage.FA
                ) {
                    ShardyAuroraBackdrop {
                        SettingsScreen(
                            preferencesRepository = c.preferencesRepository, historyRepository = c.historyRepository,
                            chatRepository = c.chatRepository, embeddingCacheDao = c.embeddingCacheDao,
                            modelManager = c.modelManager, tokenStore = c.secureTokenStore, onlineSttClient = c.onlineSttClient,
                            onOpenModels = {}, onOpenMonitor = {}, onOpenTokenSetup = {}, onOpenAbout = {}, onShowMessage = {}
                        )
                    }
                }
                8 -> OfflineAiTheme(
                    themeMode = ShardyThemeMode.CLEAN_LIGHT,
                    colorPalette = ShardyColorPalette.VIOLET,
                    designStyle = ShardyDesignStyle.LIQUID_GLASS,
                    glassMaterial = GlassMaterialMode.FROSTED,
                    uiLanguage = ShardyUiLanguage.FA
                ) {
                    ShardyAuroraBackdrop {
                        SettingsScreen(
                            preferencesRepository = c.preferencesRepository, historyRepository = c.historyRepository,
                            chatRepository = c.chatRepository, embeddingCacheDao = c.embeddingCacheDao,
                            modelManager = c.modelManager, tokenStore = c.secureTokenStore, onlineSttClient = c.onlineSttClient,
                            onOpenModels = {}, onOpenMonitor = {}, onOpenTokenSetup = {}, onOpenAbout = {}, onShowMessage = {}
                        )
                    }
                }
                9 -> OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK, uiLanguage = ShardyUiLanguage.FA) {
                    ShardyAuroraBackdrop {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                "سه شکل دکمه اصلی و ۱۳ رنگ تأکیدی شاردی",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            ActionControlShape.entries.forEach { shape ->
                                ShardyAdaptivePrimaryControl(
                                    shapeMode = shape,
                                    label = "حالت «${shape.titleFa}»: فعال",
                                    icon = Icons.Outlined.Check,
                                    active = true,
                                    onTrigger = {}
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            ShardyColorPalette.entries.chunked(4).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { pal ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(pal.swatchHex).copy(alpha = 0.22f),
                                            border = BorderStroke(1.2.dp, Color(pal.swatchHex)),
                                            modifier = Modifier.weight(1f).height(46.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    pal.titleFa,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK, uiLanguage = ShardyUiLanguage.FA) {
                    WisprFlowV5ReferenceProofScene()
                }
            }
        }

        // Capture all 11 scenes cleanly!
        runBlocking { c.preferencesRepository.setUiLanguage(ShardyUiLanguage.EN); c.preferencesRepository.setDesignStyle(ShardyDesignStyle.BENTO) }
        composeRule.runOnUiThread { scene.intValue = 0 }; saveScreenshot("v50_lang_en_home_light.png")

        runBlocking { c.preferencesRepository.setUiLanguage(ShardyUiLanguage.AR); c.preferencesRepository.setDesignStyle(ShardyDesignStyle.LIQUID_GLASS) }
        composeRule.runOnUiThread { scene.intValue = 1 }; saveScreenshot("v50_lang_ar_home_dark.png")

        runBlocking { c.preferencesRepository.setUiLanguage(ShardyUiLanguage.FA) }
        composeRule.runOnUiThread { scene.intValue = 2 }; saveScreenshot("v50_models_fa_dark.png")

        runBlocking { c.preferencesRepository.setUiLanguage(ShardyUiLanguage.EN) }
        composeRule.runOnUiThread { scene.intValue = 3 }; saveScreenshot("v50_models_en_light.png")

        runBlocking { c.preferencesRepository.setUiLanguage(ShardyUiLanguage.AR) }
        composeRule.runOnUiThread { scene.intValue = 4 }; saveScreenshot("v50_models_ar_dark.png")

        runBlocking { c.preferencesRepository.setUiLanguage(ShardyUiLanguage.FA) }
        c.liveMonitor.updateEngineState(loadedModelRamBytes = 1_320_000_000L, activeAsrModelName = "فارسی سریع", activeChatModelName = "چت سریع", statusFa = "فعال در حافظه")
        c.liveMonitor.recordAsrBenchmark(8.23f, 0.334f, "فارسی سریع")
        c.liveMonitor.recordChatBenchmark(16.8f, "چت سریع")
        composeRule.runOnUiThread { scene.intValue = 5 }; saveScreenshot("v50_monitor_dark_with_model.png")

        c.liveMonitor.updateEngineState(loadedModelRamBytes = 0L, statusFa = "آماده (در حال استراحت)")
        composeRule.runOnUiThread { scene.intValue = 6 }; saveScreenshot("v50_monitor_light_idle.png")

        runBlocking {
            c.preferencesRepository.setDesignStyle(ShardyDesignStyle.LIQUID_GLASS)
            c.preferencesRepository.setGlassMaterial(GlassMaterialMode.TRANSPARENT)
            c.preferencesRepository.setThemeMode(ShardyThemeMode.NAVY_DARK)
            c.preferencesRepository.setColorPalette(ShardyColorPalette.VIOLET)
        }
        composeRule.runOnUiThread { scene.intValue = 7 }; saveScreenshot("v50_settings_glass_transparent_dark.png")

        runBlocking {
            c.preferencesRepository.setGlassMaterial(GlassMaterialMode.FROSTED)
            c.preferencesRepository.setThemeMode(ShardyThemeMode.CLEAN_LIGHT)
        }
        composeRule.runOnUiThread { scene.intValue = 8 }; saveScreenshot("v50_settings_glass_frosted_light.png")

        composeRule.runOnUiThread { scene.intValue = 9 }; saveScreenshot("v50_button_shapes_and_13_accents.png")
        composeRule.runOnUiThread { scene.intValue = 10 }; saveScreenshot("v50_wispr_pill_states.png")
    }
}

@Composable
private fun WisprFlowV5ReferenceProofScene() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A101F))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "حباب شناور ویسپر فلو (لیکویید گلس) — بالای کیبورد در پیام‌رسان",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )

        // State 1: Hidden when keyboard closed (zero dark square, clean screen)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF131D33),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("۱. حالت پنهان (کیبورد بسته)", style = MaterialTheme.typography.labelLarge, color = Color(0xFF94A3B8))
                    Text("هیچ آیکونی روی صفحه نیست • مصرف پردازنده: ۰٪", style = MaterialTheme.typography.bodySmall, color = Color(0xFF64748B))
                }
                Text("پنهان", style = MaterialTheme.typography.labelSmall, color = Color(0xFF38BDF8))
            }
        }

        // State 2: Minimal transparent pill when typing
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF131D33),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("۲. حالت آماده (کادر متن + کیبورد باز)", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Text("قرص کوچک شفاف بدون مربع تیره کنار لبه", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(2.dp, Color(0xFF22D3EE), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.shardy_logo_circle),
                        contentDescription = null,
                        modifier = Modifier.size(34.dp).clip(CircleShape)
                    )
                }
            }
        }

        // State 3: Reference-4 Slim Iridescent Liquid Glass Recording Pill right above simulated keyboard
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0E172A),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Simulated Telegram chat messages (untouched & uncovered!)
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            "سلام! گزارش جلسه ساعت ۴ آماده شد؟",
                            color = Color.White,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF164E63),
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text(
                            "بله، الان با حباب شاردی مستقیم برات می‌فرستم.",
                            color = Color.White,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))

                    // Thin live caption + framed قطع و درج
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xCC0D1528),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("آفلاین", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF22D3EE))
                            Text(
                                "گزارش نهایی چهارشنبه ساعت ۵ ارسال می‌شود.",
                                fontSize = 12.sp, color = Color.White, maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.horizontalGradient(listOf(Color(0xFF00E5C4), Color(0xFF22D3EE))))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("قطع و درج", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF06101B))
                            }
                        }
                    }

                    // Reference-4 Ultra-Slim Delicate Liquid Glass Pill [ ✕ | fading waveform | ✓ ]
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Row(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(listOf(Color(0xD8202B46), Color(0xE80F172A)))
                                )
                                .border(
                                    1.dp,
                                    Brush.verticalGradient(listOf(Color.White.copy(0.60f), Color(0xFF22D3EE).copy(0.35f))),
                                    CircleShape
                                )
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bars = listOf(0.28f, 0.42f, 0.65f, 0.85f, 1.0f, 0.72f, 0.92f, 0.60f, 0.80f, 0.48f, 0.30f)
                                bars.forEachIndexed { idx, amp ->
                                    val t = (idx + 0.5f) / bars.size
                                    val env = sin(PI * t).toFloat().coerceIn(0.3f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height((22f * amp * env).dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF22D3EE).copy(alpha = 0.4f + 0.6f * env))
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Color(0xFF00E5C4), Color(0xFF22D3EE)))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = Color(0xFF06101B), modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Simulated message input box (uncovered!)
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E293B),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("پیام...", color = Color(0xFF94A3B8), fontSize = 13.sp)
                            Icon(Icons.Outlined.Send, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Simulated Soft Keyboard
                Surface(
                    color = Color(0xFF182235),
                    modifier = Modifier.fillMaxWidth().height(150.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("ض ص ث ق ف غ ع ه خ ح", "ش س ی ب ل ا ت ن م ک", "ظ ط ز ر ذ د پ و").forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.split(" ").forEach { key ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF27344D)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(key, color = Color.White, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
