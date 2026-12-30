package com.offlineai.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

object NavRoutes {
    const val HOME = "home"
    const val RECORD = "record"
    const val FILE = "file"
    const val CHAT = "chat?sessionId={sessionId}"
    const val RESULT = "result/{id}"
    const val HISTORY = "history"
    const val MODELS = "models"
    const val SETTINGS = "settings"

    fun result(id: Long): String = "result/$id"
    fun chat(sessionId: Long? = null): String =
        if (sessionId != null && sessionId > 0L) "chat?sessionId=$sessionId" else "chat?sessionId=-1"
}

data class BottomTab(
    val route: String,
    val labelFa: String,
    val icon: ImageVector
)

val MainBottomTabs = listOf(
    BottomTab(NavRoutes.HOME, "خانه", Icons.Outlined.Home),
    BottomTab(NavRoutes.HISTORY, "تاریخچه", Icons.Outlined.History),
    BottomTab(NavRoutes.MODELS, "مدل‌ها", Icons.Outlined.Memory),
    BottomTab(NavRoutes.SETTINGS, "تنظیمات", Icons.Outlined.Settings)
)
