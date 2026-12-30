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

            OfflineAiTheme(themeMode = prefs.themeMode) {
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
        val target = intent?.getStringExtra(ShardyWidgetHelper.EXTRA_TARGET_ROUTE)
        if (!target.isNullOrBlank()) {
            appContainer.pendingDeepLinkRoute.value = target
            intent.removeExtra(ShardyWidgetHelper.EXTRA_TARGET_ROUTE)
        }
    }
}
