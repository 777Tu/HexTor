package com.example.ui

import android.app.Application
import android.webkit.SslErrorHandler
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.LocalDiagnosticAiRepository
import com.example.data.ai.OnionAiRepository
import com.example.data.ai.OnionAnalysisResult
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.RoutingMode
import com.example.data.preferences.SearchEngineOption
import com.example.data.repository.BrowserRepository
import com.example.data.repository.RawPageInspection
import com.example.nativebridge.OnionNativeEngine
import com.example.nativebridge.RelayTelemetry
import com.example.tor.EmbeddedTorLifecycle
import com.example.tor.EmbeddedTorState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Start Page",
    val url: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isGhostTab: Boolean = true,
    val waitingForTor: Boolean = false,
)

data class SslWarningPrompt(
    val host: String,
    val message: String,
    val handler: SslErrorHandler,
)

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabIndex: Int = 0,
    val addressBarText: String = "",
    val telemetry: RelayTelemetry = RelayTelemetry(
        engineName = if (OnionNativeEngine.isNativeLoaded) "C++17 Native POSIX/SOCKS5" else "Kotlin/JVM Relay",
        isNativeCpp = OnionNativeEngine.isNativeLoaded,
        running = false,
        localPort = 0,
        useTorSocks = true,
        socksHost = "127.0.0.1",
        socksPort = 9050,
        bytesIn = 0L,
        bytesOut = 0L,
        totalConnections = 0L,
        activeStreams = 0L,
        circuitId = 0L,
        epoch = 1L,
        guardHop = "----",
        middleHop = "----",
        exitHop = "----",
        lastTarget = "none",
    ),
    val torState: EmbeddedTorState = EmbeddedTorState(),
    val torSocksReachable: Boolean = false,
    val statusBanner: String? = null,
    val sslPrompt: SslWarningPrompt? = null,
    val inspection: RawPageInspection? = null,
    val isInspecting: Boolean = false,
    val onionValidationInput: String = "",
    val onionValidationResult: Boolean? = null,
    val cellSelfTestPassed: Boolean? = null,
    val aiQueryInput: String = "",
    val aiAnalysisResult: OnionAnalysisResult? = null,
    val isAiAnalyzing: Boolean = false,
) {
    val activeTab: BrowserTab
        get() = tabs.getOrElse(activeTabIndex) { tabs.first() }
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BrowserRepository(application)
    private val aiRepository: OnionAiRepository = LocalDiagnosticAiRepository()
    private val webViewMap = mutableMapOf<String, WebView>()

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val settings: StateFlow<BrowserSettings> = repository.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        BrowserSettings(),
    )

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val history: StateFlow<List<HistoryEntity>> = repository.historyFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultBookmarks()
        }

        // Auto-start embedded Tor if enabled by settings
        viewModelScope.launch {
            settings.collect { s ->
                if (s.useEmbeddedTor) {
                    if (repository.torStateFlow.value.lifecycle == EmbeddedTorLifecycle.OFF) {
                        repository.embeddedTor.startIfNeeded()
                    }
                } else {
                    if (repository.torStateFlow.value.lifecycle != EmbeddedTorLifecycle.OFF) {
                        repository.embeddedTor.stop()
                    }
                }
            }
        }

        // Keep C++/JVM relay synchronized with settings + live embedded Tor SOCKS listener
        viewModelScope.launch {
            combine(settings, repository.torStateFlow) { s, tor -> s to tor }
                .collect { (currentSettings, torState) ->
                    try {
                        val port = withContext(Dispatchers.IO) {
                            repository.startOrSyncRelay(currentSettings, torState)
                        }
                        repository.applyWebViewProxy(port)

                        val (upstreamHost, upstreamPort) = repository.resolveUpstreamSocks(currentSettings, torState)
                        val torUp = if (currentSettings.useEmbeddedTor) {
                            torState.isReady
                        } else {
                            withContext(Dispatchers.IO) {
                                repository.checkSocksDaemonReachable(upstreamHost, upstreamPort)
                            }
                        }

                        val telemetry = withContext(Dispatchers.IO) {
                            repository.getTelemetry()
                        }

                        var releasedTabUrls: List<Pair<String, String>> = emptyList()
                        _uiState.update { state ->
                            val updatedTabs = if (torUp && state.tabs.any { it.waitingForTor }) {
                                val released = mutableListOf<Pair<String, String>>()
                                state.tabs.map { tab ->
                                    if (tab.waitingForTor) {
                                        released += tab.id to tab.url
                                        tab.copy(waitingForTor = false, isLoading = true, progress = 15)
                                    } else {
                                        tab
                                    }
                                }.also { releasedTabUrls = released }
                            } else {
                                state.tabs
                            }

                            state.copy(
                                tabs = updatedTabs,
                                telemetry = telemetry.copy(
                                    localPort = if (port > 0) port else telemetry.localPort,
                                ),
                                torState = torState,
                                torSocksReachable = torUp,
                            )
                        }

                        // If any already-mounted WebView was queued, load its URL now
                        releasedTabUrls.forEach { (tabId, url) ->
                            if (url.isNotBlank()) {
                                webViewMap[tabId]?.loadUrl(url)
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                    }
                }
        }

        // Periodic telemetry poll
        viewModelScope.launch {
            while (true) {
                delay(2000)
                try {
                    val currentSettings = settings.value
                    val torState = repository.torStateFlow.value
                    val (upstreamHost, upstreamPort) = repository.resolveUpstreamSocks(currentSettings, torState)
                    val (torUp, telemetry) = withContext(Dispatchers.IO) {
                        val up = if (currentSettings.useEmbeddedTor) {
                            torState.isReady
                        } else {
                            repository.checkSocksDaemonReachable(upstreamHost, upstreamPort)
                        }
                        val tel = repository.getTelemetry()
                        up to tel
                    }
                    _uiState.update {
                        it.copy(
                            telemetry = telemetry,
                            torState = torState,
                            torSocksReachable = torUp,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun registerWebView(tabId: String, webView: WebView) {
        webViewMap[tabId] = webView
    }

    fun getWebView(tabId: String): WebView? = webViewMap[tabId]

    fun onAddressBarChanged(value: String) {
        _uiState.update { it.copy(addressBarText = value) }
    }

    fun navigateActiveTab(rawInput: String) {
        val currentSettings = settings.value
        val resolvedUrl = repository.normalizeInputToUrl(
            rawInput = rawInput,
            searchEngine = currentSettings.searchEngine,
            customSearchTemplate = currentSettings.customSearchUrl,
        )
        if (resolvedUrl.isBlank()) return

        val torState = repository.torStateFlow.value
        val needsTor = resolvedUrl.contains(".onion", ignoreCase = true) ||
            currentSettings.routingMode == RoutingMode.TOR_SOCKS5

        val shouldWaitForEmbeddedTor = currentSettings.useEmbeddedTor && needsTor && !torState.isReady
        if (currentSettings.useEmbeddedTor && needsTor && !torState.isReady) {
            repository.embeddedTor.startIfNeeded()
        }

        val tab = _uiState.value.activeTab
        _uiState.update { state ->
            val updated = state.tabs.mapIndexed { idx, t ->
                if (idx == state.activeTabIndex) {
                    t.copy(
                        url = resolvedUrl,
                        title = resolvedUrl,
                        isLoading = true,
                        progress = if (shouldWaitForEmbeddedTor) torState.bootstrapPercent.coerceAtLeast(5) else 10,
                        waitingForTor = shouldWaitForEmbeddedTor,
                    )
                } else t
            }
            state.copy(tabs = updated, addressBarText = resolvedUrl)
        }

        if (!shouldWaitForEmbeddedTor) {
            webViewMap[tab.id]?.loadUrl(resolvedUrl)
        }
    }

    fun proceedDirectBypassingTorWait() {
        val tab = _uiState.value.activeTab
        if (tab.url.isBlank() || tab.url.contains(".onion", ignoreCase = true)) return
        viewModelScope.launch {
            repository.preferences.update { it.copy(routingMode = RoutingMode.DIRECT_UNFILTERED) }
            _uiState.update { state ->
                val updated = state.tabs.mapIndexed { idx, t ->
                    if (idx == state.activeTabIndex) t.copy(waitingForTor = false, isLoading = true, progress = 10) else t
                }
                state.copy(tabs = updated)
            }
            webViewMap[tab.id]?.loadUrl(tab.url)
        }
    }

    fun retryEmbeddedTor() {
        repository.embeddedTor.stop()
        viewModelScope.launch {
            delay(250)
            repository.embeddedTor.startIfNeeded()
        }
    }

    fun openUrlInNewTab(url: String) {
        val currentSettings = settings.value
        val resolved = repository.normalizeInputToUrl(
            url,
            currentSettings.searchEngine,
            currentSettings.customSearchUrl,
        )
        val torState = repository.torStateFlow.value
        val needsTor = resolved.contains(".onion", ignoreCase = true) ||
            currentSettings.routingMode == RoutingMode.TOR_SOCKS5
        val waitForTor = resolved.isNotBlank() && currentSettings.useEmbeddedTor && needsTor && !torState.isReady
        if (waitForTor) {
            repository.embeddedTor.startIfNeeded()
        }

        val newTab = BrowserTab(
            title = resolved.ifBlank { "Start Page" },
            url = resolved,
            isLoading = resolved.isNotBlank(),
            isGhostTab = currentSettings.ephemeralGhostMode,
            waitingForTor = waitForTor,
        )
        _uiState.update { state ->
            val nextTabs = state.tabs + newTab
            state.copy(
                tabs = nextTabs,
                activeTabIndex = nextTabs.lastIndex,
                addressBarText = resolved,
            )
        }
    }

    fun addNewBlankTab() {
        val newTab = BrowserTab(isGhostTab = settings.value.ephemeralGhostMode)
        _uiState.update { state ->
            val nextTabs = state.tabs + newTab
            state.copy(
                tabs = nextTabs,
                activeTabIndex = nextTabs.lastIndex,
                addressBarText = "",
            )
        }
    }

    fun selectTab(index: Int) {
        if (index !in _uiState.value.tabs.indices) return
        val target = _uiState.value.tabs[index]
        _uiState.update {
            it.copy(
                activeTabIndex = index,
                addressBarText = target.url,
            )
        }
    }

    fun closeTab(index: Int) {
        val currentTabs = _uiState.value.tabs
        if (index !in currentTabs.indices) return
        val closing = currentTabs[index]
        webViewMap.remove(closing.id)?.destroy()

        if (currentTabs.size == 1) {
            val fresh = BrowserTab(isGhostTab = settings.value.ephemeralGhostMode)
            _uiState.update {
                it.copy(tabs = listOf(fresh), activeTabIndex = 0, addressBarText = "")
            }
            return
        }

        val remaining = currentTabs.filterIndexed { i, _ -> i != index }
        val nextActive = _uiState.value.activeTabIndex.coerceAtMost(remaining.lastIndex)
        _uiState.update {
            it.copy(
                tabs = remaining,
                activeTabIndex = nextActive,
                addressBarText = remaining[nextActive].url,
            )
        }
    }

    fun goHomeInActiveTab() {
        val tab = _uiState.value.activeTab
        webViewMap[tab.id]?.stopLoading()
        _uiState.update { state ->
            val updated = state.tabs.mapIndexed { idx, t ->
                if (idx == state.activeTabIndex) {
                    t.copy(url = "", title = "Start Page", isLoading = false, progress = 0, waitingForTor = false)
                } else t
            }
            state.copy(tabs = updated, addressBarText = "")
        }
    }

    fun goBack(): Boolean {
        val tab = _uiState.value.activeTab
        val wv = webViewMap[tab.id]
        return if (wv != null && wv.canGoBack()) {
            wv.goBack()
            true
        } else if (tab.url.isNotBlank()) {
            goHomeInActiveTab()
            true
        } else {
            false
        }
    }

    fun goForward() {
        val tab = _uiState.value.activeTab
        webViewMap[tab.id]?.let { if (it.canGoForward()) it.goForward() }
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab
        if (tab.waitingForTor) {
            retryEmbeddedTor()
            return
        }
        val wv = webViewMap[tab.id] ?: return
        if (tab.isLoading) {
            wv.stopLoading()
        } else if (tab.url.isNotBlank()) {
            wv.reload()
        }
    }

    fun onWebPageStarted(tabId: String, url: String) {
        _uiState.update { state ->
            val isActive = state.activeTab.id == tabId
            val updated = state.tabs.map { t ->
                if (t.id == tabId) t.copy(url = url, isLoading = true, progress = 15) else t
            }
            state.copy(
                tabs = updated,
                addressBarText = if (isActive) url else state.addressBarText,
            )
        }
    }

    fun onWebProgressChanged(tabId: String, progress: Int) {
        _uiState.update { state ->
            val updated = state.tabs.map { t ->
                if (t.id == tabId) t.copy(progress = progress, isLoading = progress in 1..99) else t
            }
            state.copy(tabs = updated)
        }
    }

    fun onWebPageFinished(tabId: String, url: String, title: String?, canBack: Boolean, canFwd: Boolean) {
        val cleanTitle = title?.takeIf { it.isNotBlank() } ?: url
        _uiState.update { state ->
            val isActive = state.activeTab.id == tabId
            val updated = state.tabs.map { t ->
                if (t.id == tabId) {
                    t.copy(
                        url = url,
                        title = cleanTitle,
                        isLoading = false,
                        progress = 100,
                        canGoBack = canBack,
                        canGoForward = canFwd,
                    )
                } else t
            }
            state.copy(
                tabs = updated,
                addressBarText = if (isActive) url else state.addressBarText,
            )
        }
        viewModelScope.launch {
            repository.recordVisit(cleanTitle, url, settings.value.ephemeralGhostMode)
        }
    }

    fun onSslError(host: String, errorDesc: String, handler: SslErrorHandler) {
        _uiState.update {
            it.copy(sslPrompt = SslWarningPrompt(host = host, message = errorDesc, handler = handler))
        }
    }

    fun resolveSslPrompt(proceed: Boolean) {
        val prompt = _uiState.value.sslPrompt ?: return
        if (proceed) prompt.handler.proceed() else prompt.handler.cancel()
        _uiState.update { it.copy(sslPrompt = null) }
    }

    fun toggleBookmarkForActiveTab() {
        val tab = _uiState.value.activeTab
        if (tab.url.isBlank()) return
        viewModelScope.launch {
            val added = repository.toggleBookmark(tab.title, tab.url)
            _uiState.update {
                it.copy(statusBanner = if (added) "Bookmarked ${tab.title}" else "Removed bookmark")
            }
        }
    }

    fun addManualBookmark(title: String, url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            repository.addBookmark(title, url)
            _uiState.update { it.copy(statusBanner = "Saved bookmark") }
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _uiState.update { it.copy(statusBanner = "Local history wiped") }
        }
    }

    fun burnIdentityAndRotateCircuit() {
        viewModelScope.launch {
            val activeId = _uiState.value.activeTab.id
            val summary = repository.burnIdentity(settings.value.useEmbeddedTor) { webViewMap[activeId] }
            _uiState.update {
                it.copy(
                    telemetry = repository.getTelemetry(),
                    statusBanner = "Identity burned • $summary",
                )
            }
        }
    }

    fun inspectActiveOrUrl(targetUrl: String) {
        val urlToInspect = targetUrl.ifBlank { _uiState.value.activeTab.url }
        if (urlToInspect.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Open a page or enter a URL first to inspect headers") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isInspecting = true) }
            val result = repository.inspectRawUrl(urlToInspect, _uiState.value.telemetry.localPort)
            _uiState.update { it.copy(inspection = result, isInspecting = false) }
        }
    }

    fun onOnionValidationInput(input: String) {
        val trimmed = input.trim()
        val valid = if (trimmed.isNotEmpty()) OnionNativeEngine.validateOnionAddress(trimmed) else null
        _uiState.update { it.copy(onionValidationInput = input, onionValidationResult = valid) }
    }

    fun runCellSelfTest() {
        viewModelScope.launch(Dispatchers.Default) {
            val passed = OnionNativeEngine.runOnionCellSelfTest()
            _uiState.update {
                it.copy(
                    cellSelfTestPassed = passed,
                    statusBanner = if (passed) {
                        "3-Hop ChaCha20 514B Tor Cell wrap/peel verified"
                    } else {
                        "Cell self-test failed"
                    },
                )
            }
        }
    }

    fun onAiQueryChanged(query: String) {
        _uiState.update { it.copy(aiQueryInput = query) }
    }

    fun runDiagnosticAnalysis() {
        viewModelScope.launch {
            _uiState.update { it.copy(isAiAnalyzing = true) }
            val result = withContext(Dispatchers.Default) {
                aiRepository.analyzeTarget(
                    query = _uiState.value.aiQueryInput,
                    currentUrl = _uiState.value.activeTab.url,
                    headersPreview = _uiState.value.inspection?.headers.orEmpty(),
                    telemetry = repository.getTelemetry(),
                )
            }
            _uiState.update { it.copy(aiAnalysisResult = result, isAiAnalyzing = false) }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    // --- Settings mutators ---
    fun setRoutingMode(mode: RoutingMode) {
        viewModelScope.launch {
            repository.preferences.update { it.copy(routingMode = mode) }
        }
    }

    fun setUseEmbeddedTor(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.update { it.copy(useEmbeddedTor = enabled) }
        }
    }

    fun updateSocksConfig(host: String, port: Int) {
        viewModelScope.launch {
            repository.preferences.update {
                it.copy(socksHost = host.trim().ifBlank { "127.0.0.1" }, socksPort = port.coerceIn(1, 65535))
            }
            _uiState.update { it.copy(statusBanner = "Updated SOCKS5 upstream to $host:$port") }
        }
    }

    fun setEphemeralGhostMode(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.update { it.copy(ephemeralGhostMode = enabled) } }
    }

    fun setJavascriptEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.update { it.copy(javascriptEnabled = enabled) } }
    }

    fun setDesktopUserAgent(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.update { it.copy(desktopUserAgent = enabled) } }
    }

    fun setBlockThirdPartyCookies(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.update { it.copy(blockThirdPartyCookies = enabled) } }
    }

    fun setStripReferer(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.update { it.copy(stripReferer = enabled) } }
    }

    fun setSearchEngine(option: SearchEngineOption) {
        viewModelScope.launch { repository.preferences.update { it.copy(searchEngine = option) } }
    }

    fun setCustomSearchUrl(template: String) {
        viewModelScope.launch { repository.preferences.update { it.copy(customSearchUrl = template) } }
    }

    override fun onCleared() {
        super.onCleared()
        webViewMap.values.forEach { it.destroy() }
        webViewMap.clear()
        repository.embeddedTor.stop()
        OnionNativeEngine.stopRelay()
    }
}
