package com.offlineai.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.offlineai.app.AppContainer
import com.offlineai.app.ui.screens.chat.ChatScreen
import com.offlineai.app.ui.screens.file.FileScreen
import com.offlineai.app.ui.screens.history.HistoryScreen
import com.offlineai.app.ui.screens.home.HomeScreen
import com.offlineai.app.ui.screens.models.ModelsScreen
import com.offlineai.app.ui.screens.record.RecordScreen
import com.offlineai.app.ui.screens.result.ResultScreen
import com.offlineai.app.ui.screens.settings.SettingsScreen
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.LocalExtendedColors
import kotlinx.coroutines.launch

@Composable
fun OfflineAiRoot(
    container: AppContainer,
    outputFontSizeSp: Float
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = MainBottomTabs.any { it.route == currentRoute }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    MainBottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.labelFa
                                )
                            },
                            label = {
                                Text(
                                    text = tab.labelFa,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BrandCyan,
                                selectedTextColor = BrandCyan,
                                indicatorColor = BrandCyan.copy(alpha = 0.14f),
                                unselectedIconColor = LocalExtendedColors.current.textMuted,
                                unselectedTextColor = LocalExtendedColors.current.textMuted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = NavRoutes.HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition = {
                fadeIn(animationSpec = tween(220)) + slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(240),
                    initialOffset = { it / 10 }
                )
            },
            exitTransition = {
                fadeOut(animationSpec = tween(180))
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(220)) + slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(240),
                    initialOffset = { it / 10 }
                )
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(180))
            }
        ) {
            composable(NavRoutes.HOME) {
                HomeScreen(
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver,
                    onOpenRecord = { navController.navigate(NavRoutes.RECORD) },
                    onOpenFile = { navController.navigate(NavRoutes.FILE) },
                    onOpenChat = { navController.navigate(NavRoutes.chat()) },
                    onOpenModels = { navigateToTab(NavRoutes.MODELS) }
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
                    onOpenModels = { navigateToTab(NavRoutes.MODELS) },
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
                    engine = container.tinyAsrEngine,
                    historyRepository = container.historyRepository,
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navigateToTab(NavRoutes.MODELS) },
                    onOpenResult = { id -> navController.navigate(NavRoutes.result(id)) }
                )
            }

            composable(
                route = NavRoutes.CHAT,
                arguments = listOf(
                    navArgument("sessionId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { entry ->
                val sessionId = entry.arguments?.getLong("sessionId")?.takeIf { it > 0L }
                val pendingDraft by container.pendingChatDraft.collectAsState()
                ChatScreen(
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver,
                    llamaEngine = container.llamaEngine,
                    tinyAsrEngine = container.tinyAsrEngine,
                    audioRecorder = container.audioRecorder,
                    chatRepository = container.chatRepository,
                    ttsSpeaker = container.ttsSpeaker,
                    initialSessionId = sessionId,
                    initialDraftText = pendingDraft,
                    onDraftConsumed = { container.pendingChatDraft.value = null },
                    outputFontSizeSp = outputFontSizeSp,
                    onBack = { navController.popBackStack() },
                    onOpenModels = { navigateToTab(NavRoutes.MODELS) },
                    onShowMessage = showMessage
                )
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
                    onSendToChat = { text ->
                        container.pendingChatDraft.value = text
                        navController.navigate(NavRoutes.chat())
                    },
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.HISTORY) {
                HistoryScreen(
                    historyRepository = container.historyRepository,
                    chatRepository = container.chatRepository,
                    onOpenResult = { id -> navController.navigate(NavRoutes.result(id)) },
                    onOpenChatSession = { sessionId -> navController.navigate(NavRoutes.chat(sessionId)) },
                    onShowMessage = showMessage
                )
            }

            composable(NavRoutes.MODELS) {
                ModelsScreen(
                    modelManager = container.modelManager,
                    connectivityObserver = container.connectivityObserver
                )
            }

            composable(NavRoutes.SETTINGS) {
                SettingsScreen(
                    preferencesRepository = container.preferencesRepository,
                    historyRepository = container.historyRepository,
                    chatRepository = container.chatRepository,
                    onShowMessage = showMessage
                )
            }
        }
    }
}
