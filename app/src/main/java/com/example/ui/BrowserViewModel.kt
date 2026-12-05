package com.example.ui

import android.app.Application
import android.webkit.SslErrorHandler
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiChatMessage
import com.example.ai.AiModelProfile
import com.example.ai.MultiModelAiClient
import com.example.ai.SiteContentExtractor
import com.example.ai.SiteContextBundle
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
import com.example.data.tempemail.TempEmailRepository
import com.example.data.tempemail.TempEmailSession
import com.example.data.tempemail.TempMailSiteShortcut
import com.example.devtools.WebInspectorInjector
import com.example.nativebridge.OnionNativeEngine
import com.example.nativebridge.RelayTelemetry
import com.example.privacy.SpoofConfig
import com.example.privacy.SpoofProfile
import com.example.privacy.WebSpoofingEngine
import com.example.tor.EmbeddedTorLifecycle
import com.example.tor.EmbeddedTorState
import com.example.translate.TranslateLanguage
import com.example.translate.TranslationRepository
import com.example.translate.TranslationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.util.UUID
import kotlin.coroutines.resume

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Terminal Home",
    val url: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isGhostTab: Boolean = true,
    val waitingForTor: Boolean = false,
    val isTranslated: Boolean = false,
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
    val proxyBoundPort: Int = 0,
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
    // Find in page
    val findInPageVisible: Boolean = false,
    val findQuery: String = "",
    // Translate dialog & state
    val translateDialogVisible: Boolean = false,
    val isTranslatingPage: Boolean = false,
    val customTranslateInput: String = "",
    val customTranslateResult: TranslationResult? = null,
    val isTranslatingCustom: Boolean = false,
    // Temp Email in Vault
    val tempEmailSession: TempEmailSession? = null,
    val isGeneratingTempEmail: Boolean = false,
    // Multi-model BYOK Site Intel & Chat
    val aiSiteIntelVisible: Boolean = false,
    val aiSiteContext: SiteContextBundle? = null,
    val aiSiteMessages: List<AiChatMessage> = emptyList(),
    val aiSiteChatInput: String = "",
    val isFetchingSiteContext: Boolean = false,
    val isAiChatResponding: Boolean = false,
    val aiSiteContextNote: String? = null,
) {
    val activeTab: BrowserTab
        get() = tabs.getOrElse(activeTabIndex) { tabs.first() }
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BrowserRepository(application)
    private val aiRepository: OnionAiRepository = LocalDiagnosticAiRepository()
    private val translationRepository = TranslationRepository()
    private val tempEmailRepository = TempEmailRepository()
    private val webViewMap = mutableMapOf<String, WebView>()

    val tempMailShortcuts: List<TempMailSiteShortcut> = tempEmailRepository.tempGmailShortcuts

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

        viewModelScope.launch {
            combine(settings, repository.torStateFlow) { s, tor -> s to tor }
                .collect { (currentSettings, torState) ->
                    try {
                        val port = withContext(Dispatchers.IO) {
                            repository.startOrSyncRelay(currentSettings, torState)
                        }
                        if (port > 0) {
                            repository.applyWebViewProxy(port) { boundPort ->
                                _uiState.update { state ->
                                    var delayedUrls: List<Pair<String, String>> = emptyList()
                                    val canReleaseNow = state.torSocksReachable || currentSettings.routingMode == RoutingMode.DIRECT_UNFILTERED
                                    val nextTabs = if (canReleaseNow && state.tabs.any { it.waitingForTor }) {
                                        val list = mutableListOf<Pair<String, String>>()
                                        state.tabs.map { tab ->
                                            val needsTor = tab.url.contains(".onion", ignoreCase = true) ||
                                                currentSettings.routingMode == RoutingMode.TOR_SOCKS5
                                            if (tab.waitingForTor && (!needsTor || state.torSocksReachable)) {
                                                list += tab.id to tab.url
                                                tab.copy(waitingForTor = false, isLoading = true, progress = 15)
                                            } else {
                                                tab
                                            }
                                        }.also { delayedUrls = list }
                                    } else {
                                        state.tabs
                                    }
                                    delayedUrls.forEach { (tabId, url) ->
                                        if (url.isNotBlank()) webViewMap[tabId]?.loadUrl(url)
                                    }
                                    state.copy(tabs = nextTabs, proxyBoundPort = boundPort)
                                }
                            }
                        }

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
                            val proxyReady = state.proxyBoundPort > 0
                            val updatedTabs = if (proxyReady && state.tabs.any { it.waitingForTor }) {
                                val released = mutableListOf<Pair<String, String>>()
                                state.tabs.map { tab ->
                                    val needsTor = tab.url.contains(".onion", ignoreCase = true) ||
                                        currentSettings.routingMode == RoutingMode.TOR_SOCKS5
                                    if (tab.waitingForTor && (!needsTor || torUp)) {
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

    fun injectHardeningAndHooks(webView: WebView?) {
        if (webView == null) return
        val s = settings.value
        val epoch = _uiState.value.telemetry.epoch.coerceAtLeast(1L)
        webView.evaluateJavascript(WebInspectorInjector.buildEarlyHooksScript(), null)
        val spoofScript = WebSpoofingEngine.buildAntiFingerprintScript(s.spoofConfig, epoch)
        if (spoofScript.isNotBlank()) {
            webView.evaluateJavascript(spoofScript, null)
        }
    }

    fun toggleErudaInspector() {
        val tab = _uiState.value.activeTab
        val wv = webViewMap[tab.id]
        if (wv == null || tab.url.isBlank()) {
            showBanner("Open a webpage first to attach DevTools")
            return
        }
        wv.evaluateJavascript(WebInspectorInjector.buildEarlyHooksScript(), null)
        wv.evaluateJavascript(WebInspectorInjector.toggleInspectorScript(), null)
    }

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
        val torReady = _uiState.value.torSocksReachable ||
            (currentSettings.useEmbeddedTor && torState.isReady)
        val proxyReady = _uiState.value.proxyBoundPort > 0

        val shouldWaitForTorOrProxy = !proxyReady || (needsTor && !torReady)
        if (needsTor && currentSettings.useEmbeddedTor && !torState.isReady) {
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
                        progress = if (shouldWaitForTorOrProxy) torState.bootstrapPercent.coerceAtLeast(5) else 10,
                        waitingForTor = shouldWaitForTorOrProxy,
                        isTranslated = false,
                    )
                } else t
            }
            state.copy(tabs = updated, addressBarText = resolvedUrl)
        }

        if (!shouldWaitForTorOrProxy) {
            webViewMap[tab.id]?.loadUrl(resolvedUrl)
        }
    }

    fun proceedDirectBypassingTorWait() {
        val tab = _uiState.value.activeTab
        if (tab.url.isBlank() || tab.url.contains(".onion", ignoreCase = true)) return
        viewModelScope.launch {
            repository.preferences.update { it.copy(routingMode = RoutingMode.DIRECT_UNFILTERED) }
            val proxyReady = _uiState.value.proxyBoundPort > 0
            _uiState.update { state ->
                val updated = state.tabs.mapIndexed { idx, t ->
                    if (idx == state.activeTabIndex) {
                        t.copy(waitingForTor = !proxyReady, isLoading = true, progress = 10)
                    } else t
                }
                state.copy(tabs = updated)
            }
            if (proxyReady) {
                webViewMap[tab.id]?.loadUrl(tab.url)
            }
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
        val torReady = _uiState.value.torSocksReachable ||
            (currentSettings.useEmbeddedTor && torState.isReady)
        val proxyReady = _uiState.value.proxyBoundPort > 0
        val waitForTor = resolved.isNotBlank() && (!proxyReady || (needsTor && !torReady))
        if (waitForTor && currentSettings.useEmbeddedTor && !torState.isReady) {
            repository.embeddedTor.startIfNeeded()
        }

        val newTab = BrowserTab(
            title = resolved.ifBlank { "Terminal Home" },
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
        openUrlInNewTab("")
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
                it.copy(
                    tabs = listOf(fresh),
                    activeTabIndex = 0,
                    addressBarText = "",
                )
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
                    t.copy(url = "", title = "Terminal Home", isLoading = false, progress = 0, waitingForTor = false, isTranslated = false)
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
                if (t.id == tabId) t.copy(url = url, isLoading = true, progress = 15, isTranslated = false) else t
            }
            state.copy(
                tabs = updated,
                addressBarText = if (isActive) url else state.addressBarText,
            )
        }
        injectHardeningAndHooks(webViewMap[tabId])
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
        injectHardeningAndHooks(webViewMap[tabId])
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

    // --- Page Zoom ---
    fun adjustPageZoom(delta: Int) {
        viewModelScope.launch {
            repository.preferences.update {
                it.copy(pageZoomPercent = (it.pageZoomPercent + delta).coerceIn(50, 250))
            }
        }
    }

    fun resetPageZoom() {
        viewModelScope.launch {
            repository.preferences.update { it.copy(pageZoomPercent = 100) }
        }
    }

    // --- Find in Page ---
    fun toggleFindInPage(show: Boolean? = null) {
        val next = show ?: !_uiState.value.findInPageVisible
        if (!next) {
            webViewMap[_uiState.value.activeTab.id]?.clearMatches()
        }
        _uiState.update { it.copy(findInPageVisible = next, findQuery = if (!next) "" else it.findQuery) }
    }

    fun onFindQueryChange(query: String) {
        _uiState.update { it.copy(findQuery = query) }
        val wv = webViewMap[_uiState.value.activeTab.id] ?: return
        if (query.isBlank()) wv.clearMatches() else wv.findAllAsync(query)
    }

    fun findNextMatch(forward: Boolean) {
        webViewMap[_uiState.value.activeTab.id]?.findNext(forward)
    }

    // --- Translation ---
    fun setTranslateDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(translateDialogVisible = visible) }
    }

    fun setTranslateTargetLanguage(lang: TranslateLanguage) {
        viewModelScope.launch {
            repository.preferences.update { it.copy(translateTargetLang = lang) }
        }
    }

    fun translateActivePage(targetLang: TranslateLanguage) {
        val tab = _uiState.value.activeTab
        val wv = webViewMap[tab.id]
        if (wv == null || tab.url.isBlank()) {
            showBanner("Open a page first to translate it")
            return
        }
        viewModelScope.launch {
            repository.preferences.update { it.copy(translateTargetLang = targetLang) }
            _uiState.update { it.copy(isTranslatingPage = true) }
            val rawJson = suspendCancellableCoroutine { cont ->
                wv.evaluateJavascript(TranslationRepository.buildExtractNodesScript()) { res ->
                    if (cont.isActive) cont.resume(res ?: "[]")
                }
            }
            val segments = parseExtractedJsonStrings(rawJson)
            if (segments.isEmpty()) {
                _uiState.update {
                    it.copy(isTranslatingPage = false, statusBanner = "No translatable page text detected")
                }
                return@launch
            }
            val translated = translationRepository.translateSegments(
                segments = segments,
                targetLang = targetLang,
                localRelayPort = _uiState.value.telemetry.localPort,
            )
            if (translated == null) {
                _uiState.update {
                    it.copy(
                        isTranslatingPage = false,
                        statusBanner = "Translation request unreachable (check network/Tor)",
                    )
                }
                return@launch
            }
            wv.evaluateJavascript(TranslationRepository.buildApplyTranslationsScript(translated), null)
            _uiState.update { state ->
                val updated = state.tabs.map { t ->
                    if (t.id == tab.id) t.copy(isTranslated = true) else t
                }
                state.copy(
                    tabs = updated,
                    isTranslatingPage = false,
                    translateDialogVisible = false,
                    statusBanner = "Translated ${translated.size} page blocks to ${targetLang.label}",
                )
            }
        }
    }

    fun restoreOriginalPageLanguage() {
        val tab = _uiState.value.activeTab
        val wv = webViewMap[tab.id] ?: return
        wv.evaluateJavascript(TranslationRepository.buildRestoreOriginalScript(), null)
        _uiState.update { state ->
            val updated = state.tabs.map { t ->
                if (t.id == tab.id) t.copy(isTranslated = false) else t
            }
            state.copy(tabs = updated, statusBanner = "Restored original page text")
        }
    }

    fun onCustomTranslateInputChange(text: String) {
        _uiState.update { it.copy(customTranslateInput = text) }
    }

    fun translateCustomText(targetLang: TranslateLanguage) {
        val text = _uiState.value.customTranslateInput
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.preferences.update { it.copy(translateTargetLang = targetLang) }
            _uiState.update { it.copy(isTranslatingCustom = true) }
            val result = translationRepository.translateText(
                text = text,
                targetLang = targetLang,
                localRelayPort = _uiState.value.telemetry.localPort,
            )
            _uiState.update { it.copy(customTranslateResult = result, isTranslatingCustom = false) }
        }
    }

    private fun parseExtractedJsonStrings(evalResult: String): List<String> {
        return try {
            val unwrapped = if (evalResult.startsWith("\"") && evalResult.endsWith("\"")) {
                org.json.JSONTokener(evalResult).nextValue() as? String ?: "[]"
            } else {
                evalResult
            }
            val arr = JSONArray(unwrapped)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i)
                    if (s.isNotBlank()) add(s)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --- Temp Email ---
    fun generateTempEmail(onGeneratedAddress: (String) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingTempEmail = true) }
            val session = tempEmailRepository.createLiveDisposableInbox(_uiState.value.telemetry.localPort)
            _uiState.update {
                it.copy(
                    tempEmailSession = session,
                    isGeneratingTempEmail = false,
                    statusBanner = if (session.address.isNotBlank()) "Created & copied ${session.address}" else session.errorMessage,
                )
            }
            if (session.address.isNotBlank()) onGeneratedAddress(session.address)
        }
    }

    fun refreshTempInbox() {
        val current = _uiState.value.tempEmailSession ?: return
        viewModelScope.launch {
            val updated = tempEmailRepository.refreshInbox(current, _uiState.value.telemetry.localPort)
            _uiState.update { it.copy(tempEmailSession = updated) }
        }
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

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    // --- Settings & Spoofing mutators ---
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

    fun setSpoofEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.update { it.copy(spoofConfig = it.spoofConfig.copy(enabled = enabled)) }
        }
    }

    fun setSpoofProfile(profile: SpoofProfile) {
        viewModelScope.launch {
            repository.preferences.update { it.copy(spoofConfig = it.spoofConfig.copy(profile = profile)) }
        }
    }

    fun updateSpoofConfig(transform: (SpoofConfig) -> SpoofConfig) {
        viewModelScope.launch {
            repository.preferences.update { it.copy(spoofConfig = transform(it.spoofConfig)) }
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

    // --- Multi-model BYOK AI Config ---
    fun saveAiModelProfile(profile: AiModelProfile) {
        viewModelScope.launch {
            repository.preferences.update { current ->
                val list = current.aiConfig.models.toMutableList()
                val idx = list.indexOfFirst { it.id == profile.id }
                if (idx >= 0) list[idx] = profile else list.add(profile)
                current.copy(
                    aiConfig = current.aiConfig.copy(
                        models = list,
                        activeModelId = profile.id,
                    ),
                )
            }
            showBanner("Saved AI model: ${profile.title}")
        }
    }

    fun deleteAiModelProfile(id: String) {
        viewModelScope.launch {
            repository.preferences.update { current ->
                val remaining = current.aiConfig.models.filterNot { it.id == id }
                val nextActive = if (current.aiConfig.activeModelId == id) {
                    remaining.firstOrNull()?.id
                } else {
                    current.aiConfig.activeModelId
                }
                current.copy(
                    aiConfig = current.aiConfig.copy(
                        models = remaining,
                        activeModelId = nextActive,
                    ),
                )
            }
            showBanner("Removed AI model")
        }
    }

    fun selectActiveAiModel(id: String) {
        viewModelScope.launch {
            repository.preferences.update { current ->
                current.copy(aiConfig = current.aiConfig.copy(activeModelId = id))
            }
        }
    }

    fun setRouteAiThroughTor(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.update { current ->
                current.copy(aiConfig = current.aiConfig.copy(routeAiThroughTor = enabled))
            }
        }
    }

    fun setFloatingAiButtonEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.update { current ->
                current.copy(aiConfig = current.aiConfig.copy(floatingAiButtonEnabled = enabled))
            }
        }
    }

    // --- AI Site Intelligence & Chat ---
    fun openAiSiteIntel() {
        val tab = _uiState.value.activeTab
        if (tab.url.isBlank()) {
            showBanner("Open a website or .onion link first to analyze it with AI")
            return
        }
        val currentContextUrl = _uiState.value.aiSiteContext?.snapshot?.url
        val sameSiteLoaded = currentContextUrl != null &&
            currentContextUrl == tab.url &&
            _uiState.value.aiSiteMessages.isNotEmpty()
        _uiState.update { it.copy(aiSiteIntelVisible = true) }
        if (!sameSiteLoaded && !_uiState.value.isFetchingSiteContext) {
            fetchAndAnalyzeActiveSite(clearMessages = true)
        }
    }

    fun closeAiSiteIntel() {
        _uiState.update { it.copy(aiSiteIntelVisible = false) }
    }

    fun reanalyzeActiveSite() {
        if (_uiState.value.activeTab.url.isBlank()) return
        fetchAndAnalyzeActiveSite(clearMessages = true)
    }

    fun analyzeLoadedSiteWithActiveModel() {
        val context = _uiState.value.aiSiteContext
        if (context == null) {
            reanalyzeActiveSite()
            return
        }
        val activeModel = settings.value.aiConfig.activeModel ?: run {
            showBanner("Add an AI model & API key first")
            return
        }
        if (_uiState.value.isAiChatResponding) return
        val initialQuestion = "Analyze this website: explain what it is about, its operating plan/strategy, and assess scam, phishing, or safety risks based on the main page and linked sub-pages."
        val history = listOf(AiChatMessage(role = "user", text = initialQuestion))
        _uiState.update { it.copy(aiSiteMessages = history) }
        dispatchAiChat(activeModel, context, history)
    }

    fun onAiSiteChatInputChange(text: String) {
        _uiState.update { it.copy(aiSiteChatInput = text) }
    }

    fun sendAiSiteChatMessage() {
        val prompt = _uiState.value.aiSiteChatInput.trim()
        if (prompt.isBlank() || _uiState.value.isAiChatResponding || _uiState.value.isFetchingSiteContext) return
        val context = _uiState.value.aiSiteContext ?: return
        val activeModel = settings.value.aiConfig.activeModel ?: run {
            showBanner("Add an AI model & API key first")
            return
        }
        val updatedHistory = _uiState.value.aiSiteMessages + AiChatMessage(role = "user", text = prompt)
        _uiState.update {
            it.copy(
                aiSiteChatInput = "",
                aiSiteMessages = updatedHistory,
            )
        }
        dispatchAiChat(activeModel, context, updatedHistory)
    }

    private fun fetchAndAnalyzeActiveSite(clearMessages: Boolean) {
        val tab = _uiState.value.activeTab
        val wv = webViewMap[tab.id]
        val relayPort = _uiState.value.telemetry.localPort
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isFetchingSiteContext = true,
                    aiSiteContextNote = "Reading page & linked sub-pages via Tor...",
                    aiSiteMessages = if (clearMessages) emptyList() else it.aiSiteMessages,
                )
            }
            val rawEval = if (wv != null) {
                withTimeoutOrNull(4500L) {
                    suspendCancellableCoroutine { cont ->
                        wv.evaluateJavascript(SiteContentExtractor.buildExtractSnapshotScript()) { res ->
                            if (cont.isActive) cont.resume(res ?: "{}")
                        }
                    }
                } ?: "{}"
            } else {
                "{}"
            }

            val snapshot = SiteContentExtractor.parseSnapshot(
                rawEvalResult = rawEval,
                fallbackUrl = tab.url,
                maxSubLinks = 4,
            )

            val (subLinks, headersPreview) = coroutineScope {
                val subDeferred = async {
                    SiteContentExtractor.fetchSubLinksOverRelay(
                        urls = snapshot.prioritizedSubLinks,
                        localRelayPort = relayPort,
                    )
                }
                val headersDeferred = async {
                    withTimeoutOrNull(7000L) {
                        repository.inspectRawUrl(tab.url, relayPort).headers
                    }.orEmpty()
                }
                subDeferred.await() to headersDeferred.await()
            }

            val bundle = SiteContextBundle(
                snapshot = snapshot,
                headersPreview = headersPreview,
                subLinks = subLinks,
            )
            val okSubCount = subLinks.count { it.error == null }
            val note = if (subLinks.isEmpty()) {
                "Parent page context extracted (no outbound links found)"
            } else {
                "Parent + $okSubCount/${subLinks.size} linked sub-pages fetched"
            }

            _uiState.update {
                it.copy(
                    aiSiteContext = bundle,
                    isFetchingSiteContext = false,
                    aiSiteContextNote = note,
                )
            }

            val activeModel = settings.value.aiConfig.activeModel
            if (activeModel != null && _uiState.value.aiSiteMessages.isEmpty()) {
                val initialQuestion = "Analyze this website: explain what it is about, its operating plan/strategy, and assess scam, phishing, or safety risks based on the main page and linked sub-pages."
                val history = listOf(AiChatMessage(role = "user", text = initialQuestion))
                _uiState.update { it.copy(aiSiteMessages = history) }
                dispatchAiChat(activeModel, bundle, history)
            }
        }
    }

    private fun dispatchAiChat(
        model: AiModelProfile,
        context: SiteContextBundle,
        history: List<AiChatMessage>,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAiChatResponding = true) }
            val aiConfig = settings.value.aiConfig
            val systemPrompt = MultiModelAiClient.buildSystemPrompt(context)
            val result = MultiModelAiClient.sendChat(
                model = model,
                systemPrompt = systemPrompt,
                history = history,
                routeViaTor = aiConfig.routeAiThroughTor,
                localRelayPort = _uiState.value.telemetry.localPort,
            )
            val replyMsg = result.fold(
                onSuccess = { text -> AiChatMessage(role = "assistant", text = text) },
                onFailure = { err ->
                    AiChatMessage(
                        role = "assistant",
                        text = "Request failed (${model.title}): ${err.localizedMessage ?: "Unknown network or API error"}",
                        isError = true,
                    )
                },
            )
            _uiState.update {
                it.copy(
                    isAiChatResponding = false,
                    aiSiteMessages = it.aiSiteMessages + replyMsg,
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        webViewMap.values.forEach { it.destroy() }
        webViewMap.clear()
        repository.embeddedTor.stop()
        OnionNativeEngine.stopRelay()
    }
}
