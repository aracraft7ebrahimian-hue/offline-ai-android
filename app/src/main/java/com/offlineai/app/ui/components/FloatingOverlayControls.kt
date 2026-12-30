package com.offlineai.app.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.offlineai.app.R
import com.offlineai.app.floating.FloatingDeliveryMode
import com.offlineai.app.floating.FloatingVisibilityMode
import com.offlineai.app.floating.FloatingVoiceService
import com.offlineai.app.floating.ShardyTextInsertAccessibilityService
import com.offlineai.app.model.ModelManager
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning

/**
 * Clean, zero-clipping card to toggle Shardy's Wispr-Flow-style Floating Voice-to-Text icon ON/OFF
 * from both HomeScreen and SettingsScreen with plain Persian Overlay & Microphone permission dialogs.
 */
@Composable
fun FloatingVoiceToggleCard(
    modelManager: ModelManager,
    deliveryMode: FloatingDeliveryMode = FloatingDeliveryMode.DIRECT_INSERT,
    visibilityMode: FloatingVisibilityMode = FloatingVisibilityMode.ONLY_WHEN_TYPING,
    onOpenModels: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = LocalExtendedColors.current
    val isRunning by FloatingVoiceService.isRunningFlow.collectAsState()
    val isHidden by FloatingVoiceService.isIconHiddenFlow.collectAsState()
    val isA11yConnected by ShardyTextInsertAccessibilityService.isConnectedFlow.collectAsState()

    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var showMicPermissionDialog by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            tryEnableOverlay(
                context = context,
                modelManager = modelManager,
                onNeedOverlay = { showOverlayPermissionDialog = true },
                onNeedMic = { showMicPermissionDialog = true },
                onNeedModel = {
                    onShowMessage("برای آیکون شناور ابتدا مدل تبدیل صدا به متن را از صفحه مدل‌ها دانلود کنید.")
                    onOpenModels()
                },
                onStarted = { onShowMessage("آیکون شناور شاردی فعال شد.") }
            )
        } else {
            showMicPermissionDialog = true
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            tryEnableOverlay(
                context = context,
                modelManager = modelManager,
                onNeedOverlay = { showOverlayPermissionDialog = true },
                onNeedMic = { showMicPermissionDialog = true },
                onNeedModel = {
                    onShowMessage("برای آیکون شناور ابتدا مدل تبدیل صدا به متن را از صفحه مدل‌ها دانلود کنید.")
                    onOpenModels()
                },
                onStarted = { onShowMessage("آیکون شناور شاردی فعال شد.") }
            )
        }
    }

    ModernCard(
        modifier = modifier,
        highlightBorder = isRunning,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.shardy_logo_circle),
                        contentDescription = "آیکون شناور شاردی",
                        modifier = Modifier.size(36.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                val strings = com.offlineai.app.core.i18n.shardyStrings()
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.floatingTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = when {
                                isRunning && isHidden -> strings.floatingHidden
                                isRunning -> strings.floatingOn
                                else -> strings.floatingOff
                            },
                            containerColor = if (isRunning) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.15f),
                            contentColor = if (isRunning) extended.statusSuccessText else extended.statusWarningText
                        )
                        val modeLabel = when {
                            visibilityMode == FloatingVisibilityMode.ONLY_WHEN_TYPING -> strings.floatingOnlyTyping
                            deliveryMode == FloatingDeliveryMode.DIRECT_INSERT && isA11yConnected -> "درج مستقیم"
                            else -> strings.floatingAlways
                        }
                        StatusPill(
                            text = modeLabel,
                            containerColor = extended.surfaceElevated,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = isRunning,
                    onCheckedChange = { enable ->
                        if (!enable) {
                            FloatingVoiceService.stopOverlay(context)
                            onShowMessage("آیکون شناور شاردی خاموش شد.")
                        } else {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                tryEnableOverlay(
                                    context = context,
                                    modelManager = modelManager,
                                    onNeedOverlay = { showOverlayPermissionDialog = true },
                                    onNeedMic = { showMicPermissionDialog = true },
                                    onNeedModel = {
                                        onShowMessage("برای آیکون شناور ابتدا بسته تبدیل صدا به متن را از صفحه مدل‌ها دانلود کنید.")
                                        onOpenModels()
                                    },
                                    onStarted = { onShowMessage("آیکون شناور شاردی فعال شد.") }
                                )
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            // Full readable localized description (never truncated or hidden under Switch!)
            val descStrings = com.offlineai.app.core.i18n.shardyStrings()
            Text(
                text = descStrings.floatingSub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isRunning && isHidden) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { FloatingVoiceService.showIcon(context) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("نمایش دوباره آیکون", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }

    if (showOverlayPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showOverlayPermissionDialog = false },
            title = { Text("اجازه نمایش روی برنامه‌های دیگر") },
            text = {
                Text(
                    "برای نمایش آیکون شناور شاردی روی پیام‌رسان‌ها و سایر برنامه‌ها، اجازه «نمایش روی برنامه‌های دیگر» را در تنظیمات گوشی فعال کنید و سپس به شاردی برگردید."
                )
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        showOverlayPermissionDialog = false
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("رفتن به تنظیمات") }
            },
            dismissButton = {
                androidx.compose.material3.OutlinedButton(
                    onClick = { showOverlayPermissionDialog = false },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("انصراف") }
            }
        )
    }

    if (showMicPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showMicPermissionDialog = false },
            title = { Text("اجازه میکروفون لازم است") },
            text = {
                Text(
                    "آیکون شناور برای تبدیل صدای فارسی به متن به‌صورت آفلاین به دسترسی میکروفون نیاز دارد. هیچ صدایی از گوشی خارج نمی‌شود."
                )
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        showMicPermissionDialog = false
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("تنظیمات برنامه") }
            },
            dismissButton = {
                androidx.compose.material3.OutlinedButton(
                    onClick = { showMicPermissionDialog = false },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("بستن") }
            }
        )
    }
}

private fun tryEnableOverlay(
    context: Context,
    modelManager: ModelManager,
    onNeedOverlay: () -> Unit,
    onNeedMic: () -> Unit,
    onNeedModel: () -> Unit,
    onStarted: () -> Unit
) {
    if (!modelManager.areAsrModelsReady()) {
        onNeedModel()
        return
    }
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
        onNeedMic()
        return
    }
    if (!Settings.canDrawOverlays(context)) {
        onNeedOverlay()
        return
    }
    FloatingVoiceService.startOverlay(context)
    onStarted()
}
