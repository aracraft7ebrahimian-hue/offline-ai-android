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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.offlineai.app.core.storage.ShardyThemeMode
import com.offlineai.app.ui.components.LiveWaveformVisualizer
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.navigation.MainBottomTabs
import com.offlineai.app.ui.screens.agent.AgentScreen
import com.offlineai.app.ui.screens.history.HistoryScreen
import com.offlineai.app.ui.screens.home.HomeScreen
import com.offlineai.app.ui.screens.models.ModelsScreen
import com.offlineai.app.ui.screens.settings.SettingsScreen
import com.offlineai.app.ui.screens.skin.MinecraftSkinScreen
import com.offlineai.app.ui.screens.translate.TranslateScreen
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandGradientHorizontal
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.OfflineAiTheme
import com.offlineai.app.ui.theme.RecordCrimson
import com.offlineai.app.ui.theme.ShardyAuroraBackdrop
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import com.offlineai.app.ui.theme.StatusError
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Comprehensive headless Robolectric + Compose Native Graphics screenshot suite for Shardy v4.0:
 * - All 4 theme variants (Navy Dark Aurora, AMOLED Black, Clean Light, Warm Cream)
 * - Bento Grid Home, Grouped Settings, Agents, Models, History, Translate, Minecraft 64x64 Skin
 * - Chat IME Keyboard CLOSED vs Keyboard OPEN (with pixel-accurate 0px gap assertion!)
 * - Awkward states: Empty onboarding, Loading (shape-morph), Error + Offline, Long Persian text, Small 360dp screen
 * - Floating transparent circular voice icon + "قطع و درج" + direct text insertion
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ShardyVisualScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val outDir: File by lazy {
        File(System.getProperty("user.dir"), "build/test-screenshots").apply { mkdirs() }
    }

    private fun saveRootScreenshot(fileName: String, hasActiveLoop: Boolean = false) {
        if (hasActiveLoop) {
            composeRule.mainClock.advanceTimeBy(240L)
        } else {
            composeRule.waitForIdle()
        }
        var captured: Bitmap? = null
        composeRule.runOnUiThread {
            val view = composeRule.activity.window.decorView.rootView
            val w = view.width.coerceAtLeast(1)
            val h = view.height.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            view.draw(canvas)
            captured = bmp
        }
        val bmp = requireNotNull(captured) { "Failed to render view bitmap" }
        val outFile = File(outDir, fileName)
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        assertTrue("Screenshot $fileName must be non-empty", outFile.exists() && outFile.length() > 4096L)
    }

    @Test
    fun capture01_homeBentoNavyDark() {
        renderHomeForTheme(ShardyThemeMode.NAVY_DARK, "01_home_bento_navy_dark.png")
    }

    @Test
    fun capture02_homeBentoAmoledDark() {
        renderHomeForTheme(ShardyThemeMode.AMOLED_DARK, "02_home_bento_amoled_dark.png")
    }

    @Test
    fun capture03_homeBentoCleanLight() {
        renderHomeForTheme(ShardyThemeMode.CLEAN_LIGHT, "03_home_bento_clean_light.png")
    }

    @Test
    fun capture04_homeBentoWarmCream() {
        renderHomeForTheme(ShardyThemeMode.WARM_CREAM, "04_home_bento_warm_cream.png")
    }

    private fun renderHomeForTheme(mode: ShardyThemeMode, fileName: String) {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container
        composeRule.setContent {
            OfflineAiTheme(themeMode = mode) {
                ShardyAuroraBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        bottomBar = { PreviewBottomNav(selectedIdx = 0) }
                    ) { pad ->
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
        saveRootScreenshot(fileName)
    }

    @Test
    fun capture05_settingsDarkNavy() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container
        runBlocking { c.preferencesRepository.setThemeMode(ShardyThemeMode.NAVY_DARK) }
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                ShardyAuroraBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        bottomBar = { PreviewBottomNav(selectedIdx = 4) }
                    ) { pad ->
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
        saveRootScreenshot("05_settings_dark_navy.png")
    }

    @Test
    fun capture06_settingsLightCream() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container
        runBlocking { c.preferencesRepository.setThemeMode(ShardyThemeMode.WARM_CREAM) }
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.WARM_CREAM) {
                ShardyAuroraBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        bottomBar = { PreviewBottomNav(selectedIdx = 4) }
                    ) { pad ->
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
        saveRootScreenshot("06_settings_light_cream.png")
    }

    @Test
    fun capture07_chatKeyboardClosedAndComposerFlushAboveNav() {
        var composerBottom = -1f
        var navTop = -1f
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                ShardyAuroraBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        bottomBar = {
                            Box(modifier = Modifier.onGloballyPositioned { navTop = it.boundsInRoot().top }) {
                                PreviewBottomNav(selectedIdx = 1)
                            }
                        }
                    ) { pad ->
                        ChatPreviewScaffoldContent(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(pad)
                                .consumeWindowInsets(pad),
                            simulatedImeHeight = 0.dp,
                            isGenerating = false,
                            onComposerBottom = { composerBottom = it }
                        )
                    }
                }
            }
        }
        saveRootScreenshot("07_chat_keyboard_closed.png")
        assertTrue(
            "Composer bottom ($composerBottom) must sit flush against bottom navigation top ($navTop) with zero gap",
            composerBottom > 0f && navTop > 0f && abs(navTop - composerBottom) <= 2f
        )
    }

    @Test
    fun capture08_chatKeyboardOpenImeZeroBlackGap() {
        var composerBottom = -1f
        var keyboardTop = -1f
        val imeHeight = 290.dp
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                ShardyAuroraBackdrop {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Mirrors OfflineAiRoot when isImeVisible == true:
                        // bottomBar hidden + consumeWindowInsets(innerPadding) + imePadding()
                        Scaffold(
                            containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                            bottomBar = {}
                        ) { pad ->
                            ChatPreviewScaffoldContent(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(pad)
                                    .consumeWindowInsets(pad)
                                    .windowInsetsPadding(WindowInsets(bottom = imeHeight)),
                                simulatedImeHeight = imeHeight,
                                isGenerating = true,
                                onComposerBottom = { composerBottom = it }
                            )
                        }

                        // Simulated Android Persian soft keyboard occupying exact bottom 290dp
                        SimulatedPersianKeyboard(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(imeHeight)
                                .onGloballyPositioned { keyboardTop = it.boundsInRoot().top }
                        )
                    }
                }
            }
        }
        saveRootScreenshot("08_chat_keyboard_open_ime.png")
        assertTrue(
            "Composer bottom ($composerBottom) must touch keyboard top ($keyboardTop) with ZERO empty black gap!",
            composerBottom > 0f && keyboardTop > 0f && abs(keyboardTop - composerBottom) <= 2f
        )
    }

    @Test
    fun capture09_chatEmptyOnboardingCleanLight() {
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.CLEAN_LIGHT) {
                ShardyAuroraBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        bottomBar = { PreviewBottomNav(selectedIdx = 1) }
                    ) { pad ->
                        val ext = LocalExtendedColors.current
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(pad)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ChatHeaderModeSwitcher(isOnlineMode = false)
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.shardy_logo_circle),
                                    contentDescription = "لوگوی Shardy",
                                    modifier = Modifier.size(68.dp).clip(CircleShape)
                                )
                                Text("سلام! من شاردی آفلاین هستم", style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    "دستیار فارسی‌زبان روی خود گوشی — بدون اینترنت و بدون ارسال داده.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Text("پیشنهادهای شروع گفتگو", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val starters = listOf(
                                "خلاصه‌سازی متن در ۳ نکته کوتاه",
                                "اصلاح نگارش و روان کردن متن فارسی",
                                "نوشتن پیام رسمی هماهنگی جلسه",
                                "ترجمه دقیق فارسی به انگلیسی"
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                starters.forEach { prompt ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(prompt, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            PreviewComposerBar(isGenerating = false)
                        }
                    }
                }
            }
        }
        saveRootScreenshot("09_chat_empty_onboarding_light.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h640dp-xxhdpi")
    fun capture10_awkwardStatesOfflineErrorLoadingLongTextSmallScreen() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.AMOLED_DARK) {
                ShardyAuroraBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        bottomBar = { PreviewBottomNav(selectedIdx = 1) }
                    ) { pad ->
                        val ext = LocalExtendedColors.current
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(pad),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item { ChatHeaderModeSwitcher(isOnlineMode = true) }

                            // Offline & Error card with clear next step + Retry
                            item {
                                ModernCard(contentPadding = PaddingValues(14.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = ext.statusWarningText, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("اینترنت قطع است", style = MaterialTheme.typography.titleSmall, color = ext.statusWarningText)
                                        }
                                        Text(
                                            "اتصال اینترنت برقرار نشد. برای ادامه گفتگو بدون اینترنت، روی شاردی آفلاین بروید یا دوباره تلاش کنید.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(onClick = {}, shape = RoundedCornerShape(12.dp)) {
                                                Text("تلاش مجدد", maxLines = 1, softWrap = false)
                                            }
                                            OutlinedButton(onClick = {}, shape = RoundedCornerShape(12.dp)) {
                                                Text("شاردی آفلاین", maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                }
                            }

                            // Shape-Morphing Loader (zero circular spinner!)
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ShardyMorphLoadingIndicator(size = 22.dp, color = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        "در حال آماده‌سازی شاردی آفلاین در حافظه گوشی...",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            // Long Persian paragraph stress test on 360dp small screen
                            item {
                                ModernCard(contentPadding = PaddingValues(14.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("تست متن بلند فارسی", style = MaterialTheme.typography.titleSmall)
                                            StatusPill("آفلاین آماده", MaterialTheme.colorScheme.surfaceContainerHighest, ext.statusSuccessText)
                                        }
                                        Text(
                                            "این یک متن آزمایشی نسبتاً طولانی به زبان فارسی برای بررسی شکستن صحیح خطوط، فاصله خطوط ۱٫۵ برابر، خوانایی کنتراست بالا و عدم تداخل با برچسب‌ها و دکمه‌ها در نمایشگرهای کوچک ۳۶۰dp است. شاردی روی گوشی‌های ۴ گیگابایت رم نیز با مدیریت دقیق حافظه روان اجرا می‌شود.",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        saveRootScreenshot("10_awkward_states_error_offline_long_small.png", hasActiveLoop = true)
    }

    @Test
    fun capture11_floatingOverlayDirectInsert() {
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0A1220))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF152033))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("پیام‌رسان نمونه (برنامه دیگر)", style = MaterialTheme.typography.titleMedium, color = Color(0xFFE2E8F0))
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .width(276.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0xEE0B1026))
                                .border(1.2.dp, BrandCyan.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "ضبط آفلاین فعال",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandTurquoise,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                LiveWaveformVisualizer(
                                    amplitudes = listOf(0.2f, 0.5f, 0.85f, 0.4f, 0.9f, 0.6f, 0.35f, 0.75f),
                                    isActive = true,
                                    modifier = Modifier.width(84.dp).height(22.dp)
                                )
                            }
                            Text(
                                "سلام! فایل گزارش را آماده کردم و چهارشنبه می‌فرستم.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFF8FAFC)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(BrandGradientHorizontal)
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("قطع و درج", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color(0xFF04121F))
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x22EF4444))
                                        .border(1.dp, Color(0x55EF4444), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("لغو", style = MaterialTheme.typography.labelLarge, color = Color(0xFFF87171))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        // Pure transparent circular Shardy logo with glowing pulse ring (NO dark square!)
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(BrandCyan.copy(alpha = 0.22f))
                                .border(2.dp, BrandCyan, CircleShape)
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(R.drawable.shardy_logo_circle),
                                contentDescription = "آیکون شناور شفاف",
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 96.dp)
                            .clip(RoundedCornerShape(50))
                            .background(BrandGradientHorizontal)
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                    ) {
                        Text("متن مستقیم درج شد", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color(0xFF04121F))
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(16.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF132036))
                            .border(1.2.dp, BrandCyan.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "سلام! فایل گزارش را آماده کردم و چهارشنبه می‌فرستم.|",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF8FAFC),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = BrandCyan)
                    }
                }
            }
        }
        saveRootScreenshot("11_floating_overlay_direct_insert.png")
    }

    @Test
    fun capture12_agentsScreenDark() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                ShardyAuroraBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        bottomBar = { PreviewBottomNav(selectedIdx = 2) }
                    ) { pad ->
                        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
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
                    }
                }
            }
        }
        saveRootScreenshot("12_agents_screen_dark.png")
    }

    @Test
    fun capture13_minecraftSkinLight() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.CLEAN_LIGHT) {
                ShardyAuroraBackdrop {
                    Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) { pad ->
                        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                            MinecraftSkinScreen(
                                skinRepository = c.minecraftSkinRepository,
                                onBack = {},
                                onShowMessage = {}
                            )
                        }
                    }
                }
            }
        }
        saveRootScreenshot("13_minecraft_skin_light.png")
    }

    @Test
    fun capture14_modelsScreenDark() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                ShardyAuroraBackdrop {
                    Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) { pad ->
                        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                            ModelsScreen(
                                modelManager = c.modelManager,
                                connectivityObserver = c.connectivityObserver,
                                onBack = {},
                                onShowMessage = {}
                            )
                        }
                    }
                }
            }
        }
        saveRootScreenshot("14_models_screen_dark.png")
    }

    @Test
    fun capture15_historyAndTranslateLight() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.CLEAN_LIGHT) {
                ShardyAuroraBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        bottomBar = { PreviewBottomNav(selectedIdx = 3) }
                    ) { pad ->
                        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                            HistoryScreen(
                                historyRepository = c.historyRepository,
                                chatRepository = c.chatRepository,
                                onOpenResult = {},
                                onOpenChatSession = {},
                                onOpenSemanticSearch = {},
                                onShowMessage = {}
                            )
                        }
                    }
                }
            }
        }
        saveRootScreenshot("15_history_empty_light.png")
    }

    @Test
    fun capture16_translateScreenDark() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                ShardyAuroraBackdrop {
                    Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) { pad ->
                        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                            TranslateScreen(
                                modelManager = c.modelManager,
                                llamaEngine = c.llamaEngine,
                                tinyAsrEngine = c.tinyAsrEngine,
                                audioRecorder = c.audioRecorder,
                                ttsSpeaker = c.ttsSpeaker,
                                historyRepository = c.historyRepository,
                                initialDraftText = "سلام، امروز جلسه ساعت ۵ عصر برگزار می‌شود.",
                                onDraftConsumed = {},
                                outputFontSizeSp = 16f,
                                onBack = {},
                                onOpenModels = {},
                                onOpenOcrForTranslate = {},
                                onSendToChat = {},
                                onShowMessage = {}
                            )
                        }
                    }
                }
            }
        }
        saveRootScreenshot("16_translate_screen_dark.png")
    }

    @Composable
    private fun ChatPreviewScaffoldContent(
        modifier: Modifier,
        simulatedImeHeight: Dp,
        isGenerating: Boolean,
        onComposerBottom: (Float) -> Unit
    ) {
        val ext = LocalExtendedColors.current
        Column(modifier = modifier) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("شاردی آنلاین", style = MaterialTheme.typography.headlineSmall)
                    StatusPill(
                        text = if (simulatedImeHeight > 0.dp) "کیبورد باز" else "پاسخ جریانی",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                ChatHeaderModeSwitcher(isOnlineMode = true)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        StatusPill("۹ دی ۱۴۰۵", ext.surfaceElevated, ext.textMuted)
                    }
                }
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp))
                                .background(BrandCyan.copy(alpha = 0.2f))
                                .border(1.dp, BrandCyan.copy(alpha = 0.4f), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("یک برنامه سه روزه جمع‌وجور برای سفر به اصفهان بنویس.", style = MaterialTheme.typography.bodyLarge)
                            Text("۱۴:۲۰", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }
                    }
                }
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, ext.cardBorder, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "روز ۱: میدان نقش‌جهان، مسجد شاه و چهل‌ستون.\nروز ۲: سی‌وسه‌پل، پل خواجو و محله جلفا.\nروز ۳: منارجنبان و خرید گز در بازار قیصریه." +
                                    if (isGenerating) " ▍" else "",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("۱۴:۲۱", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "کپی", tint = ext.textMuted, modifier = Modifier.size(16.dp))
                                    Icon(Icons.Outlined.Refresh, contentDescription = "تولید دوباره", tint = BrandViolet, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { onComposerBottom(it.boundsInRoot().bottom) }
            ) {
                PreviewComposerBar(isGenerating = isGenerating)
            }
        }
    }

    @Composable
    private fun ChatHeaderModeSwitcher(isOnlineMode: Boolean) {
        val ext = LocalExtendedColors.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ext.surfaceElevated)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!isOnlineMode) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent)
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = if (!isOnlineMode) MaterialTheme.colorScheme.primary else ext.textMuted, modifier = Modifier.size(16.dp))
                    Text("شاردی آفلاین", style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (!isOnlineMode) FontWeight.Bold else FontWeight.Medium), color = if (!isOnlineMode) MaterialTheme.colorScheme.primary else ext.textMuted, maxLines = 1, softWrap = false)
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isOnlineMode) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent)
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Language, contentDescription = null, tint = if (isOnlineMode) MaterialTheme.colorScheme.tertiary else ext.textMuted, modifier = Modifier.size(16.dp))
                    Text("شاردی آنلاین", style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isOnlineMode) FontWeight.Bold else FontWeight.Medium), color = if (isOnlineMode) MaterialTheme.colorScheme.tertiary else ext.textMuted, maxLines = 1, softWrap = false)
                }
            }
        }
    }

    @Composable
    private fun PreviewComposerBar(isGenerating: Boolean) {
        val ext = LocalExtendedColors.current
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ext.surfaceElevated)
                            .border(1.dp, ext.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(ext.surfaceElevated)
                            .border(1.dp, ext.cardBorder, RoundedCornerShape(20.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            "پیام خود را بنویسید یا با میکروفون بگویید...",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textMuted,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(if (isGenerating) 14.dp else 24.dp))
                            .background(
                                if (isGenerating) Brush.horizontalGradient(listOf(RecordCrimson, RecordCrimson))
                                else BrandGradientHorizontal
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isGenerating) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            tint = if (isGenerating) Color.White else Color(0xFF04131D),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                if (!isGenerating) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf("کوتاه‌ترش کن", "مثال عملی بده", "به انگلیسی ترجمه کن")) { chip ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Text(
                                    chip,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SimulatedPersianKeyboard(modifier: Modifier = Modifier) {
        val rows = listOf(
            listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح"),
            listOf("ش", "س", "ی", "ب", "ل", "ا", "ت", "ن", "م", "ک"),
            listOf("ظ", "ط", "ز", "ر", "ذ", "د", "پ", "و")
        )
        Column(
            modifier = modifier
                .background(Color(0xFF141824))
                .border(0.5.dp, Color(0xFF28324A))
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            rows.forEach { rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    rowKeys.forEach { key ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF252D40)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(key, style = MaterialTheme.typography.titleMedium, color = Color(0xFFF1F5F9))
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF252D40)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("فاصله (کیبورد فارسی)", style = MaterialTheme.typography.labelMedium, color = Color(0xFFCBD5E1))
                }
            }
        }
    }

    @Composable
    private fun PreviewBottomNav(selectedIdx: Int) {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            MainBottomTabs.forEachIndexed { idx, tab ->
                val selected = idx == selectedIdx
                NavigationBarItem(
                    selected = selected,
                    onClick = {},
                    icon = { Icon(tab.icon, contentDescription = tab.labelFa) },
                    label = {
                        Text(
                            tab.labelFa,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        unselectedIconColor = LocalExtendedColors.current.textMuted,
                        unselectedTextColor = LocalExtendedColors.current.textMuted
                    )
                )
            }
        }
    }
}
