package com.offlineai.app.floating

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.offlineai.app.core.storage.PreferencesRepository

/**
 * Automatically restores the Wispr Flow floating voice service after device reboot
 * or app update whenever the user had it enabled and Overlay permission is granted.
 */
class ShardyBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == ACTION_RESTART_FLOATING
        ) {
            val prefs = PreferencesRepository(context.applicationContext)
            if (prefs.isFloatingServiceEnabledSync() && Settings.canDrawOverlays(context)) {
                runCatching { FloatingVoiceService.startOverlay(context.applicationContext) }
            }
        }
    }

    companion object {
        const val ACTION_RESTART_FLOATING = "com.offlineai.app.floating.ACTION_RESTART"
    }
}
