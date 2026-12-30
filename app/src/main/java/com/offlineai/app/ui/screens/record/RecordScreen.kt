package com.offlineai.app.ui.screens.record

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.offlineai.app.ui.theme.ShardyMorphLoadingIndicator
import com.offlineai.app.ui.theme.ShardySprings
import com.offlineai.app.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.ModelStatus
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import com.offlineai.app.ui.components.AsrModelsSetupCard
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.LiveWaveformVisualizer
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandTurquoise
import com.offlineai.app.ui.theme.BrandViolet
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.RecordCrimson
import com.offlineai.app.ui.theme.StatusError
import com.offlineai.app.ui.theme.StatusWarning

@Composable
fun RecordScreen(
    modelManager: ModelManager,
    connectivityObserver: ConnectivityObserver,
    engine: TinyAsrEngine,
    audioRecorder: AudioRecorder,
    historyRepository: HistoryRepository,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenResult: (Long) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val vm: RecordViewModel = viewModel(
        factory = RecordViewModel.Factory(engine, audioRecorder, historyRepository)
    )
    val uiState by vm.uiState.collectAsState()
    val modelStatuses by modelManager.statuses.collectAsState()
    val isOnline by connectivityObserver.observeOnline().collectAsState(initial = connectivityObserver.isOnline())
    val isAsrReady = modelStatuses[PersianAsrModelModule.id] is ModelStatus.Ready &&
        modelStatuses[SileroVadModelModule.id] is ModelStatus.Ready

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (!granted) {
            permissionDeniedOnce = true
        } else if (isAsrReady) {
            vm.startRecording()
        }
    }

    // Re-check permission when user returns from system Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.savedResultId) {
        val id = uiState.savedResultId ?: return@LaunchedEffect
        vm.consumeSavedResult()
        onOpenResult(id)
    }

    val transcriptScroll = rememberScrollState()
    LaunchedEffect(uiState.committedText, uiState.partialOpenText, uiState.partialTailText) {
        transcriptScroll.animateScrollTo(transcriptScroll.maxValue)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "ضبط زنده",
            subtitle = "تبدیل هم‌زمان صدای فارسی به متن (کاملاً آفلاین)",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!isAsrReady) {
                AsrModelsSetupCard(
                    statuses = modelStatuses,
                    isOnline = isOnline,
                    onDownloadAll = { modelManager.downloadAllAsrModels() },
                    onPauseAll = {
                        modelManager.pauseDownload(PersianAsrModelModule.id)
                        modelManager.pauseDownload(SileroVadModelModule.id)
                    },
                    onOpenModels = onOpenModels
                )
            }

            if (!hasMicPermission && permissionDeniedOnce) {
                MicrophonePermissionCard(
                    onRequestAgain = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onOpenSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    }
                )
            }

            if (uiState.errorMessage != null) {
                ModernCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = uiState.errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalExtendedColors.current.statusErrorText
                    )
                }
            }

            // Timer + Live Status
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val (statusText, statusColor) = when (uiState.phase) {
                    RecordPhase.IDLE -> "آماده ضبط" to MaterialTheme.colorScheme.onSurfaceVariant
                    RecordPhase.PREPARING_MODEL -> "در حال آماده‌سازی مدل روی دستگاه..." to BrandCyan
                    RecordPhase.RECORDING -> "در حال گوش دادن..." to BrandTurquoise
                    RecordPhase.PAUSED -> "ضبط متوقف شده" to StatusWarning
                    RecordPhase.FINALIZING -> "در حال نهایی‌سازی متن..." to BrandViolet
                }
                StatusPill(
                    text = statusText,
                    containerColor = statusColor.copy(alpha = 0.16f),
                    contentColor = statusColor
                )
                if (uiState.phase != RecordPhase.IDLE) {
                    Text(
                        text = PersianFormat.durationSeconds(uiState.elapsedSeconds),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Big Centered Circular Record Button with Animated Pulse Halo
            RecordMainButton(
                phase = uiState.phase,
                enabled = isAsrReady,
                onClick = {
                    when (uiState.phase) {
                        RecordPhase.IDLE -> {
                            vm.clearError()
                            if (hasMicPermission) {
                                vm.startRecording()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        RecordPhase.RECORDING, RecordPhase.PAUSED -> vm.finishRecording()
                        else -> Unit
                    }
                }
            )

            // Live Waveform Visualizer
            LiveWaveformVisualizer(
                amplitudes = uiState.amplitudes,
                isActive = uiState.phase == RecordPhase.RECORDING
            )

            // Pause / Resume & Finish Controls
            AnimatedVisibility(
                visible = uiState.phase == RecordPhase.RECORDING || uiState.phase == RecordPhase.PAUSED,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { vm.togglePauseResume() },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        val isPaused = uiState.phase == RecordPhase.PAUSED
                        Icon(
                            imageVector = if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPaused) "ادامه ضبط" else "توقف موقت")
                    }

                    GradientActionButton(
                        text = "پایان و نتیجه",
                        icon = Icons.Outlined.Check,
                        onClick = { vm.finishRecording() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Live Streaming Transcript Panel
            ModernCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(18.dp)
            ) {
                val hasAnyText = uiState.committedText.isNotEmpty() ||
                    uiState.partialOpenText.isNotEmpty() ||
                    uiState.partialTailText.isNotEmpty()

                if (!hasAnyText) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                !isAsrReady -> "پس از دانلود مدل گفتار فارسی، متن صحبت شما هم‌زمان اینجا نمایش داده می‌شود."
                                uiState.phase == RecordPhase.RECORDING -> "شروع به صحبت کنید... متن فارسی به‌صورت زنده اینجا ظاهر می‌شود."
                                else -> "دکمه ضبط را بزنید تا گفتار شما به‌صورت آفلاین به متن فارسی تبدیل شود."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalExtendedColors.current.textMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(transcriptScroll)
                    ) {
                        val liveAnnotated = buildAnnotatedString {
                            if (uiState.committedText.isNotEmpty()) {
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface)) {
                                    append(uiState.committedText)
                                }
                            }
                            if (uiState.partialOpenText.isNotEmpty()) {
                                if (length > 0) append(" ")
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                                    append(uiState.partialOpenText)
                                }
                            }
                            if (uiState.partialTailText.isNotEmpty()) {
                                if (length > 0) append(" ")
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                    append(uiState.partialTailText)
                                }
                            }
                        }
                        Text(
                            text = liveAnnotated,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = outputFontSizeSp.sp,
                                lineHeight = (outputFontSizeSp * 1.7f).sp
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun RecordMainButton(
    phase: RecordPhase,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val isRecording = phase == RecordPhase.RECORDING
    val isBusy = phase == RecordPhase.PREPARING_MODEL || phase == RecordPhase.FINALIZING
    val reduceMotion = rememberReduceMotion()

    var pulseExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(isRecording, reduceMotion) {
        if (!isRecording || reduceMotion) {
            pulseExpanded = false
            return@LaunchedEffect
        }
        while (true) {
            pulseExpanded = !pulseExpanded
            delay(650L)
        }
    }
    val pulseScale by animateFloatAsState(
        targetValue = if (pulseExpanded) 1.24f else 1.0f,
        animationSpec = ShardySprings.spatialSlow(reduceMotion),
        label = "pulse_scale"
    )
    val buttonScale by animateFloatAsState(
        targetValue = if (isRecording) 1.04f else 1f,
        animationSpec = ShardySprings.spatialDefault(reduceMotion),
        label = "btn_scale"
    )
    val buttonCorner by animateDpAsState(
        targetValue = if (isRecording) 28.dp else 52.dp,
        animationSpec = ShardySprings.spatialDefault(reduceMotion),
        label = "record_shape_morph"
    )

    Box(
        modifier = Modifier.size(144.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isRecording) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                RecordCrimson.copy(alpha = 0.32f),
                                BrandViolet.copy(alpha = 0.05f),
                                Color.Transparent
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                BrandTurquoise.copy(alpha = 0.4f),
                                BrandViolet.copy(alpha = 0.4f)
                            )
                        ),
                        shape = CircleShape
                    )
            )
        }

        val innerBrush = when {
            !enabled -> Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.surfaceVariant
                )
            )
            isRecording -> Brush.linearGradient(listOf(RecordCrimson, BrandViolet))
            phase == RecordPhase.PAUSED -> Brush.linearGradient(listOf(StatusWarning, BrandViolet))
            else -> Brush.linearGradient(listOf(BrandTurquoise, BrandCyan, BrandViolet))
        }

        Box(
            modifier = Modifier
                .size(104.dp)
                .scale(buttonScale)
                .clip(RoundedCornerShape(buttonCorner))
                .background(innerBrush)
                .clickable(enabled = enabled && !isBusy, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (isBusy) {
                ShardyMorphLoadingIndicator(
                    size = 36.dp,
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = when (phase) {
                        RecordPhase.RECORDING, RecordPhase.PAUSED -> Icons.Outlined.Stop
                        else -> Icons.Outlined.Mic
                    },
                    contentDescription = if (isRecording) "توقف ضبط" else "شروع ضبط",
                    tint = if (isRecording || phase == RecordPhase.PAUSED) Color.White else Color(0xFF04131D),
                    modifier = Modifier.size(44.dp)
                )
            }
        }
    }
}

@Composable
private fun MicrophonePermissionCard(
    onRequestAgain: () -> Unit,
    onOpenSettings: () -> Unit
) {
    ModernCard(highlightBorder = true) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.MicOff,
                    contentDescription = null,
                    tint = StatusWarning,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "دسترسی میکروفون داده نشده است",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "برای تبدیل صدای زنده به متن، برنامه به اجازه میکروفون نیاز دارد. صدای شما فقط روی خود گوشی پردازش می‌شود و هیچ‌جا ارسال نمی‌شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GradientActionButton(
                    text = "رفتن به تنظیمات",
                    icon = Icons.Outlined.Settings,
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onRequestAgain,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("تلاش مجدد")
                }
            }
        }
    }
}
