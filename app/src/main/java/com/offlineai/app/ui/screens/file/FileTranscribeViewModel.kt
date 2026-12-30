package com.offlineai.app.ui.screens.file

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.AudioFileDecoder
import com.offlineai.app.engine.asr.AudioFileMetadata
import com.offlineai.app.engine.asr.InvalidAudioFileException
import com.offlineai.app.engine.asr.MultiModelFileAsr
import com.offlineai.app.engine.asr.TranscriptSegment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FileTranscribePhase {
    IDLE,
    INSPECTING,
    READY_TO_TRANSCRIBE,
    TRANSCRIBING,
    DONE
}

data class FileTranscribeUiState(
    val phase: FileTranscribePhase = FileTranscribePhase.IDLE,
    val selectedUri: Uri? = null,
    val metadata: AudioFileMetadata? = null,
    val progress: Float = 0f,
    val decodedSeconds: Float = 0f,
    val segments: List<TranscriptSegment> = emptyList(),
    val savedHistoryId: Long? = null,
    val errorMessage: String? = null
)

class FileTranscribeViewModel(
    private val appContext: Context,
    private val engine: MultiModelFileAsr,
    private val historyRepository: HistoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FileTranscribeUiState())
    val uiState: StateFlow<FileTranscribeUiState> = _uiState.asStateFlow()

    private var transcribeJob: Job? = null

    fun onFileSelected(uri: Uri) {
        transcribeJob?.cancel()
        _uiState.value = FileTranscribeUiState(
            phase = FileTranscribePhase.INSPECTING,
            selectedUri = uri
        )

        viewModelScope.launch {
            try {
                val meta = AudioFileDecoder.inspectMetadata(appContext, uri)
                _uiState.update {
                    it.copy(
                        phase = FileTranscribePhase.READY_TO_TRANSCRIBE,
                        metadata = meta,
                        errorMessage = null
                    )
                }
            } catch (e: InvalidAudioFileException) {
                _uiState.update {
                    it.copy(
                        phase = FileTranscribePhase.IDLE,
                        selectedUri = null,
                        metadata = null,
                        errorMessage = e.message ?: "فایل صوتی نامعتبر است."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        phase = FileTranscribePhase.IDLE,
                        selectedUri = null,
                        metadata = null,
                        errorMessage = "فایل انتخاب‌شده قابل خواندن نیست. لطفاً یک فایل صوتی معتبر (مانند MP3، WAV، M4A یا OGG) انتخاب کنید."
                    )
                }
            }
        }
    }

    fun startTranscription() {
        val uri = _uiState.value.selectedUri ?: return
        val meta = _uiState.value.metadata ?: return
        if (_uiState.value.phase == FileTranscribePhase.TRANSCRIBING) return

        _uiState.update {
            it.copy(
                phase = FileTranscribePhase.TRANSCRIBING,
                progress = 0f,
                decodedSeconds = 0f,
                segments = emptyList(),
                savedHistoryId = null,
                errorMessage = null
            )
        }

        transcribeJob = viewModelScope.launch {
            try {
                val (segments, actualDuration) = engine.transcribeAudioFile(
                    uri = uri,
                    knownDurationSec = meta.durationSeconds,
                    onProgress = { pct, decodedSec ->
                        _uiState.update { state ->
                            state.copy(progress = pct, decodedSeconds = decodedSec)
                        }
                    },
                    onSegment = { seg ->
                        _uiState.update { state ->
                            state.copy(segments = state.segments + seg)
                        }
                    }
                )

                val finalText = segments.joinToString("\n") { it.text }.trim()
                val updatedMeta = if (meta.durationSeconds <= 0f) {
                    meta.copy(durationSeconds = actualDuration)
                } else meta

                if (finalText.isBlank()) {
                    _uiState.update {
                        it.copy(
                            phase = FileTranscribePhase.READY_TO_TRANSCRIBE,
                            metadata = updatedMeta,
                            progress = 1f,
                            errorMessage = "هیچ گفتار فارسی قابل تشخیصی در این فایل صوتی یافت نشد."
                        )
                    }
                    return@launch
                }

                val cleanTitle = meta.displayName.substringBeforeLast('.').ifBlank { meta.displayName }
                val historyId = historyRepository.saveNew(
                    title = cleanTitle,
                    text = finalText,
                    segmentsJson = AsrJsonCodec.segmentsToJson(segments),
                    sourceType = "FILE",
                    durationSeconds = actualDuration
                )

                _uiState.update {
                    it.copy(
                        phase = FileTranscribePhase.DONE,
                        metadata = updatedMeta,
                        progress = 1f,
                        decodedSeconds = actualDuration,
                        segments = segments,
                        savedHistoryId = historyId,
                        errorMessage = null
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        phase = FileTranscribePhase.READY_TO_TRANSCRIBE,
                        errorMessage = "تبدیل فایل صوتی لغو شد."
                    )
                }
            } catch (e: InvalidAudioFileException) {
                _uiState.update {
                    it.copy(
                        phase = FileTranscribePhase.READY_TO_TRANSCRIBE,
                        errorMessage = e.message ?: "فایل صوتی نامعتبر است."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        phase = FileTranscribePhase.READY_TO_TRANSCRIBE,
                        errorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "خطا هنگام تبدیل فایل صوتی. ممکن است فایل آسیب دیده باشد."
                    )
                }
            }
        }
    }

    fun cancelTranscription() {
        transcribeJob?.cancel()
    }

    override fun onCleared() {
        transcribeJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val context: Context,
        private val engine: MultiModelFileAsr,
        private val historyRepository: HistoryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FileTranscribeViewModel(context.applicationContext, engine, historyRepository) as T
        }
    }
}
