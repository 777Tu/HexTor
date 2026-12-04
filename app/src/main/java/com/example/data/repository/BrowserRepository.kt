package com.example.data.repository

import android.content.Context
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserDatabase
import com.example.data.local.HistoryEntity
import com.example.data.preferences.BrowserPreferences
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.RoutingMode
import com.example.data.preferences.SearchEngineOption
import com.example.nativebridge.OnionNativeEngine
import com.example.nativebridge.RelayTelemetry
import com.example.tor.EmbeddedTorManager
import com.example.tor.EmbeddedTorState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class RawPageInspection(
    val url: String,
    val statusCode: Int,
    val protocol: String,
    val headers: String,
    val sourcePreview: String,
    val errorMessage: String? = null,
)

class BrowserRepository(private val context: Context) {
    private val db = BrowserDatabase.getInstance(context)
    private val bookmarkDao = db.bookmarkDao()
    private val historyDao = db.historyDao()
    val preferences = BrowserPreferences(context)
    val embeddedTor = EmbeddedTorManager.getInstance(context)

    val bookmarksFlow: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val historyFlow: Flow<List<HistoryEntity>> = historyDao.observeRecent()
    val settingsFlow: Flow<BrowserSettings> = preferences.settingsFlow
    val torStateFlow: StateFlow<EmbeddedTorState> = embeddedTor.state

    suspend fun ensureDefaultBookmarks() {
        val requiredBookmarks = listOf(
            BookmarkEntity(
                title = "Toracle Onion Search",
                url = "http://toraclexbx3ue32up7wnwkkiqrn3mndh2wvljjej5trspwxv24zzxyid.onion/",
                isOnion = true,
            ),
            BookmarkEntity(
                title = "DuckDuckGo Onion v3",
                url = "https://duckduckgogg42xjoc72x3sjasowoarfbgcmvfimaftt6twagswzczad.onion",
                isOnion = true,
            ),
            BookmarkEntity(
                title = "Temp Gmail (Emailnator)",
                url = "https://www.emailnator.com/",
                isOnion = false,
            ),
            BookmarkEntity(
                title = "Check Tor Status",
                url = "https://check.torproject.org",
                isOnion = false,
            ),
            BookmarkEntity(
                title = "Ahmia Onion Index",
                url = "https://ahmia.fi",
                isOnion = false,
            ),
            BookmarkEntity(
                title = "DuckDuckGo Search",
                url = "https://duckduckgo.com",
                isOnion = false,
            ),
        )
        if (bookmarkDao.count() == 0) {
            bookmarkDao.insertAll(requiredBookmarks)
        } else {
            // Ensure newly added essential dark-web search & temp-mail shortcuts exist on upgrades
            requiredBookmarks.take(3).forEach { essential ->
                if (!bookmarkDao.exists(essential.url)) {
                    bookmarkDao.insert(essential)
                }
            }
        }
    }

    suspend fun toggleBookmark(title: String, url: String): Boolean {
        if (url.isBlank() || url == "about:blank") return false
        return if (bookmarkDao.exists(url)) {
            bookmarkDao.deleteByUrl(url)
            false
        } else {
            val isOnion = url.contains(".onion", ignoreCase = true)
            bookmarkDao.insert(
                BookmarkEntity(
                    title = title.ifBlank { url },
                    url = url,
                    isOnion = isOnion,
                )
            )
            true
        }
    }

    suspend fun addBookmark(title: String, url: String) {
        val normalized = normalizeInputToUrl(url, SearchEngineOption.DUCKDUCKGO, "https://duckduckgo.com/?q=%s")
        bookmarkDao.insert(
            BookmarkEntity(
                title = title.ifBlank { normalized },
                url = normalized,
                isOnion = normalized.contains(".onion", ignoreCase = true),
            )
        )
    }

    suspend fun deleteBookmark(id: Long) = bookmarkDao.deleteById(id)

    suspend fun recordVisit(title: String, url: String, ephemeralMode: Boolean) {
        if (ephemeralMode) return
        if (url.isBlank() || url == "about:blank" || url.startsWith("hextor://")) return
        historyDao.insert(
            HistoryEntity(
                title = title.ifBlank { url },
                url = url,
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)

    suspend fun clearHistory() = historyDao.clearAll()

    fun resolveUpstreamSocks(settings: BrowserSettings, torState: EmbeddedTorState): Pair<String, Int> {
        return if (settings.useEmbeddedTor) {
            val port = if (torState.socksPort > 0) torState.socksPort else 0
            torState.socksHost.ifBlank { "127.0.0.1" } to port
        } else {
            settings.socksHost to settings.socksPort
        }
    }

    fun startOrSyncRelay(settings: BrowserSettings, torState: EmbeddedTorState): Int {
        val (host, port) = resolveUpstreamSocks(settings, torState)
        val useTor = settings.routingMode == RoutingMode.TOR_SOCKS5
        return if (OnionNativeEngine.isRelayRunning()) {
            OnionNativeEngine.updateUpstream(host, port, useTor)
            OnionNativeEngine.getTelemetry().localPort
        } else {
            OnionNativeEngine.startRelay(0, host, port, useTor)
        }
    }

    /**
     * Must be called on the Android Main (UI) thread because Chromium's ProxyController
     * initializes WebView provider state and enforces UI-thread affinity.
     * Never calls .addDirect() so WebView cannot leak real ISP IP on relay/Tor failures.
     */
    fun applyWebViewProxy(localPort: Int, onApplied: (Int) -> Unit = {}) {
        if (localPort <= 0) return
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                val proxyConfig = ProxyConfig.Builder()
                    .addProxyRule("http://127.0.0.1:$localPort")
                    .build()
                ProxyController.getInstance().setProxyOverride(
                    proxyConfig,
                    ContextCompat.getMainExecutor(context),
                    { onApplied(localPort) },
                )
            } else {
                onApplied(localPort)
            }
        } catch (t: Throwable) {
            Log.e("BrowserRepository", "Failed to apply WebView ProxyOverride", t)
        }
    }

    fun getTelemetry(): RelayTelemetry = OnionNativeEngine.getTelemetry()

    fun checkSocksDaemonReachable(host: String, port: Int): Boolean =
        port > 0 && OnionNativeEngine.isPortReachable(host, port)

    suspend fun burnIdentity(useEmbeddedTor: Boolean, webViewProvider: () -> WebView?): String = withContext(Dispatchers.Main) {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        webViewProvider()?.apply {
            clearCache(true)
            clearHistory()
            clearFormData()
        }
        withContext(Dispatchers.IO) {
            val rotated = OnionNativeEngine.rotateIdentity()
            if (useEmbeddedTor) {
                val newNym = embeddedTor.requestNewIdentity()
                if (newNym) "$rotated | Tor NEWNYM sent" else rotated
            } else {
                rotated
            }
        }
    }

    suspend fun inspectRawUrl(url: String, localRelayPort: Int): RawPageInspection = withContext(Dispatchers.IO) {
        try {
            val builder = OkHttpClient.Builder()
                .connectTimeout(35, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .followRedirects(true)
            if (localRelayPort > 0) {
                builder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", localRelayPort)))
            }
            val client = builder.build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0")
                .build()
            client.newCall(req).execute().use { resp ->
                val hdrs = buildString {
                    appendLine("${resp.protocol} ${resp.code} ${resp.message}")
                    for (i in 0 until resp.headers.size) {
                        appendLine("${resp.headers.name(i)}: ${resp.headers.value(i)}")
                    }
                }
                val body = resp.body?.string().orEmpty().take(24_000)
                RawPageInspection(
                    url = resp.request.url.toString(),
                    statusCode = resp.code,
                    protocol = resp.protocol.toString(),
                    headers = hdrs,
                    sourcePreview = body,
                )
            }
        } catch (e: Exception) {
            RawPageInspection(
                url = url,
                statusCode = 0,
                protocol = "TCP",
                headers = "",
                sourcePreview = "",
                errorMessage = e.localizedMessage ?: "Inspection failed",
            )
        }
    }

    /**
     * Zero-filter URL resolver: never blocks .onion, http://, IPv4/IPv6, localhost, or custom ports.
     */
    fun normalizeInputToUrl(
        rawInput: String,
        searchEngine: SearchEngineOption,
        customSearchTemplate: String,
    ): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("about:", ignoreCase = true)
        ) {
            return trimmed
        }
        val looksLikeHost = !trimmed.contains(' ') && (
            trimmed.contains(".onion", ignoreCase = true) ||
                trimmed.contains('.') ||
                trimmed.startsWith("localhost", ignoreCase = true) ||
                trimmed.contains(':')
            )
        if (looksLikeHost) {
            val scheme = if (trimmed.contains(".onion", ignoreCase = true) ||
                trimmed.startsWith("localhost", ignoreCase = true) ||
                Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+(:\\d+)?(/.*)?$").matches(trimmed)
            ) {
                "http://"
            } else {
                "https://"
            }
            return "$scheme$trimmed"
        }

        val template = if (searchEngine == SearchEngineOption.CUSTOM) {
            customSearchTemplate.ifBlank { SearchEngineOption.DUCKDUCKGO.templateUrl }
        } else {
            searchEngine.templateUrl
        }
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return if (template.contains("%s")) template.replace("%s", encoded) else "$template$encoded"
    }
}
