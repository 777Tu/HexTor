package com.example.privacy

import android.annotation.SuppressLint
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.data.preferences.BrowserSettings
import com.example.devtools.WebInspectorInjector
import java.util.WeakHashMap

object WebViewHardening {

    private val documentStartScripts = WeakHashMap<WebView, Pair<String, ScriptHandler>>()

    val isRequestedWithControlSupported: Boolean
        get() = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)
        }.getOrDefault(false)

    val isUserAgentMetadataSupported: Boolean
        get() = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)
        }.getOrDefault(false)

    val isDocumentStartScriptSupported: Boolean
        get() = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        }.getOrDefault(false)

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    fun configure(
        webView: WebView,
        settings: BrowserSettings,
        sessionEpoch: Long,
    ) {
        val ws = webView.settings
        val spoof = settings.spoofConfig
        val identity = WebSpoofingEngine.resolveIdentity(spoof, sessionEpoch)

        ws.javaScriptEnabled = settings.javascriptEnabled
        ws.domStorageEnabled = true
        ws.databaseEnabled = !settings.ephemeralGhostMode
        ws.builtInZoomControls = true
        ws.displayZoomControls = false
        ws.textZoom = settings.pageZoomPercent
        ws.useWideViewPort = true
        ws.loadWithOverviewMode = true
        ws.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        ws.allowFileAccess = false
        ws.allowContentAccess = false
        ws.setGeolocationEnabled(false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ws.safeBrowsingEnabled = false
        }

        ws.userAgentString = WebSpoofingEngine.effectiveUserAgent(
            config = spoof,
            desktopUserAgentFallback = settings.desktopUserAgent,
            sessionEpoch = sessionEpoch,
        )

        // Strip X-Requested-With: <packageName> HTTP header when supported by Chromium WebView
        if (spoof.enabled && spoof.stripRequestedWithHeader && isRequestedWithControlSupported) {
            runCatching {
                WebSettingsCompat.setRequestedWithHeaderOriginAllowList(ws, emptySet())
            }
        }

        // Override Sec-CH-UA / Sec-CH-UA-Platform / Sec-CH-UA-Mobile HTTP Client Hints
        if (spoof.enabled && spoof.spoofClientHints && isUserAgentMetadataSupported) {
            runCatching {
                val brand = if (identity.userAgent.contains("Firefox", ignoreCase = true)) {
                    UserAgentMetadata.BrandVersion.Builder()
                        .setBrand("Firefox")
                        .setMajorVersion("128")
                        .setFullVersion("128.0")
                        .build()
                } else {
                    UserAgentMetadata.BrandVersion.Builder()
                        .setBrand("Chromium")
                        .setMajorVersion("131")
                        .setFullVersion("131.0.0.0")
                        .build()
                }
                val meta = UserAgentMetadata.Builder()
                    .setBrandVersionList(listOf(brand))
                    .setPlatform(identity.chPlatform)
                    .setPlatformVersion("15.0.0")
                    .setArchitecture(if (identity.isMobile) "arm" else "x86")
                    .setBitness(64)
                    .setMobile(identity.isMobile)
                    .setModel(if (identity.isMobile) identity.deviceLabel else "")
                    .setFullVersion(if (identity.userAgent.contains("Firefox", ignoreCase = true)) "128.0" else "131.0.0.0")
                    .build()
                WebSettingsCompat.setUserAgentMetadata(ws, meta)
            }
        }

        // Install synchronous Document-Start script so WebRTC/Timezone/Canvas/Navigator shields run BEFORE any website JS
        if (settings.javascriptEnabled && isDocumentStartScriptSupported) {
            installDocumentStartHooks(webView, settings, sessionEpoch)
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, !settings.blockThirdPartyCookies)
    }

    private fun installDocumentStartHooks(
        webView: WebView,
        settings: BrowserSettings,
        sessionEpoch: Long,
    ) {
        val spoofScript = WebSpoofingEngine.buildAntiFingerprintScript(settings.spoofConfig, sessionEpoch)
        val combined = buildString {
            append(WebInspectorInjector.buildEarlyHooksScript())
            if (spoofScript.isNotBlank()) {
                append('\n')
                append(spoofScript)
            }
        }
        val sig = combined.hashCode().toString()
        val existing = synchronized(documentStartScripts) { documentStartScripts[webView] }
        if (existing?.first == sig) return

        runCatching {
            existing?.second?.remove()
            val handler = WebViewCompat.addDocumentStartJavaScript(webView, combined, setOf("*"))
            synchronized(documentStartScripts) {
                documentStartScripts[webView] = sig to handler
            }
        }
    }
}
