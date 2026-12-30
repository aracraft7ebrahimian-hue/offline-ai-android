package com.offlineai.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

object NavRoutes {
    const val HOME = "home"
    const val CHAT = "chat?sessionId={sessionId}&mode={mode}"
    const val CHAT_TAB_ROUTE = "chat?sessionId=-1&mode=OFFLINE"
    const val AGENT = "agent"
    const val HISTORY = "history"
    const val SETTINGS = "settings"

    // Dedicated Feature & Tool Routes
    const val RECORD = "record"
    const val FILE = "file"
    const val TRANSLATE = "translate"
    const val TEXT_TOOLS = "text_tools"
    const val SUBTITLE = "subtitle"
    const val SMART_NOTE = "smart_note"
    const val OCR = "ocr"
    const val TTS = "tts"
    const val SEMANTIC_SEARCH = "semantic_search"
    const val MINECRAFT_SKIN = "minecraft_skin"
    const val VOICE_LEXICON = "voice_lexicon"
    const val MODELS = "models"
    const val MONITOR = "monitor"
    const val TOKEN_SETUP = "token_setup"
    const val ABOUT = "about"
    const val RESULT = "result/{id}"

    fun result(id: Long): String = "result/$id"

    fun chat(sessionId: Long? = null, mode: String = "OFFLINE"): String {
        val id = sessionId?.takeIf { it > 0L } ?: -1L
        return "chat?sessionId=$id&mode=$mode"
    }
}

data class BottomTab(
    val routePattern: String,
    val navigateRoute: String,
    val labelFa: String,
    val icon: ImageVector
) {
    fun localizedLabel(strings: com.offlineai.app.core.i18n.ShardyStrings): String = when (routePattern) {
        NavRoutes.HOME -> strings.navHome
        NavRoutes.CHAT -> strings.navChat
        NavRoutes.AGENT -> strings.navAgent
        NavRoutes.HISTORY -> strings.navHistory
        NavRoutes.SETTINGS -> strings.navSettings
        else -> labelFa
    }
}

/** Exact 5 bottom navigation tabs for Shardy. */
val MainBottomTabs = listOf(
    BottomTab(NavRoutes.HOME, NavRoutes.HOME, "خانه", Icons.Outlined.Home),
    BottomTab(NavRoutes.CHAT, NavRoutes.CHAT_TAB_ROUTE, "چت", Icons.Outlined.Forum),
    BottomTab(NavRoutes.AGENT, NavRoutes.AGENT, "ایجنت", Icons.Outlined.AutoAwesome),
    BottomTab(NavRoutes.HISTORY, NavRoutes.HISTORY, "تاریخچه", Icons.Outlined.History),
    BottomTab(NavRoutes.SETTINGS, NavRoutes.SETTINGS, "تنظیمات", Icons.Outlined.Settings)
)
