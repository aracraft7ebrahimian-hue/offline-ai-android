package com.offlineai.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.offlineai.app.MainActivity
import com.offlineai.app.R
import com.offlineai.app.core.storage.ShardyThemeMode

object ShardyWidgetHelper {
    const val EXTRA_TARGET_ROUTE = "shardy_widget_target_route"
    const val ROUTE_QUICK_NOTE = "smart_note"
    const val ROUTE_QUICK_CHAT = "chat?sessionId=-1"

    fun updateAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val smallIds = manager.getAppWidgetIds(ComponentName(context, ShardySmallWidgetProvider::class.java))
        for (id in smallIds) {
            updateWidget(context, manager, id, isMedium = false)
        }
        val mediumIds = manager.getAppWidgetIds(ComponentName(context, ShardyMediumWidgetProvider::class.java))
        for (id in mediumIds) {
            updateWidget(context, manager, id, isMedium = true)
        }
    }

    internal fun updateWidget(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        isMedium: Boolean
    ) {
        val prefs = context.getSharedPreferences("shardy_widget_prefs", Context.MODE_PRIVATE)
        val mode = ShardyThemeMode.fromId(prefs.getString("theme_mode", ShardyThemeMode.NAVY_DARK.id))

        val layoutRes = if (isMedium) R.layout.widget_shardy_medium else R.layout.widget_shardy_small
        val views = RemoteViews(context.packageName, layoutRes)

        val (bgDrawable, primaryTextColor, secondaryTextColor) = when (mode) {
            ShardyThemeMode.NAVY_DARK -> Triple(R.drawable.widget_bg_navy, Color.parseColor("#F4F7FE"), Color.parseColor("#A0B0CE"))
            ShardyThemeMode.AMOLED_DARK -> Triple(R.drawable.widget_bg_amoled, Color.parseColor("#F7F5FF"), Color.parseColor("#B3AAC9"))
            ShardyThemeMode.CLEAN_LIGHT -> Triple(R.drawable.widget_bg_light, Color.parseColor("#0B1726"), Color.parseColor("#425469"))
            ShardyThemeMode.WARM_CREAM -> Triple(R.drawable.widget_bg_cream, Color.parseColor("#231B2E"), Color.parseColor("#5A4E69"))
        }

        views.setInt(R.id.widget_root, "setBackgroundResource", bgDrawable)
        if (isMedium) {
            views.setTextColor(R.id.widget_title, primaryTextColor)
            views.setTextColor(R.id.widget_subtitle, secondaryTextColor)
        }

        val noteIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_ROUTE, ROUTE_QUICK_NOTE)
        }
        val notePending = PendingIntent.getActivity(
            context,
            appWidgetId * 10 + 1,
            noteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_note, notePending)

        val chatIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_ROUTE, ROUTE_QUICK_CHAT)
        }
        val chatPending = PendingIntent.getActivity(
            context,
            appWidgetId * 10 + 2,
            chatIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_chat, chatPending)

        manager.updateAppWidget(appWidgetId, views)
    }
}

class ShardySmallWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            ShardyWidgetHelper.updateWidget(context, appWidgetManager, id, isMedium = false)
        }
    }
}

class ShardyMediumWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            ShardyWidgetHelper.updateWidget(context, appWidgetManager, id, isMedium = true)
        }
    }
}
