package com.offlineai.app

import android.app.Application
import com.offlineai.app.core.network.ConnectivityObserver
import com.offlineai.app.core.storage.PreferencesRepository
import com.offlineai.app.core.storage.chat.ChatRepository
import com.offlineai.app.core.storage.history.AppDatabase
import com.offlineai.app.core.storage.history.HistoryRepository
import com.offlineai.app.engine.asr.AudioRecorder
import com.offlineai.app.engine.asr.TinyAsrEngine
import com.offlineai.app.engine.chat.AndroidTtsSpeaker
import com.offlineai.app.engine.chat.LlamaEngine
import com.offlineai.app.model.ModelManager
import com.offlineai.app.model.modules.OfflineChatModelModule
import com.offlineai.app.model.modules.PersianAsrModelModule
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
    private val database = AppDatabase.build(application)
    val historyRepository = HistoryRepository(database.transcriptionDao())
    val chatRepository = ChatRepository(database.chatDao())
    val audioRecorder = AudioRecorder()
    val ttsSpeaker = AndroidTtsSpeaker(application)

    /** Optional draft text handed off from ResultScreen ("ارسال به چت") */
    val pendingChatDraft = MutableStateFlow<String?>(null)

    lateinit var tinyAsrEngine: TinyAsrEngine
        private set

    lateinit var llamaEngine: LlamaEngine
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
                if (moduleId == OfflineChatModelModule.id && ::llamaEngine.isInitialized) {
                    llamaEngine.unload()
                }
            }
        }
    )

    init {
        tinyAsrEngine = TinyAsrEngine(application, modelManager)
        llamaEngine = LlamaEngine(application, modelManager)
    }
}

class OfflineAiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
