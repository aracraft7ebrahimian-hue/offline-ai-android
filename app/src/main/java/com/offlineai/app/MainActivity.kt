package com.offlineai.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.ui.navigation.NavRoutes
import com.offlineai.app.ui.navigation.OfflineAiRoot
import com.offlineai.app.ui.theme.OfflineAiTheme
import com.offlineai.app.widget.ShardyWidgetHelper

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge()

        appContainer = (application as OfflineAiApp).container
        handleWidgetIntent(intent)

        setContent {
            val prefs by appContainer.preferencesRepository.preferencesFlow
                .collectAsState(initial = UserPreferences())

            LaunchedEffect(prefs.themeMode) {
                if (prefs.themeMode.isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    )
                }
            }

            OfflineAiTheme(
                themeMode = prefs.themeMode,
                colorPalette = prefs.colorPalette,
                designStyle = prefs.designStyle,
                glassMaterial = prefs.glassMaterial,
                actionControlShape = prefs.actionControlShape,
                bentoCornerStyle = prefs.bentoCornerStyle,
                bentoDensityMode = prefs.bentoDensityMode,
                uiLanguage = prefs.uiLanguage
            ) {
                OfflineAiRoot(
                    container = appContainer,
                    outputFontSizeSp = prefs.outputFontSizeSp
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent == null) return
        val target = intent.getStringExtra(ShardyWidgetHelper.EXTRA_TARGET_ROUTE)
        if (!target.isNullOrBlank()) {
            val autoPlay = intent.getBooleanExtra("shardy_tts_autoplay", false)
            val ttsText = intent.getStringExtra("shardy_tts_text")
            if (!ttsText.isNullOrBlank()) {
                appContainer.pendingTtsText.value = ttsText
                appContainer.pendingTtsAutoPlay.value = autoPlay
                intent.removeExtra("shardy_tts_text")
                intent.removeExtra("shardy_tts_autoplay")
            }
            appContainer.pendingDeepLinkRoute.value = target
            intent.removeExtra(ShardyWidgetHelper.EXTRA_TARGET_ROUTE)
            return
        }

        // Handle Android Share Sheet (ACTION_SEND) and text-selection popup (ACTION_PROCESS_TEXT)
        val sharedText = when (intent.action) {
            Intent.ACTION_SEND -> if (intent.type == "text/plain") intent.getStringExtra(Intent.EXTRA_TEXT) else null
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            else -> null
        }?.trim()

        if (!sharedText.isNullOrEmpty()) {
            appContainer.pendingTtsText.value = sharedText
            appContainer.pendingTtsAutoPlay.value = true
            appContainer.pendingDeepLinkRoute.value = NavRoutes.TTS
            intent.action = Intent.ACTION_MAIN
            intent.removeExtra(Intent.EXTRA_TEXT)
            intent.removeExtra(Intent.EXTRA_PROCESS_TEXT)
        }
    }
}
