package com.offlineai.app.ui.screens.tts

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlineai.app.core.format.PersianFormat
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.UserPreferences
import com.offlineai.app.engine.chat.AndroidTtsSpeaker
import com.offlineai.app.engine.chat.TtsPlaybackState
import com.offlineai.app.ui.components.GradientActionButton
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.StatusError
import kotlinx.coroutines.launch
import java.util.Locale
import com.offlineai.app.ui.theme.LocalExtendedColors

@Composable
fun TtsScreen(
    ttsSpeaker: AndroidTtsSpeaker,
    preferencesRepository: PreferencesRepository,
    initialText: String?,
    onTextConsumed: () -> Unit,
    outputFontSizeSp: Float,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val prefs by preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences())
    val playbackState by ttsSpeaker.playbackState.collectAsState()
    val progress by ttsSpeaker.progressFraction.collectAsState()

    var inputText by remember { mutableStateOf("") }

    LaunchedEffect(initialText) {
        if (!initialText.isNullOrBlank()) {
            inputText = initialText
            onTextConsumed()
        }
    }

    DisposableEffect(Unit) {
        onDispose { ttsSpeaker.stop() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "متن به صدای فارسی",
            subtitle = "پخش صوتی متن‌ها با کنترل سرعت، توقف و ادامه",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ModernCard(highlightBorder = playbackState == TtsPlaybackState.PLAYING) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            label = { Text("متن فارسی برای خواندن") },
                            placeholder = { Text("متن مورد نظر را بنویسید یا بچسبانید...") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = outputFontSizeSp.sp,
                                lineHeight = (outputFontSizeSp * 1.65f).sp
                            ),
                            minLines = 5,
                            maxLines = 12,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Speed Control
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Speed, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("سرعت خواندن", style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    text = "${PersianFormat.toPersianDigits(String.format(Locale.US, "%.1f", prefs.ttsSpeed))}×",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = prefs.ttsSpeed,
                                onValueChange = { rate ->
                                    ttsSpeaker.setSpeechRate(rate)
                                    scope.launch { preferencesRepository.setTtsSpeed(rate) }
                                },
                                valueRange = 0.5f..2.0f,
                                steps = 14
                            )
                        }

                        if (playbackState != TtsPlaybackState.IDLE) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }

                        // Play / Pause / Resume / Stop Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (playbackState) {
                                TtsPlaybackState.IDLE -> {
                                    GradientActionButton(
                                        text = "پخش صدا",
                                        icon = Icons.Outlined.PlayArrow,
                                        enabled = inputText.isNotBlank(),
                                        onClick = {
                                            ttsSpeaker.speak(7777L, inputText, prefs.ttsSpeed) { err ->
                                                onShowMessage(err)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                TtsPlaybackState.PLAYING -> {
                                    OutlinedButton(
                                        onClick = { ttsSpeaker.pause() },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                    ) {
                                        Icon(Icons.Outlined.Pause, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("توقف موقت")
                                    }
                                    OutlinedButton(
                                        onClick = { ttsSpeaker.stop() },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                    ) {
                                        Icon(Icons.Outlined.Stop, contentDescription = null, tint = StatusError)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("پایان", color = LocalExtendedColors.current.statusErrorText)
                                    }
                                }
                                TtsPlaybackState.PAUSED -> {
                                    GradientActionButton(
                                        text = "ادامه خواندن",
                                        icon = Icons.Outlined.PlayArrow,
                                        onClick = { ttsSpeaker.resume { onShowMessage(it) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { ttsSpeaker.stop() },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                    ) {
                                        Icon(Icons.Outlined.Stop, contentDescription = null, tint = StatusError)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("توقف", color = LocalExtendedColors.current.statusErrorText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
