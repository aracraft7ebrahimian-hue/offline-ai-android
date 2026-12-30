package com.offlineai.app.ui.screens.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.LiveAsrEvent
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.asr.TranscriptSegment
import com.offlineai.app.engine.asr.WordTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

enum class RecordPhase {
    IDLE,
    PREPARING_MODEL,
    RECORDING,
    PAUSED,
    FINALIZING
}

data class RecordUiState(
    val phase: RecordPhase = RecordPhase.IDLE,
    val elapsedSeconds: Float = 0f,
    val amplitudes: List<Float> = emptyList(),
    val committedText: String = "",
    val partialOpenText: String = "",
    val partialTailText: String = "",
    val errorMessage: String? = null,
    val savedResultId: Long? = null
)

class RecordViewModel(
    private val engine: TinyAsrEngine,
    private val audioRecorder: AudioRecorder,
    private val historyRepository: HistoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecordUiState())
    val uiState: StateFlow<RecordUiState> = _uiState.asStateFlow()

    private val pausedFlag = AtomicBoolean(false)
    private var recordingJob: Job? = null
    private var activeSession: TinyAsrEngine.LiveAsrSession? = null

    private val committedSegments = ArrayList<TranscriptSegment>()
    private val committedWords = ArrayList<WordTimestamp>()
    private var totalRecordedSamples = 0L

    fun startRecording() {
        if (_uiState.value.phase == RecordPhase.RECORDING ||
            _uiState.value.phase == RecordPhase.PREPARING_MODEL ||
            _uiState.value.phase == RecordPhase.FINALIZING
        ) {
            return
        }

        committedSegments.clear()
        committedWords.clear()
        totalRecordedSamples = 0L
        pausedFlag.set(false)

        _uiState.value = RecordUiState(phase = RecordPhase.PREPARING_MODEL)

        recordingJob = viewModelScope.launch {
            try {
                val session = engine.openLiveSession()
                activeSession = session
                _uiState.update { it.copy(phase = RecordPhase.RECORDING, errorMessage = null) }

                audioRecorder.recordLoop(
                    isPaused = { pausedFlag.get() },
                    onAmplitude = { level ->
                        _uiState.update { state ->
                            val nextAmps = (state.amplitudes + level).takeLast(40)
                            state.copy(amplitudes = nextAmps)
                        }
                    },
                    onAudioChunk = { samples, length ->
                        totalRecordedSamples += length
                        val elapsed = totalRecordedSamples.toFloat() / AppConfig.AUDIO_SAMPLE_RATE
                        val events = session.push(samples, length)
                        applyEvents(events, elapsed)
                    }
                )
            } catch (_: CancellationException) {
                // Normal cancellation when user finishes or leaves
            } catch (e: Exception) {
                closeActiveSession()
                _uiState.update {
                    it.copy(
                        phase = RecordPhase.IDLE,
                        errorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "خطا هنگام ضبط و پردازش صدا."
                    )
                }
            }
        }
    }

    fun togglePauseResume() {
        when (_uiState.value.phase) {
            RecordPhase.RECORDING -> {
                pausedFlag.set(true)
                _uiState.update { it.copy(phase = RecordPhase.PAUSED) }
            }
            RecordPhase.PAUSED -> {
                pausedFlag.set(false)
                _uiState.update { it.copy(phase = RecordPhase.RECORDING) }
            }
            else -> Unit
        }
    }

    fun finishRecording() {
        val currentPhase = _uiState.value.phase
        if (currentPhase != RecordPhase.RECORDING && currentPhase != RecordPhase.PAUSED) return

        _uiState.update { it.copy(phase = RecordPhase.FINALIZING) }
        pausedFlag.set(true)

        val jobToStop = recordingJob
        recordingJob = null

        viewModelScope.launch {
            try {
                jobToStop?.cancel()
                jobToStop?.join()

                val session = activeSession
                if (session != null) {
                    val finalEvents = session.finish()
                    val elapsed = totalRecordedSamples.toFloat() / AppConfig.AUDIO_SAMPLE_RATE
                    applyEvents(finalEvents, elapsed)
                }
                closeActiveSession()

                val finalText = buildFullText().trim()
                val duration = totalRecordedSamples.toFloat() / AppConfig.AUDIO_SAMPLE_RATE

                if (finalText.isBlank()) {
                    _uiState.update {
                        it.copy(
                            phase = RecordPhase.IDLE,
                            errorMessage = "گفتاری در ضبط شناسایی نشد. لطفاً نزدیک‌تر به میکروفون صحبت کنید."
                        )
                    }
                    return@launch
                }

                val segments = if (committedSegments.isNotEmpty()) {
                    committedSegments.toList()
                } else {
                    listOfNotNull(AsrJsonCodec.buildSegmentFromWords(committedWords))
                }

                val autoTitle = buildAutoTitle(finalText)
                val savedId = historyRepository.saveNew(
                    title = autoTitle,
                    text = finalText,
                    segmentsJson = AsrJsonCodec.segmentsToJson(segments),
                    sourceType = "RECORDING",
                    durationSeconds = duration
                )

                _uiState.update {
                    it.copy(
                        phase = RecordPhase.IDLE,
                        partialOpenText = "",
                        partialTailText = "",
                        committedText = finalText,
                        savedResultId = savedId
                    )
                }
            } catch (e: Exception) {
                closeActiveSession()
                _uiState.update {
                    it.copy(
                        phase = RecordPhase.IDLE,
                        errorMessage = e.message ?: "خطا در تکمیل پردازش گفتار."
                    )
                }
            }
        }
    }

    fun consumeSavedResult() {
        _uiState.update { it.copy(savedResultId = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun applyEvents(events: List<LiveAsrEvent>, elapsedSec: Float) {
        var newPartialOpen: String? = null
        var newPartialTail: String? = null
        var clearedPartial = false

        for (event in events) {
            when (event) {
                is LiveAsrEvent.Commit -> {
                    if (event.words.isNotEmpty()) {
                        committedWords.addAll(event.words)
                        AsrJsonCodec.buildSegmentFromWords(event.words)?.let {
                            committedSegments.add(it)
                        }
                        clearedPartial = true
                    }
                }
                is LiveAsrEvent.Replace -> {
                    committedWords.clear()
                    committedSegments.clear()
                    committedWords.addAll(event.words)
                    AsrJsonCodec.buildSegmentFromWords(event.words)?.let {
                        committedSegments.add(it)
                    }
                    clearedPartial = true
                }
                is LiveAsrEvent.Partial -> {
                    newPartialOpen = AsrJsonCodec.wordsToText(event.open)
                    newPartialTail = AsrJsonCodec.wordsToText(event.tail)
                    clearedPartial = false
                }
                is LiveAsrEvent.Eou -> Unit
            }
        }

        val fullCommitted = AsrJsonCodec.wordsToText(committedWords)
        _uiState.update { state ->
            state.copy(
                elapsedSeconds = elapsedSec,
                committedText = fullCommitted,
                partialOpenText = when {
                    newPartialOpen != null -> newPartialOpen
                    clearedPartial -> ""
                    else -> state.partialOpenText
                },
                partialTailText = when {
                    newPartialTail != null -> newPartialTail
                    clearedPartial -> ""
                    else -> state.partialTailText
                }
            )
        }
    }

    private fun buildFullText(): String {
        val parts = listOf(
            _uiState.value.committedText.trim(),
            _uiState.value.partialOpenText.trim(),
            _uiState.value.partialTailText.trim()
        ).filter { it.isNotEmpty() }
        return parts.joinToString(" ")
    }

    private fun buildAutoTitle(text: String): String {
        val clean = text.replace('\n', ' ').trim()
        return if (clean.length <= 36) clean else clean.take(36).trimEnd() + "…"
    }

    private suspend fun closeActiveSession() {
        val s = activeSession
        activeSession = null
        s?.close()
    }

    override fun onCleared() {
        recordingJob?.cancel()
        val s = activeSession
        activeSession = null
        s?.closeAsync()
        super.onCleared()
    }

    class Factory(
        private val engine: TinyAsrEngine,
        private val audioRecorder: AudioRecorder,
        private val historyRepository: HistoryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RecordViewModel(engine, audioRecorder, historyRepository) as T
        }
    }
}
