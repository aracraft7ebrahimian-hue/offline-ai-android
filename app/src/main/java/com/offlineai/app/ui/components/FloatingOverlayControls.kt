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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.offlineai.app.floating.FloatingVoiceService
import com.offlineai.app.model.ModelManager
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.StatusSuccess
import com.offlineai.app.ui.theme.StatusWarning

/**
 * Reusable card to turn Shardy's Floating Voice-to-Text icon ON/OFF from both HomeScreen
 * and SettingsScreen, with plain Persian overlay & microphone permission guidance.
 */
@Composable
fun FloatingVoiceToggleCard(
    modelManager: ModelManager,
    onOpenModels: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isRunning by FloatingVoiceService.isRunningFlow.collectAsState()
    val isHidden by FloatingVoiceService.isIconHiddenFlow.collectAsState()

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
        // Even if notifications are denied, overlay still works; proceed with mic/overlay check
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
                    onShowMessage("برای آیکون شناور ابتدا مدل تبدیل صدا به متن را دانلود کنید.")
                    onOpenModels()
                },
                onStarted = { onShowMessage("آیکون شناور شاردی فعال شد.") }
            )
        }
    }

    ModernCard(modifier = modifier, contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(BrandCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureInPictureAlt,
                            contentDescription = null,
                            tint = BrandCyan,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("آیکون شناور صدا به متن", style = MaterialTheme.typography.titleMedium)
                            StatusPill(
                                text = when {
                                    isRunning && isHidden -> "موقت پنهان"
                                    isRunning -> "فعال"
                                    else -> "خاموش"
                                },
                                containerColor = if (isRunning) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.14f),
                                contentColor = if (isRunning) StatusSuccess else StatusWarning
                            )
                        }
                        Text(
                            "روی همه برنامه‌ها ضربه بزنید، صحبت کنید و متن خودکار کپی شود • آفلاین و بدون مصرف باتری در حالت عادی",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                        onShowMessage("برای آیکون شناور ابتدا مدل تبدیل صدا به متن را دانلود کنید.")
                                        onOpenModels()
                                    },
                                    onStarted = { onShowMessage("آیکون شناور شاردی فعال شد.") }
                                )
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = BrandTurquoise
                    )
                )
            }

            if (isRunning && isHidden) {
                OutlinedButton(
                    onClick = { FloatingVoiceService.showIcon(context) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("نمایش دوباره آیکون شناور")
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
                    "برای اینکه آیکون شناور شاردی روی پیام‌رسان‌ها و سایر برنامه‌ها دیده شود، باید اجازه «نمایش روی برنامه‌های دیگر» را در تنظیمات گوشی فعال کنید. پس از فعال کردن، به شاردی برگردید و کلید را روشن کنید."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showOverlayPermissionDialog = false
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    }
                ) { Text("رفتن به تنظیمات") }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayPermissionDialog = false }) { Text("انصراف") }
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
                TextButton(
                    onClick = {
                        showMicPermissionDialog = false
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    }
                ) { Text("تنظیمات برنامه") }
            },
            dismissButton = {
                TextButton(onClick = { showMicPermissionDialog = false }) { Text("بستن") }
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
