package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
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
        description = "Routes all clearnet & .onion v3 traffic through embedded Tor 0.4.9 with remote DNS (ATYP 0x03)",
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

        // Spoofing Config Keys
        val SPOOF_ENABLED = booleanPreferencesKey("spoof_enabled")
        val SPOOF_PROFILE = stringPreferencesKey("spoof_profile")
        val SPOOF_CUSTOM_DEVICE_NAME = stringPreferencesKey("spoof_custom_device_name")
        val SPOOF_CUSTOM_UA = stringPreferencesKey("spoof_custom_ua")
        val SPOOF_CUSTOM_PLATFORM = stringPreferencesKey("spoof_custom_platform")
        val SPOOF_CUSTOM_W = intPreferencesKey("spoof_custom_w")
        val SPOOF_CUSTOM_H = intPreferencesKey("spoof_custom_h")
        val SPOOF_CUSTOM_DPR = floatPreferencesKey("spoof_custom_dpr")
        val SPOOF_CUSTOM_CORES = intPreferencesKey("spoof_custom_cores")
        val SPOOF_CUSTOM_RAM = intPreferencesKey("spoof_custom_ram")
        val SPOOF_CUSTOM_TOUCH = intPreferencesKey("spoof_custom_touch")
        val SPOOF_CUSTOM_GL_VENDOR = stringPreferencesKey("spoof_custom_gl_vendor")
        val SPOOF_CUSTOM_GL_RENDERER = stringPreferencesKey("spoof_custom_gl_renderer")
        val SPOOF_TZ_UTC = booleanPreferencesKey("spoof_tz_utc")
        val SPOOF_TZ_ID = stringPreferencesKey("spoof_tz_id")
        val SPOOF_LOCALE = stringPreferencesKey("spoof_locale")
        val SPOOF_CANVAS_AUDIO = booleanPreferencesKey("spoof_canvas_audio")
        val SPOOF_WEBGL = booleanPreferencesKey("spoof_webgl")
        val BLOCK_WEBRTC = booleanPreferencesKey("block_webrtc")
        val SPOOF_SCREEN = booleanPreferencesKey("spoof_screen")
        val SPOOF_HARDWARE = booleanPreferencesKey("spoof_hardware")
        val BLOCK_SENSORS = booleanPreferencesKey("block_sensors")
        val STRIP_X_REQUESTED = booleanPreferencesKey("strip_x_requested")
        val SPOOF_CLIENT_HINTS = booleanPreferencesKey("spoof_client_hints")
        val STRIP_JS_REFERRER = booleanPreferencesKey("strip_js_referrer")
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
                customDeviceName = prefs[Keys.SPOOF_CUSTOM_DEVICE_NAME] ?: "Pixel 8a",
                customUserAgent = prefs[Keys.SPOOF_CUSTOM_UA] ?: "",
                customPlatform = prefs[Keys.SPOOF_CUSTOM_PLATFORM] ?: "Linux armv8l",
                customScreenWidth = (prefs[Keys.SPOOF_CUSTOM_W] ?: 412).coerceIn(240, 4096),
                customScreenHeight = (prefs[Keys.SPOOF_CUSTOM_H] ?: 915).coerceIn(320, 4096),
                customPixelRatio = (prefs[Keys.SPOOF_CUSTOM_DPR] ?: 3.0f).coerceIn(1.0f, 4.0f),
                customHardwareConcurrency = (prefs[Keys.SPOOF_CUSTOM_CORES] ?: 8).coerceIn(1, 32),
                customDeviceMemory = (prefs[Keys.SPOOF_CUSTOM_RAM] ?: 8).coerceIn(1, 64),
                customMaxTouchPoints = (prefs[Keys.SPOOF_CUSTOM_TOUCH] ?: 5).coerceIn(0, 10),
                customWebGlVendor = prefs[Keys.SPOOF_CUSTOM_GL_VENDOR] ?: "",
                customWebGlRenderer = prefs[Keys.SPOOF_CUSTOM_GL_RENDERER] ?: "",
                spoofTimezoneUtc = prefs[Keys.SPOOF_TZ_UTC] ?: true,
                timezoneId = prefs[Keys.SPOOF_TZ_ID] ?: "UTC",
                localeTag = prefs[Keys.SPOOF_LOCALE] ?: "en-US",
                spoofCanvasAndAudio = prefs[Keys.SPOOF_CANVAS_AUDIO] ?: true,
                spoofWebGl = prefs[Keys.SPOOF_WEBGL] ?: true,
                blockWebRtc = prefs[Keys.BLOCK_WEBRTC] ?: true,
                spoofScreenMetrics = prefs[Keys.SPOOF_SCREEN] ?: true,
                spoofHardwareStats = prefs[Keys.SPOOF_HARDWARE] ?: true,
                blockSensorsAndBattery = prefs[Keys.BLOCK_SENSORS] ?: true,
                stripRequestedWithHeader = prefs[Keys.STRIP_X_REQUESTED] ?: true,
                spoofClientHints = prefs[Keys.SPOOF_CLIENT_HINTS] ?: true,
                stripJsReferrer = prefs[Keys.STRIP_JS_REFERRER] ?: true,
            ),
        )
    }

    val settingsFlow: Flow<BrowserSettings> = context.browserDataStore.data.map(::readFromPrefs)

    suspend fun update(transform: (BrowserSettings) -> BrowserSettings) {
        context.browserDataStore.edit { prefs ->
            val next = transform(readFromPrefs(prefs))
            val sc = next.spoofConfig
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
            prefs[Keys.SPOOF_ENABLED] = sc.enabled
            prefs[Keys.SPOOF_PROFILE] = sc.profile.name
            prefs[Keys.SPOOF_CUSTOM_DEVICE_NAME] = sc.customDeviceName
            prefs[Keys.SPOOF_CUSTOM_UA] = sc.customUserAgent
            prefs[Keys.SPOOF_CUSTOM_PLATFORM] = sc.customPlatform
            prefs[Keys.SPOOF_CUSTOM_W] = sc.customScreenWidth
            prefs[Keys.SPOOF_CUSTOM_H] = sc.customScreenHeight
            prefs[Keys.SPOOF_CUSTOM_DPR] = sc.customPixelRatio
            prefs[Keys.SPOOF_CUSTOM_CORES] = sc.customHardwareConcurrency
            prefs[Keys.SPOOF_CUSTOM_RAM] = sc.customDeviceMemory
            prefs[Keys.SPOOF_CUSTOM_TOUCH] = sc.customMaxTouchPoints
            prefs[Keys.SPOOF_CUSTOM_GL_VENDOR] = sc.customWebGlVendor
            prefs[Keys.SPOOF_CUSTOM_GL_RENDERER] = sc.customWebGlRenderer
            prefs[Keys.SPOOF_TZ_UTC] = sc.spoofTimezoneUtc
            prefs[Keys.SPOOF_TZ_ID] = sc.timezoneId
            prefs[Keys.SPOOF_LOCALE] = sc.localeTag
            prefs[Keys.SPOOF_CANVAS_AUDIO] = sc.spoofCanvasAndAudio
            prefs[Keys.SPOOF_WEBGL] = sc.spoofWebGl
            prefs[Keys.BLOCK_WEBRTC] = sc.blockWebRtc
            prefs[Keys.SPOOF_SCREEN] = sc.spoofScreenMetrics
            prefs[Keys.SPOOF_HARDWARE] = sc.spoofHardwareStats
            prefs[Keys.BLOCK_SENSORS] = sc.blockSensorsAndBattery
            prefs[Keys.STRIP_X_REQUESTED] = sc.stripRequestedWithHeader
            prefs[Keys.SPOOF_CLIENT_HINTS] = sc.spoofClientHints
            prefs[Keys.STRIP_JS_REFERRER] = sc.stripJsReferrer
        }
    }
}
