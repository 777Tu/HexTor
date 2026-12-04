package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.browserDataStore by preferencesDataStore(name = "deeponion_settings")

enum class RoutingMode(val label: String, val description: String) {
    TOR_SOCKS5(
        label = "Built-in Tor Network",
        description = "Routes all clearnet & .onion v3 traffic through the embedded Tor 0.4.9 daemon with remote DNS (ATYP 0x03)",
    ),
    DIRECT_UNFILTERED(
        label = "Direct + .onion Auto-Tor",
        description = "Zero SafeBrowsing or URL filter on clearnet; .onion v3 targets still route automatically via Tor",
    ),
}

enum class SearchEngineOption(val label: String, val templateUrl: String) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    DUCKDUCKGO_ONION(
        "DuckDuckGo Onion v3",
        "https://duckduckgogg42xjoc72x3sjasowoarfbgcmvfimaftt6twagswzczad.onion/?q=%s",
    ),
    AHMIA("Ahmia (.onion index)", "https://ahmia.fi/search/?q=%s"),
    SEARXNG("SearXNG", "https://searx.be/search?q=%s"),
    CUSTOM("Custom URL", "https://duckduckgo.com/?q=%s"),
}

data class BrowserSettings(
    val routingMode: RoutingMode = RoutingMode.TOR_SOCKS5,
    val useEmbeddedTor: Boolean = true,
    val socksHost: String = "127.0.0.1",
    val socksPort: Int = 9050,
    val ephemeralGhostMode: Boolean = true,
    val javascriptEnabled: Boolean = true,
    val desktopUserAgent: Boolean = false,
    val blockThirdPartyCookies: Boolean = true,
    val stripReferer: Boolean = true,
    val searchEngine: SearchEngineOption = SearchEngineOption.DUCKDUCKGO,
    val customSearchUrl: String = "https://duckduckgo.com/?q=%s",
)

class BrowserPreferences(private val context: Context) {
    private object Keys {
        val ROUTING_MODE = stringPreferencesKey("routing_mode")
        val USE_EMBEDDED_TOR = booleanPreferencesKey("use_embedded_tor")
        val SOCKS_HOST = stringPreferencesKey("socks_host")
        val SOCKS_PORT = intPreferencesKey("socks_port")
        val EPHEMERAL_GHOST = booleanPreferencesKey("ephemeral_ghost")
        val JS_ENABLED = booleanPreferencesKey("js_enabled")
        val DESKTOP_UA = booleanPreferencesKey("desktop_ua")
        val BLOCK_3P_COOKIES = booleanPreferencesKey("block_3p_cookies")
        val STRIP_REFERER = booleanPreferencesKey("strip_referer")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val CUSTOM_SEARCH_URL = stringPreferencesKey("custom_search_url")
    }

    val settingsFlow: Flow<BrowserSettings> = context.browserDataStore.data.map { prefs ->
        BrowserSettings(
            routingMode = runCatching {
                RoutingMode.valueOf(prefs[Keys.ROUTING_MODE] ?: RoutingMode.TOR_SOCKS5.name)
            }.getOrDefault(RoutingMode.TOR_SOCKS5),
            useEmbeddedTor = prefs[Keys.USE_EMBEDDED_TOR] ?: true,
            socksHost = prefs[Keys.SOCKS_HOST] ?: "127.0.0.1",
            socksPort = prefs[Keys.SOCKS_PORT] ?: 9050,
            ephemeralGhostMode = prefs[Keys.EPHEMERAL_GHOST] ?: true,
            javascriptEnabled = prefs[Keys.JS_ENABLED] ?: true,
            desktopUserAgent = prefs[Keys.DESKTOP_UA] ?: false,
            blockThirdPartyCookies = prefs[Keys.BLOCK_3P_COOKIES] ?: true,
            stripReferer = prefs[Keys.STRIP_REFERER] ?: true,
            searchEngine = runCatching {
                SearchEngineOption.valueOf(prefs[Keys.SEARCH_ENGINE] ?: SearchEngineOption.DUCKDUCKGO.name)
            }.getOrDefault(SearchEngineOption.DUCKDUCKGO),
            customSearchUrl = prefs[Keys.CUSTOM_SEARCH_URL] ?: "https://duckduckgo.com/?q=%s",
        )
    }

    suspend fun update(transform: (BrowserSettings) -> BrowserSettings) {
        context.browserDataStore.edit { prefs ->
            val current = BrowserSettings(
                routingMode = runCatching {
                    RoutingMode.valueOf(prefs[Keys.ROUTING_MODE] ?: RoutingMode.TOR_SOCKS5.name)
                }.getOrDefault(RoutingMode.TOR_SOCKS5),
                useEmbeddedTor = prefs[Keys.USE_EMBEDDED_TOR] ?: true,
                socksHost = prefs[Keys.SOCKS_HOST] ?: "127.0.0.1",
                socksPort = prefs[Keys.SOCKS_PORT] ?: 9050,
                ephemeralGhostMode = prefs[Keys.EPHEMERAL_GHOST] ?: true,
                javascriptEnabled = prefs[Keys.JS_ENABLED] ?: true,
                desktopUserAgent = prefs[Keys.DESKTOP_UA] ?: false,
                blockThirdPartyCookies = prefs[Keys.BLOCK_3P_COOKIES] ?: true,
                stripReferer = prefs[Keys.STRIP_REFERER] ?: true,
                searchEngine = runCatching {
                    SearchEngineOption.valueOf(prefs[Keys.SEARCH_ENGINE] ?: SearchEngineOption.DUCKDUCKGO.name)
                }.getOrDefault(SearchEngineOption.DUCKDUCKGO),
                customSearchUrl = prefs[Keys.CUSTOM_SEARCH_URL] ?: "https://duckduckgo.com/?q=%s",
            )
            val next = transform(current)
            prefs[Keys.ROUTING_MODE] = next.routingMode.name
            prefs[Keys.USE_EMBEDDED_TOR] = next.useEmbeddedTor
            prefs[Keys.SOCKS_HOST] = next.socksHost
            prefs[Keys.SOCKS_PORT] = next.socksPort
            prefs[Keys.EPHEMERAL_GHOST] = next.ephemeralGhostMode
            prefs[Keys.JS_ENABLED] = next.javascriptEnabled
            prefs[Keys.DESKTOP_UA] = next.desktopUserAgent
            prefs[Keys.BLOCK_3P_COOKIES] = next.blockThirdPartyCookies
            prefs[Keys.STRIP_REFERER] = next.stripReferer
            prefs[Keys.SEARCH_ENGINE] = next.searchEngine.name
            prefs[Keys.CUSTOM_SEARCH_URL] = next.customSearchUrl
        }
    }
}
