package com.offlineai.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.ui.navigation.OfflineAiRoot
import com.offlineai.app.ui.theme.OfflineAiTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as OfflineAiApp).container

        setContent {
            val prefs by appContainer.preferencesRepository.preferencesFlow
                .collectAsState(initial = UserPreferences())

            LaunchedEffect(prefs.isDarkTheme) {
                if (prefs.isDarkTheme) {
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

            OfflineAiTheme(darkTheme = prefs.isDarkTheme) {
                OfflineAiRoot(
                    container = appContainer,
                    outputFontSizeSp = prefs.outputFontSizeSp
                )
            }
        }
    }
}
