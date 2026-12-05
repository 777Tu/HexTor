package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.BrowserViewModel
import com.example.ui.screens.AiModelsScreen
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.CircuitInspectorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpoofingConfigScreen
import com.example.ui.screens.TabsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.WebsiteFootprintScreen
import com.example.ui.theme.DeepOnionTheme

const val ROUTE_BROWSER = "browser"
const val ROUTE_TABS = "tabs"
const val ROUTE_CIRCUIT = "circuit"
const val ROUTE_VAULT = "vault"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_FOOTPRINT = "footprint"
const val ROUTE_SPOOFING = "spoofing"
const val ROUTE_AI_MODELS = "ai_models"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialUri = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString
        setContent {
            DeepOnionTheme(darkTheme = true) {
                DeepOnionApp(initialUrl = initialUri)
            }
        }
    }
}

@Composable
fun DeepOnionApp(
    initialUrl: String? = null,
    viewModel: BrowserViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            viewModel.navigateActiveTab(initialUrl)
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_BROWSER,
    ) {
        composable(ROUTE_BROWSER) {
            BrowserScreen(
                uiState = uiState,
                settings = settings,
                bookmarks = bookmarks,
                viewModel = viewModel,
                onOpenTabs = { navController.navigate(ROUTE_TABS) },
                onOpenCircuit = { navController.navigate(ROUTE_CIRCUIT) },
                onOpenVault = { navController.navigate(ROUTE_VAULT) },
                onOpenFootprint = { navController.navigate(ROUTE_FOOTPRINT) },
                onOpenSpoofing = { navController.navigate(ROUTE_SPOOFING) },
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                onOpenAiModels = { navController.navigate(ROUTE_AI_MODELS) },
            )
        }
        composable(ROUTE_TABS) {
            TabsScreen(
                tabs = uiState.tabs,
                activeTabIndex = uiState.activeTabIndex,
                onSelectTab = viewModel::selectTab,
                onCloseTab = viewModel::closeTab,
                onNewTab = viewModel::addNewBlankTab,
                onBurnAll = viewModel::burnIdentityAndRotateCircuit,
                onBack = { navController.popBackStack() },
            )
        }
        composable(ROUTE_CIRCUIT) {
            CircuitInspectorScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(ROUTE_VAULT) {
            @Suppress("DEPRECATION")
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            VaultScreen(
                bookmarks = bookmarks,
                history = history,
                ephemeralGhostMode = settings.ephemeralGhostMode,
                tempEmailSession = uiState.tempEmailSession,
                isGeneratingTempEmail = uiState.isGeneratingTempEmail,
                tempMailShortcuts = viewModel.tempMailShortcuts,
                onGenerateTempEmail = {
                    viewModel.generateTempEmail { addr ->
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(addr))
                    }
                },
                onRefreshTempInbox = viewModel::refreshTempInbox,
                onNotifyCopied = viewModel::showBanner,
                onOpenUrl = { url -> viewModel.navigateActiveTab(url) },
                onAddBookmark = viewModel::addManualBookmark,
                onDeleteBookmark = viewModel::deleteBookmark,
                onDeleteHistory = viewModel::deleteHistoryItem,
                onClearHistory = viewModel::clearHistory,
                onBack = { navController.popBackStack() },
            )
        }
        composable(ROUTE_FOOTPRINT) {
            WebsiteFootprintScreen(
                settings = settings,
                uiState = uiState,
                onOpenSpoofingConfig = { navController.navigate(ROUTE_SPOOFING) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(ROUTE_SPOOFING) {
            SpoofingConfigScreen(
                settings = settings,
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                settings = settings,
                uiState = uiState,
                viewModel = viewModel,
                onOpenFootprint = { navController.navigate(ROUTE_FOOTPRINT) },
                onOpenSpoofing = { navController.navigate(ROUTE_SPOOFING) },
                onOpenAiModels = { navController.navigate(ROUTE_AI_MODELS) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(ROUTE_AI_MODELS) {
            AiModelsScreen(
                settings = settings,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
