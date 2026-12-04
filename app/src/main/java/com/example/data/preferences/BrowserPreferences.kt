package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.privacy.SpoofConfig
import com.example.privacy.SpoofProfile
import com.example.translate.TranslateLanguage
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
    TORACLE_ONION(
        "Toracle (.onion search)",
        "http://toraclexbx3ue32up7wnwkkiqrn3mndh2wvljjej5trspwxv24zzxyid.onion/?q=%s",
    ),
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
    val desktopUserAgent: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val stripReferer: Boolean = true,
    val searchEngine: SearchEngineOption = SearchEngineOption.DUCKDUCKGO,
    val customSearchUrl: String = "https://duckduckgo.com/?q=%s",
    val pageZoomPercent: Int = 100,
    val translateTargetLang: TranslateLanguage = TranslateLanguage.ENGLISH,
    val spoofConfig: SpoofConfig = SpoofConfig(),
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
        val PAGE_ZOOM_PERCENT = intPreferencesKey("page_zoom_percent")
        val TRANSLATE_LANG = stringPreferencesKey("translate_lang")
        val SPOOF_ENABLED = booleanPreferencesKey("spoof_enabled")
        val SPOOF_PROFILE = stringPreferencesKey("spoof_profile")
        val SPOOF_CANVAS_AUDIO = booleanPreferencesKey("spoof_canvas_audio")
        val SPOOF_WEBGL = booleanPreferencesKey("spoof_webgl")
        val BLOCK_WEBRTC = booleanPreferencesKey("block_webrtc")
        val SPOOF_TZ_UTC = booleanPreferencesKey("spoof_tz_utc")
        val SPOOF_SCREEN = booleanPreferencesKey("spoof_screen")
        val SPOOF_HARDWARE = booleanPreferencesKey("spoof_hardware")
        val BLOCK_SENSORS = booleanPreferencesKey("block_sensors")
    }

    private fun readFromPrefs(prefs: androidx.datastore.preferences.core.Preferences): BrowserSettings {
        return BrowserSettings(
            routingMode = runCatching {
                RoutingMode.valueOf(prefs[Keys.ROUTING_MODE] ?: RoutingMode.TOR_SOCKS5.name)
            }.getOrDefault(RoutingMode.TOR_SOCKS5),
            useEmbeddedTor = prefs[Keys.USE_EMBEDDED_TOR] ?: true,
            socksHost = prefs[Keys.SOCKS_HOST] ?: "127.0.0.1",
            socksPort = prefs[Keys.SOCKS_PORT] ?: 9050,
            ephemeralGhostMode = prefs[Keys.EPHEMERAL_GHOST] ?: true,
            javascriptEnabled = prefs[Keys.JS_ENABLED] ?: true,
            desktopUserAgent = prefs[Keys.DESKTOP_UA] ?: true,
            blockThirdPartyCookies = prefs[Keys.BLOCK_3P_COOKIES] ?: true,
            stripReferer = prefs[Keys.STRIP_REFERER] ?: true,
            searchEngine = runCatching {
                SearchEngineOption.valueOf(prefs[Keys.SEARCH_ENGINE] ?: SearchEngineOption.DUCKDUCKGO.name)
            }.getOrDefault(SearchEngineOption.DUCKDUCKGO),
            customSearchUrl = prefs[Keys.CUSTOM_SEARCH_URL] ?: "https://duckduckgo.com/?q=%s",
            pageZoomPercent = (prefs[Keys.PAGE_ZOOM_PERCENT] ?: 100).coerceIn(50, 250),
            translateTargetLang = runCatching {
                TranslateLanguage.valueOf(prefs[Keys.TRANSLATE_LANG] ?: TranslateLanguage.ENGLISH.name)
            }.getOrDefault(TranslateLanguage.ENGLISH),
            spoofConfig = SpoofConfig(
                enabled = prefs[Keys.SPOOF_ENABLED] ?: true,
                profile = runCatching {
                    SpoofProfile.valueOf(prefs[Keys.SPOOF_PROFILE] ?: SpoofProfile.TOR_LINUX_DESKTOP.name)
                }.getOrDefault(SpoofProfile.TOR_LINUX_DESKTOP),
                spoofCanvasAndAudio = prefs[Keys.SPOOF_CANVAS_AUDIO] ?: true,
                spoofWebGl = prefs[Keys.SPOOF_WEBGL] ?: true,
                blockWebRtc = prefs[Keys.BLOCK_WEBRTC] ?: true,
                spoofTimezoneUtc = prefs[Keys.SPOOF_TZ_UTC] ?: true,
                spoofScreenMetrics = prefs[Keys.SPOOF_SCREEN] ?: true,
                spoofHardwareStats = prefs[Keys.SPOOF_HARDWARE] ?: true,
                blockSensorsAndBattery = prefs[Keys.BLOCK_SENSORS] ?: true,
            ),
        )
    }

    val settingsFlow: Flow<BrowserSettings> = context.browserDataStore.data.map(::readFromPrefs)

    suspend fun update(transform: (BrowserSettings) -> BrowserSettings) {
        context.browserDataStore.edit { prefs ->
            val next = transform(readFromPrefs(prefs))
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
            prefs[Keys.PAGE_ZOOM_PERCENT] = next.pageZoomPercent
            prefs[Keys.TRANSLATE_LANG] = next.translateTargetLang.name
            prefs[Keys.SPOOF_ENABLED] = next.spoofConfig.enabled
            prefs[Keys.SPOOF_PROFILE] = next.spoofConfig.profile.name
            prefs[Keys.SPOOF_CANVAS_AUDIO] = next.spoofConfig.spoofCanvasAndAudio
            prefs[Keys.SPOOF_WEBGL] = next.spoofConfig.spoofWebGl
            prefs[Keys.BLOCK_WEBRTC] = next.spoofConfig.blockWebRtc
            prefs[Keys.SPOOF_TZ_UTC] = next.spoofConfig.spoofTimezoneUtc
            prefs[Keys.SPOOF_SCREEN] = next.spoofConfig.spoofScreenMetrics
            prefs[Keys.SPOOF_HARDWARE] = next.spoofConfig.spoofHardwareStats
            prefs[Keys.BLOCK_SENSORS] = next.spoofConfig.blockSensorsAndBattery
        }
    }
}
