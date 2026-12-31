package com.offlineai.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.offlineai.app.core.storage.ShardyDesignStyle
import com.offlineai.app.ui.components.LocalGlassBackdropState
import com.offlineai.app.ui.components.ShardyFloatingBottomBar
import com.offlineai.app.ui.components.rememberShardyBackdropState
import com.offlineai.app.ui.components.shardyGlassBackdropSource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.offlineai.app.AppContainer
import com.offlineai.app.ui.screens.about.AboutScreen
import com.offlineai.app.ui.screens.agent.AgentScreen
import com.offlineai.app.ui.screens.chat.ChatMode
import com.offlineai.app.ui.screens.chat.ChatScreen
import com.offlineai.app.ui.screens.file.FileScreen
import com.offlineai.app.ui.screens.history.HistoryScreen
import com.offlineai.app.ui.screens.home.HomeScreen
import com.offlineai.app.ui.screens.models.ModelsScreen
import com.offlineai.app.ui.screens.note.SmartNoteScreen
import com.offlineai.app.ui.screens.ocr.OcrScreen
import com.offlineai.app.ui.screens.record.RecordScreen
import com.offlineai.app.ui.screens.result.ResultScreen
import com.offlineai.app.ui.screens.search.SemanticSearchScreen
import com.offlineai.app.ui.screens.settings.SettingsScreen
import com.offlineai.app.ui.screens.settings.VoiceLexiconScreen
import com.offlineai.app.ui.screens.skin.MinecraftSkinScreen
import com.offlineai.app.ui.screens.subtitle.SubtitleScreen
import com.offlineai.app.ui.screens.texttools.TextToolsScreen
import com.offlineai.app.ui.screens.token.TokenSetupScreen
import com.offlineai.app.ui.screens.translate.TranslateScreen
import com.offlineai.app.ui.screens.tts.TtsScreen
import com.offlineai.app.ui.theme.LocalExtendedColors
import com.offlineai.app.ui.theme.ShardyAuroraBackdrop
import com.offlineai.app.ui.theme.ShardySprings
import com.offlineai.app.ui.theme.rememberReduceMotion
import com.offlineai.app.widget.ShardyWidgetHelper
import kotlinx.coroutines.launch

@Composable
fun OfflineAiRoot(
    container: AppContainer,
    outputFontSizeSp: Float
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val ext = LocalExtendedColors.current
    val backdropState = rememberShardyBackdropState()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val normalizedTabRoute = when {
        currentRoute == null -> NavRoutes.HOME
        currentRoute.startsWith("chat") -> NavRoutes.CHAT
        else -> currentRoute
    }
    val showBottomBar = MainBottomTabs.any { it.routePattern == normalizedTabRoute } && !isImeVisible

    LaunchedEffect(
        currentRoute,
        ext.themeMode,
        ext.colorPalette,
        ext.designStyle,
        ext.glassMaterial
    ) {
        backdropState.notifyBackdropDirty()
    }

    // Handle Home Screen Widget & Floating Menu deep-link launches
    val pendingDeepLink by container.pendingDeepLinkRoute.collectAsState()
    LaunchedEffect(pendingDeepLink) {
        val target = pendingDeepLink ?: return@LaunchedEffect
        container.pendingDeepLinkRoute.value = null
        when (target) {
            ShardyWidgetHelper.ROUTE_QUICK_NOTE -> navController.navigate(NavRoutes.SMART_NOTE)
            ShardyWidgetHelper.ROUTE_QUICK_CHAT -> navController.navigate(
                NavRoutes.chat(
                    sessionId = container.activeChatSessionId.value,
                    mode = container.activeChatModeName.value
                )
            ) { launchSingleTop = true }
            NavRoutes.HOME -> {
                val popped = navController.popBackStack(NavRoutes.HOME, inclusive = false)
                if (!popped) {
                    navController.navigate(NavRoutes.HOME) {
                        popUpTo(0) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            }
            else -> runCatching { navController.navigate(target) { launchSingleTop = true } }
        }
    }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    /**
     * Bulletproof bottom tab navigation:
     * - Tapping HOME from Offline Chat, Online Chat, or ANY nested route ALWAYS pops cleanly to HOME
     *   (never triggers restoreState loop back into Chat!).
     * - Tapping CHAT resumes the active conversation session & mode cleanly.
     * - Every tab works from every screen without trapping the user.
     */
    val navigateToTab: (String) -> Unit = { targetRoute ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (targetRoute == NavRoutes.HOME) {
            val popped = navController.popBackStack(NavRoutes.HOME, inclusive = false)
            if (!popped) {
                navController.navigate(NavRoutes.HOME) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        inclusive = false
                        saveState = false
                    }
                    launchSingleTop = true
                    restoreState = false
                }
            }
        } else if (targetRoute == NavRoutes.CHAT_TAB_ROUTE || targetRoute.startsWith("chat")) {
            val resolvedRoute = if (targetRoute == NavRoutes.CHAT_TAB_ROUTE) {
                NavRoutes.chat(
                    sessionId = container.activeChatSessionId.value,
                    mode = container.activeChatModeName.value
                )
            } else targetRoute
            navController.navigate(resolvedRoute) {
                popUpTo(NavRoutes.HOME) {
                    inclusive = false
                    saveState = true
                }
                launchSingleTop = true
                restoreState = false
            }
        } else {
            navController.navigate(targetRoute) {
                popUpTo(NavRoutes.HOME) {
                    inclusive = false
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val sendTextToChat: (String) -> Unit = { text ->
        container.pendingChatDraft.value = text
        navigateToTab(NavRoutes.chat(sessionId = container.activeChatSessionId.value, mode = container.activeChatModeName.value))
    }
    val sendTextToTranslate: (String) -> Unit = { text ->
        container.pendingTranslateDraft.value = text
        navController.navigate(NavRoutes.TRANSLATE)
    }
    val sendTextToSummary: (String) -> Unit = { text ->
        container.pendingTextToolsDraft.value = text
        navController.navigate(NavRoutes.TEXT_TOOLS)
    }
    val sendTextToAgent: (String) -> Unit = { text ->
        container.pendingAgentTextDraft.value = text
        navigateToTab(NavRoutes.AGENT)
    }

    val isClassicDocked = ext.designStyle == ShardyDesignStyle.CLASSIC
    // Chat screen has a bottom composer; pad it cleanly above the floating bar when keyboard is closed
    val chatFloatingPad = if (!isClassicDocked && showBottomBar && normalizedTabRoute == NavRoutes.CHAT) 86.dp else 0.dp

    CompositionLocalProvider(LocalGlassBackdropState provides backdropState) {
        Box(modifier = Modifier.fillMaxSize()) {
            // LAYER 0: Full-height scrollable backdrop + NavHost (NO Scaffold bottomBar reservation!)
            val backdropModifier = if (!isClassicDocked) {
                Modifier
                    .fillMaxSize()
                    .shardyGlassBackdropSource(backdropState)
            } else {
                Modifier.fillMaxSize()
            }

            ShardyAuroraBackdrop(modifier = backdropModifier) {
                Column(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = NavRoutes.HOME,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(bottom = chatFloatingPad)
                            .imePadding(),
                        enterTransition = {
                            fadeIn(animationSpec = ShardySprings.effectsDefault(reduceMotion)) + slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = ShardySprings.spatialSlow(reduceMotion),
                                initialOffset = { it / 14 }
                            )
                        },
                        exitTransition = { fadeOut(animationSpec = ShardySprings.effectsFast(reduceMotion)) },
                        popEnterTransition = {
                            fadeIn(animationSpec = ShardySprings.effectsDefault(reduceMotion)) + slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = ShardySprings.spatialSlow(reduceMotion),
                                initialOffset = { it / 14 }
                            )
                        },
                        popExitTransition = { fadeOut(animationSpec = ShardySprings.effectsFast(reduceMotion)) }
                    ) {
            composable(NavRoutes.HOME) {
                HomeScreen(
                    modelManager = container.modelManager,
                    tokenStore = container.secureTokenStore,
                    preferencesRepository = container.preferencesRepository,
                    onOpenRecord = { navController.navigate(NavRoutes.RECORD) },
                    onOpenFile = { navController.navigate(NavRoutes.FILE) },
                    onOpenChatOffline = {
                        container.activeChatModeName.value = "OFFLINE"
                        navController.navigate(NavRoutes.chat(sessionId = container.activeChatSessionId.value, mode = "OFFLINE")) {
                            launchSingleTop = true
                        }
                    },
                    onOpenChatOnline = {
                        container.activeChatModeName.value = "ONLINE"
                        navController.navigate(NavRoutes.chat(sessionId = container.activeChatSessionId.value, mode = "ONLINE")) {
                            launchSingleTop = true
                        }
                    },
                    onOpenAgent = { navigateToTab(NavRoutes.AGENT) },
                    onOpenMinecraftSkin = { navController.navigate(NavRoutes.MINECRAFT_SKIN) },
                    onOpenTranslate = { navController.navigate(NavRoutes.TRANSLATE) },
                    onOpenSmartNote = { navController.navigate(NavRoutes.SMART_NOTE) },
                    onOpenSubtitle = { navController.navigate(NavRoutes.SUBTITLE) },
                    onOpenOcr = { navController.navigate(NavRoutes.OCR) },
                    onOpenTextTools = { navController.navigate(NavRoutes.TEXT_TOOLS) },
                    onOpenTts = { navController.navigate(NavRoutes.TTS) },
                    onOpenSemanticSearch = { navController.navigate(NavRoutes.SEMANTIC_SEARCH) },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onOpenMonitor = { navController.navigate(NavRoutes.MONITOR) },
                    onOpenTokenSetup = { navController.navigate(NavRoutes.TOKEN_SETUP) },
                    onShowMessage = showMessage
                )
            }

            composable(
                route = NavRoutes.CHAT,
                arguments = listOf(
                    navArgument("sessionId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("mode") {
                        type = NavType.StringType
                        defaultValue = "OFFLINE"
                    }
                )
            ) { entry ->
                val sessionId = entry.arguments?.getLong("sessionId")?.takeIf { it > 0L }
                    ?: container.activeChatSessionId.value
                val modeArg = entry.arguments?.getString("mode") ?: container.activeChatModeName.value
                val initialMode = if (sessionId != null) null else ChatMode.fromDb(modeArg)
                val pendingDraft by container.pendingChatDraft.collectAsState()
                ChatScreen(
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver,
                    preferencesRepository = container.preferencesRepository,
                    tokenStore = container.secureTokenStore,
                    onlineClient = container.shardyOnlineClient,
                    llamaEngine = container.llamaEngine,
                    tinyAsrEngine = container.tinyAsrEngine,
                    audioRecorder = container.audioRecorder,
                    chatRepository = container.chatRepository,
                    ttsSpeaker = container.ttsSpeaker,
                    initialSessionId = sessionId,
                    initialMode = initialMode,
                    initialDraftText = pendingDraft,
                    onDraftConsumed = { container.pendingChatDraft.value = null },
                    outputFontSizeSp = outputFontSizeSp,
                    showBackButton = false,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onOpenTokenSetup = { navController.navigate(NavRoutes.TOKEN_SETUP) },
                    onShowMessage = showMessage,
                    onSessionChanged = { sid -> container.activeChatSessionId.value = sid },
                    onModeChanged = { m -> container.activeChatModeName.value = m }
                )
            }

            composable(NavRoutes.AGENT) {
                val pendingAgentDraft by container.pendingAgentTextDraft.collectAsState()
                AgentScreen(
                    modelManager = container.modelManager,
                    llamaEngine = container.llamaEngine,
                    tinyAsrEngine = container.tinyAsrEngine,
                    fileAsr = container.multiModelFileAsr,
                    audioRecorder = container.audioRecorder,
                    historyRepository = container.historyRepository,
                    chatRepository = container.chatRepository,
                    initialAgentTextDraft = pendingAgentDraft,
                    onDraftConsumed = { container.pendingAgentTextDraft.value = null },
                    outputFontSizeSp = outputFontSizeSp,
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onSendToChat = sendTextToChat,
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.HISTORY) {
                HistoryScreen(
                    historyRepository = container.historyRepository,
                    chatRepository = container.chatRepository,
                    onOpenResult = { id -> navController.navigate(NavRoutes.result(id)) },
                    onOpenChatSession = { sessionId ->
                        container.activeChatSessionId.value = sessionId
                        navController.navigate(NavRoutes.chat(sessionId = sessionId))
                    },
                    onOpenSemanticSearch = { navController.navigate(NavRoutes.SEMANTIC_SEARCH) },
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.SETTINGS) {
                SettingsScreen(
                    preferencesRepository = container.preferencesRepository,
                    historyRepository = container.historyRepository,
                    chatRepository = container.chatRepository,
                    embeddingCacheDao = container.embeddingCacheDao,
                    modelManager = container.modelManager,
                    tokenStore = container.secureTokenStore,
                    onlineSttClient = container.onlineSttClient,
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onOpenMonitor = { navController.navigate(NavRoutes.MONITOR) },
                    onOpenTokenSetup = { navController.navigate(NavRoutes.TOKEN_SETUP) },
                    onOpenVoiceLexicon = { navController.navigate(NavRoutes.VOICE_LEXICON) },
                    onOpenAbout = { navController.navigate(NavRoutes.ABOUT) },
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.MONITOR) {
                com.offlineai.app.ui.screens.monitor.LiveMonitorScreen(
                    sampler = container.liveMonitor,
                    modelManager = container.modelManager,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(NavRoutes.RECORD) {
                RecordScreen(
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver,
                    engine = container.tinyAsrEngine,
                    audioRecorder = container.audioRecorder,
                    historyRepository = container.historyRepository,
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onOpenResult = { id ->
                        navController.navigate(NavRoutes.result(id)) {
                            popUpTo(NavRoutes.RECORD) { inclusive = true }
                        }
                    }
                )
            }

            composable(NavRoutes.FILE) {
                FileScreen(
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver,
                    engine = container.multiModelFileAsr,
                    historyRepository = container.historyRepository,
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onOpenResult = { id -> navController.navigate(NavRoutes.result(id)) },
                    onlineSttClient = container.onlineSttClient,
                    preferencesRepository = container.preferencesRepository,
                    tokenStore = container.secureTokenStore
                )
            }

            composable(NavRoutes.TRANSLATE) {
                val pendingTranslate by container.pendingTranslateDraft.collectAsState()
                TranslateScreen(
                    modelManager = container.modelManager,
                    llamaEngine = container.llamaEngine,
                    tinyAsrEngine = container.tinyAsrEngine,
                    audioRecorder = container.audioRecorder,
                    ttsSpeaker = container.ttsSpeaker,
                    historyRepository = container.historyRepository,
                    initialDraftText = pendingTranslate,
                    onDraftConsumed = { container.pendingTranslateDraft.value = null },
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onOpenOcrForTranslate = { navController.navigate(NavRoutes.OCR) },
                    onSendToChat = sendTextToChat,
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.TEXT_TOOLS) {
                val pendingText by container.pendingTextToolsDraft.collectAsState()
                TextToolsScreen(
                    modelManager = container.modelManager,
                    llamaEngine = container.llamaEngine,
                    historyRepository = container.historyRepository,
                    initialDraftText = pendingText,
                    onDraftConsumed = { container.pendingTextToolsDraft.value = null },
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onSendToChat = sendTextToChat,
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.SUBTITLE) {
                SubtitleScreen(
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver,
                    fileAsr = container.multiModelFileAsr,
                    historyRepository = container.historyRepository,
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onSendToChat = sendTextToChat,
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.SMART_NOTE) {
                SmartNoteScreen(
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver,
                    tinyAsrEngine = container.tinyAsrEngine,
                    llamaEngine = container.llamaEngine,
                    audioRecorder = container.audioRecorder,
                    historyRepository = container.historyRepository,
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onSendToChat = sendTextToChat,
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.OCR) {
                OcrScreen(
                    modelManager = container.modelManager,
                    ocrEngine = container.offlineOcrEngine,
                    historyRepository = container.historyRepository,
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onSendToChat = sendTextToChat,
                    onSendToTranslate = sendTextToTranslate,
                    onSendToSummary = sendTextToSummary,
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.TTS) {
                val pendingTts by container.pendingTtsText.collectAsState()
                val pendingAutoPlay by container.pendingTtsAutoPlay.collectAsState()
                TtsScreen(
                    ttsSpeaker = container.ttsSpeaker,
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver,
                    preferencesRepository = container.preferencesRepository,
                    initialText = pendingTts,
                    autoPlayPending = pendingAutoPlay,
                    onTextConsumed = {
                        container.pendingTtsText.value = null
                        container.pendingTtsAutoPlay.value = false
                    },
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.SEMANTIC_SEARCH) {
                SemanticSearchScreen(
                    modelManager = container.modelManager,
                    searchEngine = container.semanticSearchEngine,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navController.navigate(NavRoutes.MODELS) },
                    onOpenResult = { id -> navController.navigate(NavRoutes.result(id)) },
                    onOpenChatSession = { sessionId -> navController.navigate(NavRoutes.chat(sessionId = sessionId)) }
                )
            }

            composable(NavRoutes.MINECRAFT_SKIN) {
                MinecraftSkinScreen(
                    skinRepository = container.minecraftSkinRepository,
                    onBack = { navController.popBackStack() },
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.VOICE_LEXICON) {
                VoiceLexiconScreen(
                    lexiconRepository = container.floatingLexiconRepository,
                    onBack = { navController.popBackStack() },
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.MODELS) {
                ModelsScreen(
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver,
                    onBack = { navController.popBackStack() },
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.TOKEN_SETUP) {
                TokenSetupScreen(
                    tokenStore = container.secureTokenStore,
                    onlineClient = container.shardyOnlineClient,
                    onBack = { navController.popBackStack() },
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.ABOUT) {
                AboutScreen(onBack = { navController.popBackStack() })
            }

            composable(
                route = NavRoutes.RESULT,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: -1L
                ResultScreen(
                    transcriptionId = id,
                    historyRepository = container.historyRepository,
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onSendToChat = sendTextToChat,
                    onSendToTranslate = sendTextToTranslate,
                    onSendToSummary = sendTextToSummary,
                    onSendToAgent = sendTextToAgent,
                    onShowMessage = showMessage
                )
            }
                    }
                    if (isClassicDocked && showBottomBar) {
                        ShardyFloatingBottomBar(
                            tabs = MainBottomTabs,
                            currentRoute = normalizedTabRoute,
                            onSelectTab = { tab -> navigateToTab(tab.navigateRoute) },
                            onOpenSearch = { navController.navigate(NavRoutes.SEMANTIC_SEARCH) { launchSingleTop = true } }
                        )
                    }
                }
            }

            // LAYER 1: Floating Liquid Glass / Bento / Pixel Bottom Bar + Detached Search (floats OVER content!)
            if (!isClassicDocked && showBottomBar) {
                ShardyFloatingBottomBar(
                    tabs = MainBottomTabs,
                    currentRoute = normalizedTabRoute,
                    onSelectTab = { tab -> navigateToTab(tab.navigateRoute) },
                    onOpenSearch = { navController.navigate(NavRoutes.SEMANTIC_SEARCH) { launchSingleTop = true } },
                    backdropState = backdropState,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            // Snackbar always cleanly ABOVE the floating bottom bar — never overlaps navigation!
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(
                        bottom = if (showBottomBar) 92.dp else 18.dp,
                        start = 14.dp,
                        end = 14.dp
                    )
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
