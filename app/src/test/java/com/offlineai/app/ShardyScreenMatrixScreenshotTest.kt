package com.offlineai.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.offlineai.app.core.storage.ShardyThemeMode
import com.offlineai.app.ui.screens.about.AboutScreen
import com.offlineai.app.ui.screens.agent.AgentScreen
import com.offlineai.app.ui.screens.chat.ChatMode
import com.offlineai.app.ui.screens.chat.ChatScreen
import com.offlineai.app.ui.screens.file.FileScreen
import com.offlineai.app.ui.screens.record.RecordScreen
import com.offlineai.app.ui.screens.result.ResultScreen
import com.offlineai.app.ui.screens.settings.SettingsScreen
import com.offlineai.app.ui.screens.history.HistoryScreen
import com.offlineai.app.ui.screens.home.HomeScreen
import com.offlineai.app.ui.screens.models.ModelsScreen
import com.offlineai.app.ui.screens.note.SmartNoteScreen
import com.offlineai.app.ui.screens.ocr.OcrScreen
import com.offlineai.app.ui.screens.search.SemanticSearchScreen
import com.offlineai.app.ui.screens.settings.VoiceLexiconScreen
import com.offlineai.app.ui.screens.skin.MinecraftSkinScreen
import com.offlineai.app.ui.screens.subtitle.SubtitleScreen
import com.offlineai.app.ui.screens.texttools.TextToolsScreen
import com.offlineai.app.ui.screens.token.TokenSetupScreen
import com.offlineai.app.ui.screens.translate.TranslateScreen
import com.offlineai.app.ui.screens.tts.TtsScreen
import com.offlineai.app.ui.theme.OfflineAiTheme
import com.offlineai.app.ui.theme.ShardyAuroraBackdrop
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * v4.1 strict-review matrix: every screen x {dark, light} x {keyboard closed, keyboard open}.
 * Keyboard is simulated (Robolectric has no real IME): bottom bar is hidden and a 290dp keyboard
 * is stacked under the content, exactly like the real NavHost (imePadding + hidden bottom bar).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ShardyScreenMatrixScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val outDir: File by lazy {
        File(System.getProperty("user.dir"), "build/test-screenshots").apply { mkdirs() }
    }

    private fun shoot(fileName: String): Bitmap {
        // Flush pending snapshot state changes, recomposition, layout, and measure deterministically
        repeat(4) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.runOnUiThread {
                val root = composeRule.activity.window.decorView.rootView
                root.requestLayout()
            }
        }
        composeRule.mainClock.advanceTimeBy(320L)
        composeRule.mainClock.advanceTimeByFrame()
        var captured: Bitmap? = null
        composeRule.runOnUiThread {
            val view = composeRule.activity.window.decorView.rootView
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(view.width.coerceAtLeast(1), android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(view.height.coerceAtLeast(1), android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            captured = bmp
        }
        val bmp = requireNotNull(captured)
        val out = File(outDir, fileName)
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("$fileName must be non-empty", out.exists() && out.length() > 4096L)
        return bmp
    }

    private fun matrix(tag: String, content: @Composable () -> Unit) {
        var mode by mutableStateOf(ShardyThemeMode.NAVY_DARK)
        var keyboard by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            OfflineAiTheme(themeMode = mode) {
                ShardyAuroraBackdrop {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(top = 24.dp)
                    ) {
                        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                        if (keyboard) KeyboardStub() else NavStub()
                    }
                }
            }
        }
        val combos = listOf(
            Triple(ShardyThemeMode.NAVY_DARK, false, "dark_closed"),
            Triple(ShardyThemeMode.NAVY_DARK, true, "dark_kbd_open"),
            Triple(ShardyThemeMode.CLEAN_LIGHT, false, "light_closed"),
            Triple(ShardyThemeMode.CLEAN_LIGHT, true, "light_kbd_open")
        )
        val shots = mutableMapOf<String, Bitmap>()
        combos.forEach { (m, k, suffix) ->
            composeRule.runOnUiThread {
                mode = m
                keyboard = k
            }
            // Send explicit snapshot notification so Compose recomposes immediately even with autoAdvance=false
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            shots[suffix] = shoot("m_${tag}_$suffix.png")
        }
        // Regression guard: ensure keyboard-open and keyboard-closed frames genuinely changed at the bottom!
        val darkClosed = shots["dark_closed"]!!
        val darkOpen = shots["dark_kbd_open"]!!
        val yCheck = (darkClosed.height * 0.85f).toInt()
        val xCheck = darkClosed.width / 2
        assertTrue(
            "[$tag] dark_kbd_open must differ from dark_closed (stale frame detected!)",
            darkClosed.getPixel(xCheck, yCheck) != darkOpen.getPixel(xCheck, yCheck)
        )
    }

    @Composable
    private fun NavStub() {
        Row(
            Modifier.fillMaxWidth().height(80.dp).background(MaterialTheme.colorScheme.surfaceContainer),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("خانه", "چت", "ایجنت", "تاریخچه", "تنظیمات").forEach {
                Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }

    @Composable
    private fun KeyboardStub() {
        Column(
            Modifier.fillMaxWidth().height(290.dp).background(Color(0xFF141824)).padding(8.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            repeat(4) { r ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    "ضصثقفغعهخح".forEach { ch ->
                        Box(
                            Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF252D40)),
                            contentAlignment = Alignment.Center
                        ) { Text(if (r == 3) " " else ch.toString(), color = Color.White) }
                    }
                }
            }
        }
    }

    private val c get() = ApplicationProvider.getApplicationContext<OfflineAiApp>().container

    @Test fun home() = matrix("01_home") {
        HomeScreen(
            modelManager = c.modelManager, tokenStore = c.secureTokenStore,
            preferencesRepository = c.preferencesRepository,
            onOpenRecord = {}, onOpenFile = {}, onOpenChatOffline = {}, onOpenChatOnline = {},
            onOpenAgent = {}, onOpenMinecraftSkin = {}, onOpenTranslate = {}, onOpenSmartNote = {},
            onOpenSubtitle = {}, onOpenOcr = {}, onOpenTextTools = {}, onOpenTts = {},
            onOpenSemanticSearch = {}, onOpenModels = {}, onOpenTokenSetup = {}, onShowMessage = {}
        )
    }

    @Test fun models() = matrix("02_models") {
        ModelsScreen(modelManager = c.modelManager, connectivityObserver = c.connectivityObserver, onBack = {}, onShowMessage = {})
    }

    @Test fun history() = matrix("03_history") {
        HistoryScreen(
            historyRepository = c.historyRepository, chatRepository = c.chatRepository,
            onOpenResult = {}, onOpenChatSession = {}, onOpenSemanticSearch = {}, onShowMessage = {}
        )
    }

    @Test fun translate() = matrix("04_translate") {
        TranslateScreen(
            modelManager = c.modelManager, llamaEngine = c.llamaEngine, tinyAsrEngine = c.tinyAsrEngine,
            audioRecorder = c.audioRecorder, ttsSpeaker = c.ttsSpeaker, historyRepository = c.historyRepository,
            initialDraftText = null, onDraftConsumed = {}, outputFontSizeSp = 16f, onBack = {},
            onOpenModels = {}, onOpenOcrForTranslate = {}, onSendToChat = {}, onShowMessage = {}
        )
    }

    @Test fun textTools() = matrix("05_texttools") {
        TextToolsScreen(
            modelManager = c.modelManager, llamaEngine = c.llamaEngine, historyRepository = c.historyRepository,
            initialDraftText = null, onDraftConsumed = {}, outputFontSizeSp = 16f, onBack = {},
            onOpenModels = {}, onSendToChat = {}, onShowMessage = {}
        )
    }

    @Test fun tts() = matrix("06_tts") {
        TtsScreen(
            ttsSpeaker = c.ttsSpeaker,
            modelManager = c.modelManager,
            connectivityObserver = c.connectivityObserver,
            preferencesRepository = c.preferencesRepository,
            initialText = null,
            autoPlayPending = false,
            onTextConsumed = {},
            outputFontSizeSp = 16f,
            onBack = {},
            onOpenModels = {},
            onShowMessage = {}
        )
    }

    @Test fun ocr() = matrix("07_ocr") {
        OcrScreen(
            modelManager = c.modelManager, ocrEngine = c.offlineOcrEngine, historyRepository = c.historyRepository,
            outputFontSizeSp = 16f, onBack = {}, onOpenModels = {}, onSendToChat = {},
            onSendToTranslate = {}, onSendToSummary = {}, onShowMessage = {}
        )
    }

    @Test fun search() = matrix("08_search") {
        SemanticSearchScreen(
            modelManager = c.modelManager, searchEngine = c.semanticSearchEngine, onBack = {},
            onOpenModels = {}, onOpenResult = {}, onOpenChatSession = {}
        )
    }

    @Test fun token() = matrix("09_token") {
        TokenSetupScreen(tokenStore = c.secureTokenStore, onlineClient = c.shardyOnlineClient, onBack = {}, onShowMessage = {})
    }

    @Test fun about() = matrix("10_about") { AboutScreen(onBack = {}) }

    @Test fun skin() = matrix("11_skin") {
        MinecraftSkinScreen(skinRepository = c.minecraftSkinRepository, onBack = {}, onShowMessage = {})
    }

    @Test fun lexicon() = matrix("12_lexicon") {
        VoiceLexiconScreen(lexiconRepository = c.floatingLexiconRepository, onBack = {}, onShowMessage = {})
    }

    @Test fun subtitle() = matrix("13_subtitle") {
        SubtitleScreen(
            modelManager = c.modelManager, connectivityObserver = c.connectivityObserver,
            fileAsr = c.multiModelFileAsr, historyRepository = c.historyRepository,
            outputFontSizeSp = 16f, onBack = {}, onOpenModels = {}, onSendToChat = {}, onShowMessage = {}
        )
    }

    @Test fun note() = matrix("14_note") {
        SmartNoteScreen(
            modelManager = c.modelManager, connectivityObserver = c.connectivityObserver,
            tinyAsrEngine = c.tinyAsrEngine, llamaEngine = c.llamaEngine, audioRecorder = c.audioRecorder,
            historyRepository = c.historyRepository, outputFontSizeSp = 16f, onBack = {},
            onOpenModels = {}, onSendToChat = {}, onShowMessage = {}
        )
    }

    @Test fun settings() = matrix("15_settings") {
        SettingsScreen(
            preferencesRepository = c.preferencesRepository,
            historyRepository = c.historyRepository,
            chatRepository = c.chatRepository,
            embeddingCacheDao = c.embeddingCacheDao,
            modelManager = c.modelManager,
            tokenStore = c.secureTokenStore,
            onOpenModels = {}, onOpenTokenSetup = {}, onOpenVoiceLexicon = {},
            onOpenAbout = {}, onShowMessage = {}
        )
    }

    @Test fun agent() = matrix("16_agent") {
        AgentScreen(
            modelManager = c.modelManager,
            llamaEngine = c.llamaEngine,
            tinyAsrEngine = c.tinyAsrEngine,
            audioRecorder = c.audioRecorder,
            historyRepository = c.historyRepository,
            chatRepository = c.chatRepository,
            initialAgentTextDraft = null,
            onDraftConsumed = {},
            outputFontSizeSp = 16f,
            onOpenModels = {},
            onSendToChat = {},
            onShowMessage = {}
        )
    }

    @Test fun record() = matrix("17_record") {
        RecordScreen(
            modelManager = c.modelManager,
            connectivityObserver = c.connectivityObserver,
            engine = c.tinyAsrEngine,
            audioRecorder = c.audioRecorder,
            historyRepository = c.historyRepository,
            outputFontSizeSp = 16f,
            onBack = {}, onOpenModels = {}, onOpenResult = {}
        )
    }

    @Test fun file() = matrix("18_file") {
        FileScreen(
            modelManager = c.modelManager,
            connectivityObserver = c.connectivityObserver,
            engine = c.multiModelFileAsr,
            historyRepository = c.historyRepository,
            outputFontSizeSp = 16f,
            onBack = {}, onOpenModels = {}, onOpenResult = {}
        )
    }

    @Test fun chatOffline() = matrix("19_chat_offline") {
        ChatScreen(
            modelManager = c.modelManager,
            connectivityObserver = c.connectivityObserver,
            preferencesRepository = c.preferencesRepository,
            tokenStore = c.secureTokenStore,
            onlineClient = c.shardyOnlineClient,
            llamaEngine = c.llamaEngine,
            tinyAsrEngine = c.tinyAsrEngine,
            audioRecorder = c.audioRecorder,
            chatRepository = c.chatRepository,
            ttsSpeaker = c.ttsSpeaker,
            initialSessionId = null,
            initialMode = ChatMode.OFFLINE,
            initialDraftText = null,
            onDraftConsumed = {},
            outputFontSizeSp = 16f,
            showBackButton = false,
            onBack = {}, onOpenModels = {}, onOpenTokenSetup = {}, onShowMessage = {}
        )
    }

    @Test fun resultEmpty() = matrix("20_result") {
        ResultScreen(
            transcriptionId = -1L,
            historyRepository = c.historyRepository,
            outputFontSizeSp = 16f,
            onBack = {},
            onSendToChat = {}, onSendToTranslate = {}, onSendToSummary = {},
            onSendToAgent = {}, onShowMessage = {}
        )
    }

    @Test fun ttsWithHistory() {
        c.ttsHistoryRepository.clearAll()
        c.ttsHistoryRepository.addEntry(
            "جلسه روز ۱۴۰۵/۱۰/۰۹ ساعت ۱۴:۳۰ با پیشرفت ۷۵٪ در اپ Android برگزار شد.",
            6.4f,
            null
        )
        c.ttsHistoryRepository.addEntry(
            "سلام! این یک نمونه تاریخچه از صدای شاردی است.",
            3.2f,
            null
        )
        matrix("21_tts_history") {
            TtsScreen(
                ttsSpeaker = c.ttsSpeaker,
                modelManager = c.modelManager,
                connectivityObserver = c.connectivityObserver,
                preferencesRepository = c.preferencesRepository,
                initialText = "سلام به شاردی! قیمت ۴۵٪ تخفیف خورد و فایل 60MB در Android ذخیره شد.",
                autoPlayPending = false,
                onTextConsumed = {},
                outputFontSizeSp = 16f,
                onBack = {},
                onOpenModels = {},
                onShowMessage = {}
            )
        }
        c.ttsHistoryRepository.clearAll()
    }
}
