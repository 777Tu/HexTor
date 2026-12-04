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
import com.example.data.tempemail.TempEmailRepository
import com.example.data.tempemail.TempEmailSession
import com.example.data.tempemail.TempMailSiteShortcut
import com.example.devtools.WebInspectorInjector
import com.example.nativebridge.OnionNativeEngine
import com.example.nativebridge.RelayTelemetry
import com.example.privacy.SpoofProfile
import com.example.privacy.WebSpoofingEngine
import com.example.tor.EmbeddedTorLifecycle
import com.example.tor.EmbeddedTorState
import com.example.translate.TranslateLanguage
import com.example.translate.TranslationRepository
import com.example.translate.TranslationResult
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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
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
    val splitTabIds: List<String> = emptyList(),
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
) {
    val activeTab: BrowserTab
        get() = tabs.getOrElse(activeTabIndex) { tabs.first() }

    val splitActive: Boolean
        get() = splitTabIds.size >= 2 && splitTabIds.contains(activeTab.id)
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
            showBanner("Open a webpage first to attach Web Inspector")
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

        val shouldWaitForEmbeddedTor = currentSettings.useEmbeddedTor && needsTor && !torState.isReady
        if (shouldWaitForEmbeddedTor) {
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
                        isTranslated = false,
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

    fun openUrlInNewTab(url: String, joinSplit: Boolean = false) {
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

        val currentActiveId = _uiState.value.activeTab.id
        val newTab = BrowserTab(
            title = resolved.ifBlank { "Terminal Home" },
            url = resolved,
            isLoading = resolved.isNotBlank(),
            isGhostTab = currentSettings.ephemeralGhostMode,
            waitingForTor = waitForTor,
        )
        _uiState.update { state ->
            val nextTabs = state.tabs + newTab
            val nextSplits = if (joinSplit) {
                val base = if (state.splitTabIds.isEmpty()) listOf(currentActiveId) else state.splitTabIds
                (base + newTab.id).distinct().take(4)
            } else {
                state.splitTabIds
            }
            state.copy(
                tabs = nextTabs,
                activeTabIndex = nextTabs.lastIndex,
                splitTabIds = nextSplits,
                addressBarText = resolved,
            )
        }
    }

    fun addNewBlankTab(joinSplit: Boolean = false) {
        openUrlInNewTab("", joinSplit = joinSplit)
    }

    fun toggleTabInSplitView(tabId: String) {
        _uiState.update { state ->
            val current = state.splitTabIds.toMutableList()
            if (current.contains(tabId)) {
                current.remove(tabId)
                val normalized = if (current.size <= 1) emptyList() else current
                state.copy(splitTabIds = normalized)
            } else {
                if (current.isEmpty()) {
                    val activeId = state.activeTab.id
                    if (activeId != tabId) current.add(activeId)
                }
                if (current.size >= 4) {
                    return@update state.copy(statusBanner = "Split view supports up to 4 joined panes")
                }
                current.add(tabId)
                val focusedIdx = state.tabs.indexOfFirst { it.id == tabId }.takeIf { it >= 0 } ?: state.activeTabIndex
                state.copy(
                    splitTabIds = current.distinct(),
                    activeTabIndex = focusedIdx,
                    addressBarText = state.tabs[focusedIdx].url,
                )
            }
        }
    }

    fun focusTabById(tabId: String) {
        val idx = _uiState.value.tabs.indexOfFirst { it.id == tabId }
        if (idx >= 0) selectTab(idx)
    }

    fun exitSplitViewKeepingActive() {
        _uiState.update { it.copy(splitTabIds = emptyList()) }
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
                    splitTabIds = emptyList(),
                    addressBarText = "",
                )
            }
            return
        }

        val remaining = currentTabs.filterIndexed { i, _ -> i != index }
        val nextActive = _uiState.value.activeTabIndex.coerceAtMost(remaining.lastIndex)
        val remainingSplits = _uiState.value.splitTabIds.filter { id -> id != closing.id }
        _uiState.update {
            it.copy(
                tabs = remaining,
                activeTabIndex = nextActive,
                splitTabIds = if (remainingSplits.size <= 1) emptyList() else remainingSplits,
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
            // evaluateJavascript returns a JSON-encoded string literal like "[\"foo\",\"bar\"]"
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

    fun setSpoofFlags(
        canvasAudio: Boolean? = null,
        webGl: Boolean? = null,
        webRtc: Boolean? = null,
        tzUtc: Boolean? = null,
        screen: Boolean? = null,
        hardware: Boolean? = null,
        sensors: Boolean? = null,
    ) {
        viewModelScope.launch {
            repository.preferences.update { s ->
                val c = s.spoofConfig
                s.copy(
                    spoofConfig = c.copy(
                        spoofCanvasAndAudio = canvasAudio ?: c.spoofCanvasAndAudio,
                        spoofWebGl = webGl ?: c.spoofWebGl,
                        blockWebRtc = webRtc ?: c.blockWebRtc,
                        spoofTimezoneUtc = tzUtc ?: c.spoofTimezoneUtc,
                        spoofScreenMetrics = screen ?: c.spoofScreenMetrics,
                        spoofHardwareStats = hardware ?: c.spoofHardwareStats,
                        blockSensorsAndBattery = sensors ?: c.blockSensorsAndBattery,
                    ),
                )
            }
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
