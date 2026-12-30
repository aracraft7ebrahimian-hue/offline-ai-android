package com.offlineai.app.ui.screens.token

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import com.offlineai.app.ui.components.ShardyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.offlineai.app.R
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.engine.chat.OnlineConnectionTestResult
import com.offlineai.app.engine.chat.ShardyOnlineClient
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusSuccess
import kotlinx.coroutines.launch

@Composable
fun TokenSetupScreen(
    tokenStore: SecureTokenStore,
    onlineClient: ShardyOnlineClient,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasSavedToken by tokenStore.hasTokenFlow.collectAsState()

    var tokenInput by remember { mutableStateOf(tokenStore.getToken().orEmpty()) }
    var endpointInput by remember { mutableStateOf(tokenStore.getEndpointUrl()) }
    var showToken by remember { mutableStateOf(false) }
    var showAdvancedEndpoint by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<OnlineConnectionTestResult?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val extended = LocalExtendedColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "توکن شاردی آنلاین",
            subtitle = "اتصال امن با توکن شخصی شما برای چت آنلاین",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Brand Logo + Status Header
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.shardy_logo),
                        contentDescription = "لوگوی Shardy",
                        modifier = Modifier
                            .size(74.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Text(
                        text = "اتصال به شاردی آنلاین",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    StatusPill(
                        text = if (hasSavedToken) "توکن ذخیره شده است" else "توکنی ثبت نشده است",
                        containerColor = if (hasSavedToken) StatusSuccess.copy(alpha = 0.16f) else extended.surfaceElevated,
                        contentColor = if (hasSavedToken) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Token Input Card
            item {
                ModernCard(highlightBorder = true, contentPadding = PaddingValues(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = "اگر توکن شخصی شاردی دارید اینجا وارد کنید؛ بدون توکن هم چت آنلاین آماده است:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = {
                                tokenInput = it
                                testResult = null
                            },
                            label = { Text("توکن شخصی شاردی") },
                            placeholder = { Text("توکن خود را اینجا بچسبانید...") },
                            singleLine = true,
                            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                            leadingIcon = {
                                Icon(Icons.Outlined.Key, contentDescription = null, tint = BrandCyan)
                            },
                            trailingIcon = {
                                Row {
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                            if (!clip.isNullOrBlank()) {
                                                tokenInput = clip.trim()
                                                testResult = null
                                                onShowMessage("توکن از حافظه چسبانده شد.")
                                            } else {
                                                onShowMessage("متنی در حافظه برای چسباندن نیست.")
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentPaste,
                                            contentDescription = "چسباندن توکن",
                                            tint = BrandCyan
                                        )
                                    }
                                    IconButton(onClick = { showToken = !showToken }) {
                                        Icon(
                                            imageVector = if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = if (showToken) "پنهان کردن" else "نمایش توکن"
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BrandCyan,
                                unfocusedBorderColor = extended.cardBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Optional expandable endpoint field
                        ShardyTextButton(
                            onClick = { showAdvancedEndpoint = !showAdvancedEndpoint },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (showAdvancedEndpoint) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("آدرس سرور شاردی (اختیاری)", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }

                        AnimatedVisibility(visible = showAdvancedEndpoint) {
                            OutlinedTextField(
                                value = endpointInput,
                                onValueChange = {
                                    endpointInput = it
                                    testResult = null
                                },
                                label = { Text("آدرس امن سرویس شاردی (HTTPS)") },
                                placeholder = { Text(AppConfig.DEFAULT_SHARDY_ONLINE_BASE_URL) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Test Connection Feedback
                        testResult?.let { res ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (res.success) StatusSuccess.copy(alpha = 0.14f)
                                        else StatusError.copy(alpha = 0.14f)
                                    )
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (res.success) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (res.success) StatusSuccess else StatusError,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = res.messageFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (res.success) StatusSuccess else StatusError
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (tokenInput.isBlank()) {
                                        testResult = OnlineConnectionTestResult(false, "ابتدا توکن خود را وارد کنید.")
                                        return@OutlinedButton
                                    }
                                    scope.launch {
                                        isTesting = true
                                        testResult = null
                                        testResult = onlineClient.testConnection(
                                            token = tokenInput,
                                            endpointBaseUrl = endpointInput
                                        )
                                        isTesting = false
                                    }
                                },
                                enabled = !isTesting && tokenInput.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                if (isTesting) {
                                    ShardyMorphLoadingIndicator(size = 20.dp)
                                } else {
                                    Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تست اتصال")
                                }
                            }

                            GradientActionButton(
                                text = "ذخیره امن توکن",
                                enabled = tokenInput.isNotBlank() && !isTesting,
                                onClick = {
                                    tokenStore.saveToken(tokenInput, endpointInput)
                                    onShowMessage("توکن شاردی به‌صورت رمزنگاری‌شده ذخیره شد.")
                                },
                                modifier = Modifier.weight(1.1f)
                            )
                        }

                        if (hasSavedToken) {
                            OutlinedButton(
                                onClick = { showDeleteDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حذف توکن ذخیره‌شده")
                            }
                        }
                    }
                }
            }

            // Security & Privacy Notice
            item {
                ModernCard(contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "نگهداری امن توکن روی گوشی شما",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "توکن شما با رمزنگاری سخت‌افزاری Android Keystore فقط در حافظه امن همین گوشی ذخیره می‌شود، هرگز در تاریخچه، گزارش خطا یا متن اشتراک‌گذاری دیده نمی‌شود و بخش آفلاین شاردی بدون توکن و بدون اینترنت به‌طور کامل کار می‌کند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Start
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("حذف توکن شاردی؟") },
            text = { Text("توکن ذخیره‌شده به‌طور کامل از حافظه امن گوشی پاک می‌شود. شاردی آفلاین همچنان بدون تغییر کار خواهد کرد.") },
            confirmButton = {
                ShardyTextButton(
                    onClick = {
                        showDeleteDialog = false
                        tokenStore.clearToken()
                        tokenInput = ""
                        testResult = null
                        onShowMessage("توکن شاردی به‌طور کامل حذف شد.")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) {
                    Text("حذف توکن")
                }
            },
            dismissButton = {
                ShardyTextButton(onClick = { showDeleteDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}
