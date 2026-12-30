package com.offlineai.app

import android.app.Application
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.security.SecureTokenStore
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.floating.FloatingLexiconRepository
import com.offlineai.app.core.storage.history.AppDatabase
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.core.storage.skin.MinecraftSkinRepository
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.MultiModelFileAsr
import com.offlineai.app.engine.asr.SherpaOnnxAsrEngine
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.asr.WhisperCppAsrEngine
import com.offlineai.app.engine.tts.ShardyTtsController
import com.offlineai.app.engine.tts.ShardyTtsHistoryRepository
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.engine.chat.ShardyOnlineClient
import com.offlineai.app.engine.ocr.OfflineOcrEngine
import com.offlineai.app.engine.search.SemanticSearchEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.modules.AccurateAsrModelModule
import com.offlineai.app.model.modules.AccurateChatModelModule
import com.offlineai.app.model.modules.HeavyAsrModelModule
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.model.modules.ReasoningChatModelModule
import com.offlineai.app.model.modules.PersianAsrModelModule
import com.offlineai.app.model.modules.PersianTtsModelModule
import com.offlineai.app.model.modules.SileroVadModelModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val preferencesRepository = PreferencesRepository(application)
    val connectivityObserver = ConnectivityObserver(application)
    val secureTokenStore = SecureTokenStore(application)
    val shardyOnlineClient = ShardyOnlineClient(secureTokenStore, connectivityObserver)
    val onlineSttClient = com.offlineai.app.engine.asr.OnlineSttClient(secureTokenStore, connectivityObserver)
    val liveMonitor = com.offlineai.app.core.monitor.LiveSystemMonitorSampler(application)

    private val database = AppDatabase.build(application)
    val historyRepository = HistoryRepository(database.transcriptionDao())
    val chatRepository = ChatRepository(database.chatDao())
    val embeddingCacheDao = database.embeddingCacheDao()
    val minecraftSkinRepository = MinecraftSkinRepository(database.minecraftSkinDao())
    val floatingLexiconRepository = FloatingLexiconRepository(database.floatingLexiconDao())

    val audioRecorder = AudioRecorder()
    val ttsHistoryRepository = ShardyTtsHistoryRepository(application)
    lateinit var ttsSpeaker: ShardyTtsController
        private set

    // Inter-feature text handoffs & preserved Chat session across tab switches
    val pendingChatDraft = MutableStateFlow<String?>(null)
    val activeChatSessionId = MutableStateFlow<Long?>(null)
    val activeChatModeName = MutableStateFlow("OFFLINE")
    val pendingTranslateDraft = MutableStateFlow<String?>(null)
    val pendingTextToolsDraft = MutableStateFlow<String?>(null)
    val pendingAgentTextDraft = MutableStateFlow<String?>(null)
    val pendingTtsText = MutableStateFlow<String?>(null)
    val pendingTtsAutoPlay = MutableStateFlow(false)
    val pendingDeepLinkRoute = MutableStateFlow<String?>(null)

    lateinit var tinyAsrEngine: TinyAsrEngine
        private set

    lateinit var sherpaOnnxAsrEngine: SherpaOnnxAsrEngine
        private set

    lateinit var whisperCppAsrEngine: WhisperCppAsrEngine
        private set

    lateinit var multiModelFileAsr: MultiModelFileAsr
        private set

    lateinit var llamaEngine: LlamaEngine
        private set

    lateinit var offlineOcrEngine: OfflineOcrEngine
        private set

    lateinit var semanticSearchEngine: SemanticSearchEngine
        private set

    val modelManager = ModelManager(
        context = application,
        connectivityObserver = connectivityObserver,
        onModelDeleted = { moduleId ->
            appScope.launch {
                if ((moduleId == PersianAsrModelModule.id || moduleId == SileroVadModelModule.id) &&
                    ::tinyAsrEngine.isInitialized
                ) {
                    tinyAsrEngine.unload()
                }
                if (moduleId == AccurateAsrModelModule.id && ::sherpaOnnxAsrEngine.isInitialized) {
                    sherpaOnnxAsrEngine.unload()
                }
                if (moduleId == HeavyAsrModelModule.id && ::whisperCppAsrEngine.isInitialized) {
                    whisperCppAsrEngine.unload()
                }
                if ((moduleId == OfflineChatModelModule.id ||
                        moduleId == ReasoningChatModelModule.id ||
                        moduleId == AccurateChatModelModule.id) &&
                    ::llamaEngine.isInitialized
                ) {
                    llamaEngine.unload()
                }
                if (moduleId == PersianTtsModelModule.id && ::ttsSpeaker.isInitialized) {
                    ttsSpeaker.release()
                }
            }
        },
        onActiveChatChanged = {
            appScope.launch {
                if (::llamaEngine.isInitialized) {
                    llamaEngine.unload()
                }
            }
        }
    )

    init {
        ttsSpeaker = ShardyTtsController(application, modelManager, ttsHistoryRepository)
        tinyAsrEngine = TinyAsrEngine(application, modelManager)
        sherpaOnnxAsrEngine = SherpaOnnxAsrEngine(application, modelManager)
        whisperCppAsrEngine = WhisperCppAsrEngine(application, modelManager)
        multiModelFileAsr = MultiModelFileAsr(modelManager, tinyAsrEngine, sherpaOnnxAsrEngine, whisperCppAsrEngine)
        llamaEngine = LlamaEngine(application, modelManager, liveMonitor)
        offlineOcrEngine = OfflineOcrEngine(modelManager)
        semanticSearchEngine = SemanticSearchEngine(
            modelManager = modelManager,
            historyRepository = historyRepository,
            chatRepository = chatRepository,
            embeddingCacheDao = embeddingCacheDao
        )
    }
}

class OfflineAiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::container.isInitialized && (level >= TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_BACKGROUND)) {
            if (container.ttsSpeaker.playbackState.value == com.offlineai.app.engine.chat.TtsPlaybackState.IDLE) {
                container.ttsSpeaker.release()
            }
        }
    }
}
