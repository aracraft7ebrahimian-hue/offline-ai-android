package com.offlineai.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.offlineai.app.core.storage.ShardyColorPalette
import com.offlineai.app.core.storage.ShardyThemeMode
import com.offlineai.app.floating.ClipboardWriter
import com.offlineai.app.floating.DirectTextInserter
import com.offlineai.app.floating.DirectTextInsertionHelper
import com.offlineai.app.floating.FloatingBubbleSettings
import com.offlineai.app.floating.FloatingClipboardHelper
import com.offlineai.app.floating.FloatingDeliveryMode
import com.offlineai.app.floating.FloatingDockSide
import com.offlineai.app.floating.FloatingVisibilityMode
import com.offlineai.app.floating.FloatingVisibilityPolicy
import com.offlineai.app.floating.SmartCleanupOptions
import com.offlineai.app.floating.SmartSpeechCleaner
import com.offlineai.app.floating.TargetAppTone
import com.offlineai.app.ui.screens.home.HomeScreen
import com.offlineai.app.ui.screens.settings.SettingsScreen
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.OfflineAiTheme
import com.offlineai.app.ui.theme.ShardyAuroraBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ShardyWisprAndThemesTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val screenshotDir: File by lazy {
        File("/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/465df20c-6ce6-4915-a416-92410f2b5b28/screenshots")
            .apply { mkdirs() }
    }

    private fun saveRootScreenshot(fileName: String) {
        composeRule.waitForIdle()
        var captured: Bitmap? = null
        composeRule.runOnUiThread {
            val rootView = composeRule.activity.window.decorView.rootView
            val w = rootView.width.coerceAtLeast(1)
            val h = rootView.height.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            rootView.draw(canvas)
            captured = bmp
        }
        val bmp = requireNotNull(captured)
        val out = File(screenshotDir, fileName)
        FileOutputStream(out).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        assertTrue("Screenshot $fileName must be non-empty", out.exists() && out.length() > 1_000L)
    }

    // =========================================================================
    // 1. UNIT TESTS: Wispr Flow Smart Visibility (Telegram, WhatsApp, Chrome)
    // =========================================================================

    @Test
    fun wisprVisibilityShowsOnlyWhenTypingInEditableNonPasswordField() {
        // Browsing Telegram/WhatsApp/Chrome without editable focus -> completely HIDDEN
        assertFalse(
            FloatingVisibilityPolicy.shouldShowIcon(
                visibilityMode = FloatingVisibilityMode.ONLY_WHEN_TYPING,
                isAccessibilityConnected = true,
                isTextFieldFocused = false,
                isRecording = false,
                isProcessing = false,
                isManuallyHidden = false
            )
        )

        // User taps message input in Telegram / WhatsApp / Chrome -> VISIBLE
        assertTrue(
            FloatingVisibilityPolicy.isEditableInputEligible(isEditable = true, isPassword = false)
        )
        assertTrue(
            FloatingVisibilityPolicy.shouldShowIcon(
                visibilityMode = FloatingVisibilityMode.ONLY_WHEN_TYPING,
                isAccessibilityConnected = true,
                isTextFieldFocused = true,
                isRecording = false,
                isProcessing = false,
                isManuallyHidden = false
            )
        )

        // Password box in Chrome -> strictly EXCLUDED for privacy
        assertFalse(
            FloatingVisibilityPolicy.isEditableInputEligible(isEditable = true, isPassword = true)
        )

        // Accessibility disabled in ONLY_WHEN_TYPING -> stays hidden (no flicker)
        assertFalse(
            FloatingVisibilityPolicy.shouldShowIcon(
                visibilityMode = FloatingVisibilityMode.ONLY_WHEN_TYPING,
                isAccessibilityConnected = false,
                isTextFieldFocused = true,
                isRecording = false,
                isProcessing = false,
                isManuallyHidden = false
            )
        )

        // Actively recording/processing -> stays visible even if focus temporarily shifts
        assertTrue(
            FloatingVisibilityPolicy.shouldShowIcon(
                visibilityMode = FloatingVisibilityMode.ONLY_WHEN_TYPING,
                isAccessibilityConnected = true,
                isTextFieldFocused = false,
                isRecording = true,
                isProcessing = false,
                isManuallyHidden = false
            )
        )

        // ALWAYS mode -> visible even without text focus, unless manually hidden
        assertTrue(
            FloatingVisibilityPolicy.shouldShowIcon(
                visibilityMode = FloatingVisibilityMode.ALWAYS,
                isAccessibilityConnected = false,
                isTextFieldFocused = false,
                isRecording = false,
                isProcessing = false,
                isManuallyHidden = false
            )
        )
        assertFalse(
            FloatingVisibilityPolicy.shouldShowIcon(
                visibilityMode = FloatingVisibilityMode.ALWAYS,
                isAccessibilityConnected = true,
                isTextFieldFocused = true,
                isRecording = false,
                isProcessing = false,
                isManuallyHidden = true
            )
        )
    }

    @Test
    fun wisprEdgeDragTemporarilyHidesOnlyOnDeliberateEdgePush() {
        val screenW = 1080
        // Small accidental nudge does NOT hide
        assertFalse(
            FloatingVisibilityPolicy.shouldHideOnEdgeDrag(
                startX = 1020f,
                endX = 1055f,
                screenWidthPx = screenW,
                edgeThresholdPx = 40f,
                minDragPx = 120f
            )
        )
        // Deliberate drag into right edge hides
        assertTrue(
            FloatingVisibilityPolicy.shouldHideOnEdgeDrag(
                startX = 820f,
                endX = 1060f,
                screenWidthPx = screenW,
                edgeThresholdPx = 40f,
                minDragPx = 120f
            )
        )
        // Deliberate drag into left edge hides
        assertTrue(
            FloatingVisibilityPolicy.shouldHideOnEdgeDrag(
                startX = 260f,
                endX = 20f,
                screenWidthPx = screenW,
                edgeThresholdPx = 40f,
                minDragPx = 120f
            )
        )
    }

    @Test
    fun wisprDefaultsDirectInsertAndToneAcrossTelegramWhatsAppChrome() {
        val defaults = FloatingBubbleSettings()
        assertEquals(40, defaults.sizeDp)
        assertEquals(FloatingVisibilityMode.ONLY_WHEN_TYPING, defaults.visibilityMode)
        assertEquals(FloatingDockSide.RIGHT, defaults.dockSide)
        assertEquals(FloatingDeliveryMode.DIRECT_INSERT, defaults.deliveryMode)

        // Tone classification for real-world host apps
        assertEquals(TargetAppTone.CASUAL_MESSENGER, SmartSpeechCleaner.classifyAppTone("org.telegram.messenger"))
        assertEquals(TargetAppTone.CASUAL_MESSENGER, SmartSpeechCleaner.classifyAppTone("com.whatsapp"))
        assertEquals(TargetAppTone.NEUTRAL, SmartSpeechCleaner.classifyAppTone("com.android.chrome"))
        assertEquals(TargetAppTone.FORMAL_EMAIL, SmartSpeechCleaner.classifyAppTone("com.google.android.gm"))

        // Simulated direct insert into Telegram draft with cursor in middle
        val merged = DirectTextInsertionHelper.mergeTextAtCursor(
            existingText = "سلام فردا",
            selectionStart = 4,
            selectionEnd = 4,
            textToInsert = "ساعت ده"
        )
        assertEquals("سلام ساعت ده فردا", merged.mergedText)

        // Simulated fallback when Chrome input refuses ACTION_SET_TEXT
        var copied = ""
        val writer = object : ClipboardWriter {
            override fun copyText(label: String, text: String): Boolean {
                copied = text
                return true
            }
        }
        val outcome = FloatingClipboardHelper.finalizeText(
            rawText = "جستجوی نقشه تهران",
            autoCopyEnabled = true,
            writer = writer,
            deliveryMode = FloatingDeliveryMode.DIRECT_INSERT,
            directInserter = object : DirectTextInserter {
                override fun insertAtCursor(text: String): Boolean = false
            }
        )
        assertFalse(outcome.insertedDirectly)
        assertTrue(outcome.copied)
        assertEquals("جستجوی نقشه تهران", copied)
        assertEquals("کپی شد، بچسبان", outcome.userMessageFa)
    }

    // =========================================================================
    // 2. UNIT TESTS: All 6 Color Palettes + WCAG 4.5:1 Contrast Verification
    // =========================================================================

    private fun relativeLuminance(argb: Long): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    private fun contrastRatio(fgArgb: Long, bgArgb: Long): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun allSixColorPalettesExistRoundTripAndMeetWcagContrast() {
        assertTrue("Expected at least 12 accent palettes in v5.0", ShardyColorPalette.entries.size >= 12)
        val coreExpected = setOf("فیروزه‌ای", "بنفش", "طلایی", "سبز", "صورتی", "مشکی خالص")
        assertTrue(ShardyColorPalette.entries.map { it.titleFa }.toSet().containsAll(coreExpected))
        assertEquals(0xFF000000L, ShardyColorPalette.PURE_BLACK.darkBgArgb)
        assertTrue(ShardyColorPalette.PURE_BLACK.isPureBlackDark)

        ShardyColorPalette.entries.forEach { palette ->
            assertEquals(palette, ShardyColorPalette.fromId(palette.id))

            val darkRatio = contrastRatio(palette.darkPrimaryArgb, palette.darkBgArgb)
            assertTrue(
                "Dark primary contrast for ${palette.id} was $darkRatio (< 4.5:1)",
                darkRatio >= 4.5
            )
            val lightRatio = contrastRatio(palette.lightPrimaryArgb, palette.lightBgArgb)
            assertTrue(
                "Light primary contrast for ${palette.id} was $lightRatio (< 4.5:1)",
                lightRatio >= 4.5
            )
        }
    }

    // =========================================================================
    // 3. SCREENSHOT CAPTURES: All 6 Color Themes (Dark & Light) + Wispr Flow UI
    // =========================================================================

    @Test
    fun captureV44_allSixColorThemesInSettings() {
        val app = composeRule.activity.application as OfflineAiApp
        val c = app.container
        val showcases = listOf(
            Triple(ShardyThemeMode.NAVY_DARK, ShardyColorPalette.CYAN, "v44_theme_01_cyan_dark.png"),
            Triple(ShardyThemeMode.NAVY_DARK, ShardyColorPalette.VIOLET, "v44_theme_02_violet_dark.png"),
            Triple(ShardyThemeMode.NAVY_DARK, ShardyColorPalette.GOLD, "v44_theme_03_gold_dark.png"),
            Triple(ShardyThemeMode.NAVY_DARK, ShardyColorPalette.EMERALD, "v44_theme_04_emerald_dark.png"),
            Triple(ShardyThemeMode.NAVY_DARK, ShardyColorPalette.ROSE, "v44_theme_05_rose_dark.png"),
            Triple(ShardyThemeMode.AMOLED_DARK, ShardyColorPalette.PURE_BLACK, "v44_theme_06_pureblack_dark.png"),
            Triple(ShardyThemeMode.CLEAN_LIGHT, ShardyColorPalette.ROSE, "v44_theme_07_rose_light.png"),
            Triple(ShardyThemeMode.CLEAN_LIGHT, ShardyColorPalette.EMERALD, "v44_theme_08_emerald_light.png")
        )

        // Capture Settings with Violet Dark (primary screenshot of 6 swatches + live preview + Wispr Flow)
        val (mode, palette, file) = showcases[1]
        kotlinx.coroutines.runBlocking {
            c.preferencesRepository.setThemeMode(mode)
            c.preferencesRepository.setColorPalette(palette)
        }
        composeRule.setContent {
            OfflineAiTheme(themeMode = mode, colorPalette = palette) {
                ShardyAuroraBackdrop {
                    Scaffold(containerColor = Color.Transparent) { pad ->
                        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                            SettingsScreen(
                                preferencesRepository = c.preferencesRepository,
                                historyRepository = c.historyRepository,
                                chatRepository = c.chatRepository,
                                embeddingCacheDao = c.embeddingCacheDao,
                                modelManager = c.modelManager,
                                tokenStore = c.secureTokenStore,
                                onOpenModels = {},
                                onOpenTokenSetup = {},
                                onOpenAbout = {},
                                onShowMessage = {}
                            )
                        }
                    }
                }
            }
        }
        saveRootScreenshot(file)
    }

    @Test
    fun captureV44_sixThemesGridShowcaseDarkAndLight() {
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK, colorPalette = ShardyColorPalette.CYAN) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF070A14))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "۶ تم رنگی شاردی (تاریک و روشن + آیکون شناور هماهنگ)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    ShardyColorPalette.entries.forEach { palette ->
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMiniShowcaseTile(
                                themeMode = if (palette.isPureBlackDark) ShardyThemeMode.AMOLED_DARK else ShardyThemeMode.NAVY_DARK,
                                palette = palette,
                                modeLabel = "تاریک",
                                modifier = Modifier.weight(1f)
                            )
                            ThemeMiniShowcaseTile(
                                themeMode = ShardyThemeMode.CLEAN_LIGHT,
                                palette = palette,
                                modeLabel = "روشن",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
        saveRootScreenshot("v44_all_6_themes_dark_and_light.png")
    }

    @Test
    fun captureV44_wisprFlowTelegramStatesHiddenAndRecordingAboveKeyboard() {
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK, colorPalette = ShardyColorPalette.CYAN) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0A101D))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "آیکون شناور شاردی به سبک Wispr Flow در پیام‌رسان",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )

                    // TOP HALF: Browsing chat (NO text focus -> icon completely HIDDEN!)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.75f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF131B2E))
                            .border(1.dp, Color(0xFF283552), RoundedCornerShape(18.dp))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("حالت ۱: مرور عادی (بدون فوکوس کادر متن)", style = MaterialTheme.typography.labelLarge, color = Color(0xFF94A3B8))
                                Surface(shape = RoundedCornerShape(999.dp), color = Color(0xFF1E293B)) {
                                    Text(
                                        "آیکون کاملاً پنهان",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF34D399),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF1E293B)) {
                                Text(
                                    "سلام! فایل گزارش امروز رو کی می‌فرستی؟",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE2E8F0),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                "وقتی کاربر در حال نوشتن نیست، هیچ آیکونی روی صفحه دیده نمی‌شود و مصرف باتری صفر است.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    // BOTTOM HALF: Typing in Telegram -> minimal 40dp pill + slim above-keyboard recording bar!
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.35f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF131B2E))
                            .border(1.dp, Color(0xFF22D3EE).copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier.weight(1f).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("حالت ۲: داخل کادر متن + ضبط زنده", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    Surface(shape = RoundedCornerShape(999.dp), color = Color(0xFF22D3EE).copy(alpha = 0.18f)) {
                                        Text(
                                            "درج مستقیم فعال",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF22D3EE),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                // Minimal 40dp Wispr Flow pill docked cleanly at right edge
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "آیکون مینیمال ۴۰dp (لبه شفاف) ←",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8),
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, Color(0xFF00E5C4), CircleShape)
                                            .padding(2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(R.drawable.shardy_logo_circle),
                                            contentDescription = "آیکون مینیمال شاردی",
                                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                // Slim above-keyboard recording bar (Wispr Flow style)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(Color(0xF50B162C))
                                        .border(1.dp, Color(0xAA00E5C4), RoundedCornerShape(24.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Compact live waveform bars
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        listOf(8, 16, 22, 12, 18, 10).forEach { hDp ->
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(hDp.dp)
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(Color(0xFF00E5C4))
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "ضبط آفلاین",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = Color(0xFF00E5C4),
                                            maxLines = 1
                                        )
                                        Text(
                                            "تا نیم ساعت دیگه فایل نهایی رو برات می‌فرستم.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Clear framed «قطع و درج» pill button
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Brush.horizontalGradient(listOf(Color(0xFF00E5C4), Color(0xFF22D3EE))))
                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            "قطع و درج",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFF060A12),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x26EF4444))
                                            .border(1.dp, Color(0x66EF4444), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                                    }
                                }

                                // Host app active input field (with inserted text at cursor)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF1E293B))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "تا نیم ساعت دیگه فایل نهایی رو برات می‌فرستم.|",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFF8FAFC),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(Icons.Outlined.Send, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(18.dp))
                                }
                            }

                            // Simulated Persian keyboard bottom strip
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .background(Color(0xFF0D1322))
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("ض  ص  ث  ق  ف  غ  ع  ه  خ  ح  ج", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                                    Text("ش  س  ی  ب  ل  ا  ت  ن  م  ک  گ", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                                    Box(
                                        modifier = Modifier
                                            .width(150.dp)
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF1E293B)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("فاصله (کیبورد فارسی)", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        saveRootScreenshot("v44_wispr_flow_states.png")
    }

    @Test
    fun captureV44_homeScreenGoldLightTheme() {
        val app = composeRule.activity.application as OfflineAiApp
        val c = app.container
        kotlinx.coroutines.runBlocking {
            c.preferencesRepository.setThemeMode(ShardyThemeMode.CLEAN_LIGHT)
            c.preferencesRepository.setColorPalette(ShardyColorPalette.GOLD)
        }
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.CLEAN_LIGHT, colorPalette = ShardyColorPalette.GOLD) {
                ShardyAuroraBackdrop {
                    Scaffold(containerColor = Color.Transparent) { pad ->
                        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                            HomeScreen(
                                modelManager = c.modelManager,
                                tokenStore = c.secureTokenStore,
                                preferencesRepository = c.preferencesRepository,
                                onOpenRecord = {},
                                onOpenFile = {},
                                onOpenChatOffline = {},
                                onOpenChatOnline = {},
                                onOpenAgent = {},
                                onOpenMinecraftSkin = {},
                                onOpenTranslate = {},
                                onOpenSmartNote = {},
                                onOpenSubtitle = {},
                                onOpenOcr = {},
                                onOpenTextTools = {},
                                onOpenTts = {},
                                onOpenSemanticSearch = {},
                                onOpenModels = {},
                                onOpenTokenSetup = {},
                                onShowMessage = {}
                            )
                        }
                    }
                }
            }
        }
        saveRootScreenshot("v44_home_gold_light.png")
    }
}

@Composable
private fun ThemeMiniShowcaseTile(
    themeMode: ShardyThemeMode,
    palette: ShardyColorPalette,
    modeLabel: String,
    modifier: Modifier = Modifier
) {
    OfflineAiTheme(themeMode = themeMode, colorPalette = palette) {
        val ext = LocalExtendedColors.current
        Surface(
            modifier = modifier.fillMaxSize(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(2.dp, Color(palette.floatingAccentStartHex), CircleShape)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.shardy_logo_circle),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${palette.titleFa} ($modeLabel)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "شاردی",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "کارت",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
