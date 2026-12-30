package com.offlineai.app.ui.screens.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.storage.chat.ChatMessageEntity
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.chat.ChatSessionEntity
import com.offlineai.app.engine.asr.AsrJsonCodec
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.LiveAsrEvent
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.asr.WordTimestamp
import com.offlineai.app.engine.chat.DeviceMemoryProfile
import com.offlineai.app.engine.chat.GenerationOutcome
import com.offlineai.app.engine.chat.IncompleteModelException
import com.offlineai.app.engine.chat.InsufficientRamException
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.engine.chat.ShardyOnlineClient
import com.offlineai.app.model.ModelManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ChatMode(val dbValue: String, val labelFa: String) {
    OFFLINE("OFFLINE", "شاردی آفلاین"),
    ONLINE("ONLINE", "شاردی آنلاین");

    companion object {
        fun fromDb(value: String?): ChatMode =
            if (value == "ONLINE") ONLINE else OFFLINE
    }
}

enum class ChatEngineState {
    IDLE,
    LOADING_MODEL,
    READY,
    GENERATING,
    ERROR
}

data class ChatUiState(
    val chatMode: ChatMode = ChatMode.OFFLINE,
    val currentSessionId: Long? = null,
    val sessionTitle: String = "گفتگوی جدید",
    val inputText: String = "",
    val engineState: ChatEngineState = ChatEngineState.IDLE,
    val streamingText: String = "",
    val streamingMessageId: Long? = null,
    val canContinueLastMessage: Boolean = false,
    val memoryProfile: DeviceMemoryProfile? = null,
    val errorMessage: String? = null,
    val isVoiceListening: Boolean = false,
    val isVoiceFinalizing: Boolean = false,
    val voiceStatusHint: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val llamaEngine: LlamaEngine,
    private val onlineClient: ShardyOnlineClient,
    private val tokenStore: SecureTokenStore,
    private val tinyAsrEngine: TinyAsrEngine,
    private val audioRecorder: AudioRecorder,
    private val modelManager: ModelManager,
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState(memoryProfile = llamaEngine.inspectMemoryProfile()))
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _sessionIdFlow = MutableStateFlow<Long?>(null)
    val messages: StateFlow<List<ChatMessageEntity>> = _sessionIdFlow
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else chatRepository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _historySearchQuery = MutableStateFlow("")
    val historySearchQuery: StateFlow<String> = _historySearchQuery.asStateFlow()

    private val _modeFlow = MutableStateFlow(ChatMode.OFFLINE)

    /** Shows conversations matching the active mode (offline & online histories stay cleanly separated). */
    val sessions: StateFlow<List<ChatSessionEntity>> = combine(_historySearchQuery, _modeFlow) { q, mode ->
        q to mode
    }.flatMapLatest { (q, mode) ->
        chatRepository.observeSessions(query = q, mode = mode.dbValue)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var generationJob: Job? = null
    private var voiceJob: Job? = null
    private var voiceSession: TinyAsrEngine.LiveAsrSession? = null
    private val voiceWords = ArrayList<WordTimestamp>()
    private var inputPrefixBeforeVoice: String = ""

    fun switchMode(newMode: ChatMode) {
        if (_uiState.value.chatMode == newMode) return
        stopGeneration()
        _modeFlow.value = newMode
        _sessionIdFlow.value = null
        // Release offline LLM memory immediately if user moves to Online mode
        if (newMode == ChatMode.ONLINE && llamaEngine.isLoaded) {
            llamaEngine.unloadAsync()
        }
        _uiState.update {
            it.copy(
                chatMode = newMode,
                currentSessionId = null,
                sessionTitle = "گفتگوی جدید",
                engineState = ChatEngineState.IDLE,
                streamingText = "",
                streamingMessageId = null,
                canContinueLastMessage = false,
                errorMessage = null
            )
        }
        if (newMode == ChatMode.OFFLINE) {
            preloadOfflineModelIfReady()
        }
    }

    fun onInputChanged(newText: String) {
        _uiState.update { it.copy(inputText = newText) }
    }

    fun setDraftFromExternal(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _uiState.update { state ->
            val combined = if (state.inputText.isBlank()) clean else "${state.inputText.trim()}\n$clean"
            state.copy(inputText = combined)
        }
    }

    fun onHistorySearchChanged(query: String) {
        _historySearchQuery.value = query
    }

    fun startNewChat() {
        stopGeneration()
        _sessionIdFlow.value = null
        _uiState.update {
            it.copy(
                currentSessionId = null,
                sessionTitle = "گفتگوی جدید",
                streamingText = "",
                streamingMessageId = null,
                canContinueLastMessage = false,
                errorMessage = null
            )
        }
    }

    fun openSession(sessionId: Long) {
        stopGeneration()
        viewModelScope.launch {
            val session = chatRepository.getSessionById(sessionId)
            val targetMode = ChatMode.fromDb(session?.mode)
            _modeFlow.value = targetMode
            _sessionIdFlow.value = sessionId
            val msgs = chatRepository.getMessagesOnce(sessionId)
            val lastAssistantIncomplete = msgs.lastOrNull()?.let {
                it.role == "assistant" && it.isIncomplete
            } ?: false
            _uiState.update {
                it.copy(
                    chatMode = targetMode,
                    currentSessionId = sessionId,
                    sessionTitle = session?.title ?: "گفتگو",
                    streamingText = "",
                    streamingMessageId = null,
                    canContinueLastMessage = lastAssistantIncomplete,
                    errorMessage = null
                )
            }
            if (targetMode == ChatMode.OFFLINE) {
                preloadOfflineModelIfReady()
            } else if (llamaEngine.isLoaded) {
                llamaEngine.unloadAsync()
            }
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            if (_sessionIdFlow.value == sessionId) {
                startNewChat()
            }
            chatRepository.deleteSession(sessionId)
        }
    }

    fun deleteAllSessionsInCurrentMode() {
        val mode = _uiState.value.chatMode
        viewModelScope.launch {
            startNewChat()
            chatRepository.deleteSessionsByMode(mode.dbValue)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun preloadOfflineModelIfReady() {
        if (_uiState.value.chatMode != ChatMode.OFFLINE) return
        if (!modelManager.isOfflineChatReady()) return
        if (llamaEngine.isLoaded || _uiState.value.engineState == ChatEngineState.LOADING_MODEL) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    engineState = ChatEngineState.LOADING_MODEL,
                    memoryProfile = llamaEngine.inspectMemoryProfile(),
                    errorMessage = null
                )
            }
            try {
                if (tinyAsrEngine.isLoaded) {
                    tinyAsrEngine.unload()
                }
                llamaEngine.ensureLoaded()
                _uiState.update {
                    it.copy(
                        engineState = ChatEngineState.READY,
                        memoryProfile = llamaEngine.inspectMemoryProfile()
                    )
                }
            } catch (e: InsufficientRamException) {
                _uiState.update { it.copy(engineState = ChatEngineState.ERROR, errorMessage = e.message) }
            } catch (e: IncompleteModelException) {
                _uiState.update { it.copy(engineState = ChatEngineState.ERROR, errorMessage = e.message) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        engineState = ChatEngineState.ERROR,
                        errorMessage = e.message?.takeIf { m -> m.isNotBlank() }
                            ?: "بارگذاری شاردی آفلاین ناموفق بود. لطفاً برنامه‌های پس‌زمینه را ببندید و دوباره تلاش کنید."
                    )
                }
            }
        }
    }

    fun sendMessage(overrideText: String? = null) {
        val text = (overrideText ?: _uiState.value.inputText).trim()
        if (text.isEmpty()) return
        if (_uiState.value.engineState == ChatEngineState.GENERATING) return

        val mode = _uiState.value.chatMode
        if (mode == ChatMode.OFFLINE && !modelManager.isOfflineChatReady()) {
            _uiState.update {
                it.copy(errorMessage = "ابتدا هسته چت آفلاین شاردی را از صفحه «مدل‌ها» دانلود کنید.")
            }
            return
        }
        if (mode == ChatMode.ONLINE && !tokenStore.hasToken()) {
            _uiState.update {
                it.copy(errorMessage = "توکن شاردی وارد نشده است. ابتدا توکن خود را ثبت کنید یا روی «شاردی آفلاین» بروید.")
            }
            return
        }

        stopVoiceInput(commitToField = false)
        _uiState.update { it.copy(inputText = "", errorMessage = null, canContinueLastMessage = false) }

        generationJob = viewModelScope.launch {
            val sessionId = _sessionIdFlow.value
                ?: chatRepository.createSessionFromFirstMessage(text, mode = mode.dbValue).also { newId ->
                    _sessionIdFlow.value = newId
                    val session = chatRepository.getSessionById(newId)
                    _uiState.update {
                        it.copy(
                            currentSessionId = newId,
                            sessionTitle = session?.title ?: "گفتگوی جدید"
                        )
                    }
                }

            chatRepository.addMessage(sessionId, role = "user", content = text)
            val historyForPrompt = chatRepository.getMessagesOnce(sessionId)
            runGeneration(
                mode = mode,
                sessionId = sessionId,
                promptHistory = historyForPrompt,
                existingAssistantMsg = null
            )
        }
    }

    fun stopGeneration() {
        llamaEngine.requestStop()
        onlineClient.requestStop()
    }

    fun continueLastResponse() {
        val sessionId = _sessionIdFlow.value ?: return
        if (_uiState.value.engineState == ChatEngineState.GENERATING) return
        val mode = _uiState.value.chatMode

        generationJob = viewModelScope.launch {
            val allMsgs = chatRepository.getMessagesOnce(sessionId)
            val lastMsg = allMsgs.lastOrNull() ?: return@launch
            if (lastMsg.role != "assistant") return@launch

            runGeneration(
                mode = mode,
                sessionId = sessionId,
                promptHistory = allMsgs.dropLast(1),
                existingAssistantMsg = lastMsg
            )
        }
    }

    fun regenerateLastResponse() {
        val sessionId = _sessionIdFlow.value ?: return
        if (_uiState.value.engineState == ChatEngineState.GENERATING) return
        val mode = _uiState.value.chatMode

        generationJob = viewModelScope.launch {
            val allMsgs = chatRepository.getMessagesOnce(sessionId)
            val lastUserIdx = allMsgs.indexOfLast { it.role == "user" }
            if (lastUserIdx < 0) return@launch

            val lastUserMsg = allMsgs[lastUserIdx]
            chatRepository.deleteMessagesAfter(sessionId, lastUserMsg.id)
            val updatedHistory = chatRepository.getMessagesOnce(sessionId)

            runGeneration(
                mode = mode,
                sessionId = sessionId,
                promptHistory = updatedHistory,
                existingAssistantMsg = null
            )
        }
    }

    fun editLastUserMessage(newContent: String) {
        val clean = newContent.trim()
        val sessionId = _sessionIdFlow.value ?: return
        if (clean.isEmpty() || _uiState.value.engineState == ChatEngineState.GENERATING) return
        val mode = _uiState.value.chatMode

        generationJob = viewModelScope.launch {
            val allMsgs = chatRepository.getMessagesOnce(sessionId)
            val lastUserIdx = allMsgs.indexOfLast { it.role == "user" }
            if (lastUserIdx < 0) return@launch

            val targetUserMsg = allMsgs[lastUserIdx]
            chatRepository.updateMessage(targetUserMsg.copy(content = clean))
            if (lastUserIdx == 0) {
                chatRepository.updateSessionTitleIfFirst(sessionId, clean)
                val updatedSession = chatRepository.getSessionById(sessionId)
                _uiState.update { it.copy(sessionTitle = updatedSession?.title ?: it.sessionTitle) }
            }
            chatRepository.deleteMessagesAfter(sessionId, targetUserMsg.id)
            val updatedHistory = chatRepository.getMessagesOnce(sessionId)

            runGeneration(
                mode = mode,
                sessionId = sessionId,
                promptHistory = updatedHistory,
                existingAssistantMsg = null
            )
        }
    }

    private suspend fun runGeneration(
        mode: ChatMode,
        sessionId: Long,
        promptHistory: List<ChatMessageEntity>,
        existingAssistantMsg: ChatMessageEntity?
    ) {
        _uiState.update {
            it.copy(
                engineState = if (mode == ChatMode.OFFLINE && !llamaEngine.isLoaded) {
                    ChatEngineState.LOADING_MODEL
                } else ChatEngineState.GENERATING,
                errorMessage = null,
                canContinueLastMessage = false
            )
        }

        try {
            if (mode == ChatMode.OFFLINE) {
                if (tinyAsrEngine.isLoaded) tinyAsrEngine.unload()
                llamaEngine.ensureLoaded()
            }

            val assistantMsgId: Long
            val initialText: String
            if (existingAssistantMsg != null) {
                assistantMsgId = existingAssistantMsg.id
                initialText = existingAssistantMsg.content
            } else {
                assistantMsgId = chatRepository.addMessage(
                    sessionId = sessionId,
                    role = "assistant",
                    content = "",
                    isIncomplete = true
                )
                initialText = ""
            }

            val accumulated = StringBuilder(initialText)
            _uiState.update {
                it.copy(
                    engineState = ChatEngineState.GENERATING,
                    streamingMessageId = assistantMsgId,
                    streamingText = initialText
                )
            }

            val outcome = if (mode == ChatMode.OFFLINE) {
                llamaEngine.generateReply(
                    history = promptHistory,
                    continuationPrefix = if (initialText.isNotEmpty()) initialText else null,
                    onTokenChunk = { chunk ->
                        accumulated.append(chunk)
                        val snapshot = accumulated.toString()
                        _uiState.update { state -> state.copy(streamingText = snapshot) }
                    }
                )
            } else {
                onlineClient.streamReply(
                    history = promptHistory,
                    continuationPrefix = if (initialText.isNotEmpty()) initialText else null,
                    onTokenChunk = { chunk ->
                        accumulated.append(chunk)
                        val snapshot = accumulated.toString()
                        _uiState.update { state -> state.copy(streamingText = snapshot) }
                    }
                )
            }

            val finalContent = accumulated.toString().trim()
            val isIncomplete = outcome == GenerationOutcome.STOPPED_BY_USER ||
                outcome == GenerationOutcome.MAX_TOKENS_REACHED

            if (finalContent.isEmpty()) {
                chatRepository.deleteMessageById(assistantMsgId)
            } else {
                val baseMsg = existingAssistantMsg ?: ChatMessageEntity(
                    id = assistantMsgId,
                    sessionId = sessionId,
                    role = "assistant",
                    content = finalContent,
                    createdAtMillis = System.currentTimeMillis()
                )
                chatRepository.updateMessage(
                    baseMsg.copy(content = finalContent, isIncomplete = isIncomplete)
                )
            }

            _uiState.update {
                it.copy(
                    engineState = ChatEngineState.READY,
                    streamingMessageId = null,
                    streamingText = "",
                    canContinueLastMessage = isIncomplete && finalContent.isNotEmpty()
                )
            }
        } catch (_: CancellationException) {
            _uiState.update {
                it.copy(
                    engineState = ChatEngineState.IDLE,
                    streamingMessageId = null,
                    streamingText = ""
                )
            }
        } catch (e: InsufficientRamException) {
            _uiState.update {
                it.copy(
                    engineState = ChatEngineState.ERROR,
                    streamingMessageId = null,
                    streamingText = "",
                    errorMessage = e.message
                )
            }
        } catch (e: IncompleteModelException) {
            _uiState.update {
                it.copy(
                    engineState = ChatEngineState.ERROR,
                    streamingMessageId = null,
                    streamingText = "",
                    errorMessage = e.message
                )
            }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    engineState = ChatEngineState.ERROR,
                    streamingMessageId = null,
                    streamingText = "",
                    errorMessage = e.message?.takeIf { m -> m.isNotBlank() }
                        ?: "خطایی در دریافت پاسخ رخ داد. لطفاً دوباره تلاش کنید."
                )
            }
        }
    }

    // ---- Offline Voice Input via TinyASR into Composer (NO auto-send) ----

    fun toggleVoiceInput() {
        if (_uiState.value.isVoiceListening) {
            stopVoiceInput(commitToField = true)
        } else {
            startVoiceInput()
        }
    }

    private fun startVoiceInput() {
        if (_uiState.value.engineState == ChatEngineState.GENERATING) return
        if (!modelManager.isPersianAsrReady()) {
            _uiState.update {
                it.copy(
                    errorMessage = "برای تایپ صوتی آفلاین، ابتدا بسته تبدیل صدا به متن فارسی را از صفحه «مدل‌ها» دانلود کنید."
                )
            }
            return
        }

        voiceWords.clear()
        inputPrefixBeforeVoice = _uiState.value.inputText.trim()
        _uiState.update {
            it.copy(
                isVoiceListening = true,
                isVoiceFinalizing = false,
                voiceStatusHint = "در حال گوش دادن... پس از پایان دوباره میکروفون را بزنید تا متن در کادر قرار گیرد.",
                errorMessage = null
            )
        }

        voiceJob = viewModelScope.launch {
            try {
                val session = tinyAsrEngine.openLiveSession()
                voiceSession = session
                audioRecorder.recordLoop(
                    isPaused = { false },
                    onAmplitude = {},
                    onAudioChunk = { samples, length ->
                        val events = session.push(samples, length)
                        applyVoiceEvents(events)
                    }
                )
            } catch (_: CancellationException) {
                // Handled on stop
            } catch (e: Exception) {
                closeVoiceSession()
                _uiState.update {
                    it.copy(
                        isVoiceListening = false,
                        isVoiceFinalizing = false,
                        voiceStatusHint = null,
                        errorMessage = e.message ?: "خطا هنگام ضبط صدا."
                    )
                }
            }
        }
    }

    fun stopVoiceInput(commitToField: Boolean = true) {
        if (!_uiState.value.isVoiceListening && voiceJob == null) return
        val job = voiceJob
        voiceJob = null

        _uiState.update {
            it.copy(
                isVoiceListening = false,
                isVoiceFinalizing = commitToField,
                voiceStatusHint = if (commitToField) "در حال تکمیل متن..." else null
            )
        }

        viewModelScope.launch {
            try {
                job?.cancel()
                job?.join()
                val session = voiceSession
                if (commitToField && session != null) {
                    val finalEvents = session.finish()
                    applyVoiceEvents(finalEvents)
                }
            } finally {
                closeVoiceSession()
                if (_uiState.value.memoryProfile?.lowMemoryMode == true && tinyAsrEngine.isLoaded) {
                    runCatching { tinyAsrEngine.unload() }
                }
                _uiState.update {
                    it.copy(
                        isVoiceListening = false,
                        isVoiceFinalizing = false,
                        voiceStatusHint = null
                    )
                }
            }
        }
    }

    private fun applyVoiceEvents(events: List<LiveAsrEvent>) {
        var partialText = ""
        for (event in events) {
            when (event) {
                is LiveAsrEvent.Commit -> voiceWords.addAll(event.words)
                is LiveAsrEvent.Replace -> {
                    voiceWords.clear()
                    voiceWords.addAll(event.words)
                }
                is LiveAsrEvent.Partial -> {
                    val open = AsrJsonCodec.wordsToText(event.open)
                    val tail = AsrJsonCodec.wordsToText(event.tail)
                    partialText = listOf(open, tail).filter { it.isNotBlank() }.joinToString(" ")
                }
                is LiveAsrEvent.Eou -> Unit
            }
        }
        val committed = AsrJsonCodec.wordsToText(voiceWords)
        val spoken = listOf(committed, partialText).filter { it.isNotBlank() }.joinToString(" ")
        if (spoken.isNotBlank()) {
            val combined = if (inputPrefixBeforeVoice.isBlank()) spoken else "$inputPrefixBeforeVoice $spoken"
            _uiState.update { it.copy(inputText = combined) }
        }
    }

    private suspend fun closeVoiceSession() {
        val s = voiceSession
        voiceSession = null
        s?.close()
    }

    fun releaseResourcesOnExit() {
        stopGeneration()
        generationJob?.cancel()
        voiceJob?.cancel()
        voiceSession?.closeAsync()
        voiceSession = null
        llamaEngine.unloadAsync()
    }

    override fun onCleared() {
        releaseResourcesOnExit()
        super.onCleared()
    }

    class Factory(
        private val llamaEngine: LlamaEngine,
        private val onlineClient: ShardyOnlineClient,
        private val tokenStore: SecureTokenStore,
        private val tinyAsrEngine: TinyAsrEngine,
        private val audioRecorder: AudioRecorder,
        private val modelManager: ModelManager,
        private val chatRepository: ChatRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(
                llamaEngine = llamaEngine,
                onlineClient = onlineClient,
                tokenStore = tokenStore,
                tinyAsrEngine = tinyAsrEngine,
                audioRecorder = audioRecorder,
                modelManager = modelManager,
                chatRepository = chatRepository
            ) as T
        }
    }
}
