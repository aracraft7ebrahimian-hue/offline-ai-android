package com.offlineai.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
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
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.offlineai.app.core.storage.ShardyThemeMode
import com.offlineai.app.ui.components.LiveWaveformVisualizer
import com.offlineai.app.ui.navigation.MainBottomTabs
import com.offlineai.app.ui.screens.home.HomeScreen
import com.offlineai.app.ui.screens.settings.SettingsScreen
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.OfflineAiTheme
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

/**
 * Real headless Robolectric + Compose Native Graphics visual screenshot tests.
 * Renders actual Compose UI trees at phone dimensions (412x915dp, xxhdpi) to PNG files
 * so layout alignment, single-line Persian pills, RTL sliders, themes, and floating overlay
 * can be visually verified directly in this build environment.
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

    private fun saveRootScreenshot(fileName: String) {
        composeRule.waitForIdle()
        var captured: Bitmap? = null
        composeRule.runOnUiThread {
            val view = composeRule.activity.window.decorView.rootView
            val w = view.width.coerceAtLeast(1080)
            val h = view.height.coerceAtLeast(2400)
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
    fun renderHomeScreenDarkScreenshot() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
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
        saveRootScreenshot("01_shardy_home_dark.png")
    }

    @Test
    fun renderSettingsDarkAndLightScreenshots() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container

        runBlocking { c.preferencesRepository.setThemeMode(ShardyThemeMode.NAVY_DARK) }
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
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
        saveRootScreenshot("02_shardy_settings_dark.png")
    }

    @Test
    fun renderSettingsLightScreenshot() {
        val app = ApplicationProvider.getApplicationContext<OfflineAiApp>()
        val c = app.container

        runBlocking { c.preferencesRepository.setThemeMode(ShardyThemeMode.CLEAN_LIGHT) }
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.CLEAN_LIGHT) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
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
        saveRootScreenshot("03_shardy_settings_light.png")
    }

    @Test
    fun renderChatScreenPreviewScreenshot() {
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = { PreviewBottomNav(selectedIdx = 1) }
                ) { pad ->
                    val ext = LocalExtendedColors.current
                    Column(
                        modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("شاردی آنلاین", style = MaterialTheme.typography.headlineSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ext.surfaceElevated).padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = ext.textMuted, modifier = Modifier.size(16.dp))
                                    Text("شاردی آفلاین", style = MaterialTheme.typography.labelMedium, color = ext.textMuted)
                                }
                            }
                            Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.Language, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(16.dp))
                                    Text("شاردی آنلاین", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = BrandViolet)
                                }
                            }
                        }

                        // Jalali day separator
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("۹ دی ۱۴۰۵", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }

                        // User bubble
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Brush.horizontalGradient(listOf(BrandTurquoise, BrandCyan)))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text("سلام شاردی! یک برنامه سه‌روزه کوتاه برای یادگیری کاتلین بنویس.", color = Color(0xFF04121F), style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        // Shardy assistant bubble
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, ext.cardBorder, RoundedCornerShape(18.dp))
                                    .padding(14.dp)
                            ) {
                                Text(
                                    "سلام! این برنامه فشرده ۳ روزه برای شروع کاتلین:\n• روز ۱: متغیرها، توابع، Null Safety و کلاس‌ها\n• روز ۲: کالکشن‌ها، لامبدا و Coroutines\n• روز ۳: ساخت یک صفحه ساده با Jetpack Compose",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        // Composer bar with Mic + Send
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface).border(1.dp, ext.cardBorder, RoundedCornerShape(18.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Mic, contentDescription = null, tint = BrandTurquoise)
                            Text("پیام خود را بنویسید...", color = ext.textMuted, modifier = Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = BrandCyan)
                        }
                    }
                }
            }
        }
        saveRootScreenshot("04_shardy_chat_online.png")
    }

    @Test
    fun renderFloatingOverlayAndDirectInsertScreenshot() {
        composeRule.setContent {
            OfflineAiTheme(themeMode = ShardyThemeMode.NAVY_DARK) {
                // Simulated third-party messaging app background + Shardy transparent floating icon + live bubble with "قطع و درج"
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xFF0E1621))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Simulated host messaging app top bar
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF17212B)).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("پیام‌رسان نمونه (برنامه دیگر)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }

                        // Simulated Floating Overlay: Live Recording Bubble + Pure Transparent Circular Shardy Logo (NO square box!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Live text bubble with waveform & clear "قطع و درج" / "قطع و کپی" buttons
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xF50B162C))
                                    .border(1.dp, BrandTurquoise.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    "سلام! فایل گزارش را آماده کردم و تا ده دقیقه دیگر می‌فرستم.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFF8FAFC)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Brush.horizontalGradient(listOf(BrandTurquoise, BrandCyan)))
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("قطع و درج", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF04121F))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0x22EF4444))
                                            .border(1.dp, Color(0x55EF4444), RoundedCornerShape(12.dp))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("لغو", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF87171))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Pure transparent circular Shardy logo with pulse ring (ZERO dark square!)
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(BrandTurquoise.copy(alpha = 0.2f))
                                    .border(2.5.dp, BrandTurquoise, CircleShape)
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.shardy_logo_circle),
                                    contentDescription = "آیکون شناور شاردی",
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            }
                        }

                        // Host app text box showing Direct Text Insertion at cursor + Toast pill safely above bottom bar
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Brush.horizontalGradient(listOf(BrandTurquoise, BrandCyan)))
                                    .padding(horizontal = 18.dp, vertical = 9.dp)
                            ) {
                                Text("متن مستقیم درج شد", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF04121F))
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF17212B))
                                    .border(1.5.dp, BrandTurquoise, RoundedCornerShape(18.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "سلام! فایل گزارش را آماده کردم و تا ده دقیقه دیگر می‌فرستم.|",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = BrandCyan)
                            }
                        }
                    }
                }
            }
        }
        saveRootScreenshot("05_shardy_floating_direct_insert.png")
    }

    @Composable
    private fun PreviewBottomNav(selectedIdx: Int) {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            MainBottomTabs.forEachIndexed { idx, tab ->
                NavigationBarItem(
                    selected = idx == selectedIdx,
                    onClick = {},
                    icon = { Icon(tab.icon, contentDescription = tab.labelFa) },
                    label = { Text(tab.labelFa, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
                )
            }
        }
    }
}
