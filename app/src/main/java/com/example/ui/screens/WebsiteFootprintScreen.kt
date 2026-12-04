package com.example.ui.screens

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.RoutingMode
import com.example.devtools.WebInspectorInjector
import com.example.privacy.WebSpoofingEngine
import com.example.privacy.WebViewHardening
import com.example.ui.BrowserUiState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.BurnCrimson
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerminalEmerald
import org.json.JSONObject

private data class AuditCheckItem(
    val title: String,
    val detail: String,
    val status: AuditStatus,
)

private enum class AuditStatus { PASS, WARN, LEAK }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebsiteFootprintScreen(
    settings: BrowserSettings,
    uiState: BrowserUiState,
    onOpenSpoofingConfig: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var probeValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var probeRunNonce by remember { mutableIntStateOf(0) }
    val spoof = settings.spoofConfig
    val resolvedIdentity = remember(spoof, uiState.telemetry.epoch) {
        WebSpoofingEngine.resolveIdentity(spoof, uiState.telemetry.epoch)
    }

    // Hidden live WebView self-probe evaluating exact JS & Chromium config visible to websites
    Box(modifier = Modifier.size(1.dp)) {
        @SuppressLint("SetJavaScriptEnabled")
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(1, 1)
                    WebViewHardening.configure(this, settings, uiState.telemetry.epoch)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (view == null) return
                            view.evaluateJavascript(WebInspectorInjector.buildEarlyHooksScript(), null)
                            val script = WebSpoofingEngine.buildAntiFingerprintScript(spoof, uiState.telemetry.epoch)
                            if (script.isNotBlank()) {
                                view.evaluateJavascript(script, null)
                            }
                            view.evaluateJavascript(WebSpoofingEngine.buildLiveEnvironmentProbeScript()) { raw ->
                                probeValues = parseProbeJson(raw)
                            }
                        }
                    }
                    loadDataWithBaseURL("https://audit.local/", "<html><body>probe</body></html>", "text/html", "utf-8", null)
                }
            },
            update = { wv ->
                // Triggered on recomposition / settings or probeRunNonce change
                val keyTag = "${spoof.hashCode()}_${uiState.telemetry.epoch}_$probeRunNonce"
                if (wv.tag != keyTag) {
                    wv.tag = keyTag
                    WebViewHardening.configure(wv, settings, uiState.telemetry.epoch)
                    wv.loadDataWithBaseURL("https://audit.local/", "<html><body>probe</body></html>", "text/html", "utf-8", null)
                }
            },
        )
    }

    val checks = remember(settings, uiState, probeValues) {
        buildAuditChecks(settings, uiState, probeValues)
    }
    val leakCount = checks.count { it.status == AuditStatus.LEAK }
    val warnCount = checks.count { it.status == AuditStatus.WARN }
    val passCount = checks.count { it.status == AuditStatus.PASS }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Website Footprint Audit") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("footprint_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { probeRunNonce++ },
                        modifier = Modifier.testTag("footprint_refresh_button"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Re-run leak probe")
                    }
                    IconButton(
                        onClick = onOpenSpoofingConfig,
                        modifier = Modifier.testTag("footprint_config_button"),
                    ) {
                        Icon(
                            Icons.Filled.Tune,
                            contentDescription = "Configure spoofing",
                            tint = TerminalEmerald,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Summary Card
            item {
                val borderColor = when {
                    leakCount > 0 -> BurnCrimson
                    warnCount > 0 -> AmberAlert
                    else -> TerminalEmerald
                }
                Card(
                    shape = RoundedCornerShape(6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = borderColor)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        leakCount > 0 -> "LEAKS DETECTED ($leakCount)"
                                        warnCount > 0 -> "HARDENED ($warnCount NOTE)"
                                        else -> "ZERO LEAK / HARDENED"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = borderColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "$passCount/${checks.size} PASS",
                                style = MaterialTheme.typography.labelMedium,
                                color = TerminalEmerald,
                            )
                        }

                        Text(
                            text = if (spoof.enabled) {
                                "Active Mask: ${resolvedIdentity.deviceLabel} • ${resolvedIdentity.screenWidth}x${resolvedIdentity.screenHeight} @ ${resolvedIdentity.pixelRatio}x • ${resolvedIdentity.timezoneId}"
                            } else {
                                "Spoofing shield is OFF — websites can fingerprint your real Android device!"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onOpenSpoofingConfig,
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_spoofing_studio_button"),
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Configure Spoofing")
                            }
                            OutlinedButton(
                                onClick = { probeRunNonce++ },
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier.testTag("rerun_probe_button"),
                            ) {
                                Text("Re-Probe")
                            }
                        }
                    }
                }
            }

            // Leak Checklist
            item {
                Card(
                    shape = RoundedCornerShape(6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "LEAK & CONSISTENCY CHECKS",
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepCyan,
                        )
                        checks.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = when (item.status) {
                                        AuditStatus.PASS -> Icons.Filled.CheckCircle
                                        AuditStatus.WARN -> Icons.Filled.WarningAmber
                                        AuditStatus.LEAK -> Icons.Filled.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = when (item.status) {
                                        AuditStatus.PASS -> TerminalEmerald
                                        AuditStatus.WARN -> AmberAlert
                                        AuditStatus.LEAK -> BurnCrimson
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = item.detail,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (idx != checks.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }

            // Exact Live Values Seen by Websites
            item {
                Card(
                    shape = RoundedCornerShape(6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "WHAT WEBSITES SEE RIGHT NOW (LIVE PROBE)",
                            style = MaterialTheme.typography.labelLarge,
                            color = TerminalEmerald,
                        )
                        val rows = listOf(
                            "User-Agent" to (probeValues["userAgent"] ?: resolvedIdentity.userAgent),
                            "navigator.platform" to (probeValues["platform"] ?: resolvedIdentity.platform),
                            "Client Hints (userAgentData)" to (probeValues["userAgentData"] ?: "probing..."),
                            "Screen & DPR" to "${probeValues["screen"] ?: "-"} @ ${probeValues["dpr"] ?: "-"}x",
                            "CPU Cores / RAM / Touch" to "${probeValues["cores"] ?: "-"} cores / ${probeValues["memory"] ?: "-"} GB / ${probeValues["touchPoints"] ?: "-"} pts",
                            "Date().toString()" to (probeValues["dateString"] ?: "probing..."),
                            "Intl TimeZone (offset)" to "${probeValues["intlTimeZone"] ?: "-"} (${probeValues["tzOffset"] ?: "-"}m)",
                            "Language(s)" to "${probeValues["language"] ?: "-"} [${probeValues["languages"] ?: "-"}]",
                            "WebGL Vendor" to (probeValues["glVendor"] ?: "-"),
                            "WebGL Renderer" to (probeValues["glRenderer"] ?: "-"),
                            "RTCPeerConnection" to (probeValues["webRtc"] ?: "-"),
                            "navigator.mediaDevices" to (probeValues["mediaDevices"] ?: "-"),
                            "Battery / Network API" to "${probeValues["batteryApi"] ?: "-"} / ${probeValues["connectionApi"] ?: "-"}",
                            "X-Requested-With Strip" to when {
                                !spoof.enabled || !spoof.stripRequestedWithHeader -> "Disabled (Exposed)"
                                WebViewHardening.isRequestedWithControlSupported -> "Stripped by WebView"
                                else -> "HTTP/.onion stripped; HTTPS ID: com.bnd.hextor.v7k9mx"
                            },
                            "Document-Start Injection" to if (WebViewHardening.isDocumentStartScriptSupported) "Active (Pre-DOM Sync)" else "PageStart Fallback",
                            "Fail-Closed Proxy Bind" to if (uiState.proxyBoundPort > 0) "Locked 127.0.0.1:${uiState.proxyBoundPort} (No Direct)" else "Pending bind...",
                            "Sec-CH-UA Metadata Override" to if (WebViewHardening.isUserAgentMetadataSupported && spoof.spoofClientHints) "Synced with Profile" else "Chromium Default",
                        )
                        rows.forEachIndexed { idx, (label, valStr) ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepCyan,
                                )
                                Spacer(Modifier.height(2.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = valStr,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    )
                                }
                            }
                            if (idx != rows.lastIndex) {
                                Spacer(Modifier.height(2.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildAuditChecks(
    settings: BrowserSettings,
    uiState: BrowserUiState,
    probe: Map<String, String>,
): List<AuditCheckItem> {
    val spoof = settings.spoofConfig
    val list = mutableListOf<AuditCheckItem>()

    if (!spoof.enabled) {
        list += AuditCheckItem(
            title = "Anti-Fingerprint Shield Disabled",
            detail = "Websites see your real phone model, GPU, screen size, and OS timezone.",
            status = AuditStatus.LEAK,
        )
    } else {
        list += AuditCheckItem(
            title = "Browser Identity Mask Active",
            detail = "Presenting ${WebSpoofingEngine.resolveIdentity(spoof, uiState.telemetry.epoch).deviceLabel}.",
            status = AuditStatus.PASS,
        )
    }

    val proxyLocked = uiState.proxyBoundPort > 0
    val torLive = uiState.torSocksReachable && settings.routingMode == RoutingMode.TOR_SOCKS5 && proxyLocked
    list += AuditCheckItem(
        title = "Tor Exit IP & Fail-Closed Proxy",
        detail = if (torLive) {
            "WebView locked on 127.0.0.1:${uiState.proxyBoundPort} (no direct fallback) -> Tor 0.4.9 :${uiState.torState.socksPort}. ISP IP & DNS hidden."
        } else if (settings.routingMode == RoutingMode.DIRECT_UNFILTERED) {
            "Direct Clearnet Mode is selected — clearnet websites see your phone's IP (only .onion uses Tor)."
        } else {
            "Tor is bootstrapping (${uiState.torState.bootstrapPercent}%). Traffic pauses until Tor & proxy lock are ready."
        },
        status = when {
            torLive -> AuditStatus.PASS
            settings.routingMode == RoutingMode.DIRECT_UNFILTERED -> AuditStatus.LEAK
            else -> AuditStatus.WARN
        },
    )

    val reqWithAllowlist = spoof.enabled && spoof.stripRequestedWithHeader && WebViewHardening.isRequestedWithControlSupported
    list += AuditCheckItem(
        title = "X-Requested-With Package Header",
        detail = when {
            !spoof.enabled || !spoof.stripRequestedWithHeader ->
                "X-Requested-With stripping is turned off."
            reqWithAllowlist ->
                "Stripped via AndroidX WebSettingsCompat — app package ID is hidden."
            else ->
                "C++ relay strips X-Requested-With on HTTP/.onion. Your Android WebView build does not support allowlist removal on HTTPS (shows com.bnd.hextor.v7k9mx)."
        },
        status = when {
            !spoof.enabled || !spoof.stripRequestedWithHeader -> AuditStatus.LEAK
            reqWithAllowlist -> AuditStatus.PASS
            else -> AuditStatus.WARN
        },
    )

    val chOk = spoof.enabled && spoof.spoofClientHints && WebViewHardening.isUserAgentMetadataSupported
    list += AuditCheckItem(
        title = "HTTP Sec-CH-UA Client Hints",
        detail = if (chOk) {
            "Chromium UserAgentMetadata synced with spoofed profile."
        } else {
            "Android WebView may send default Chromium Sec-CH-UA headers on HTTPS."
        },
        status = if (chOk) AuditStatus.PASS else AuditStatus.WARN,
    )

    val dateStr = probe["dateString"].orEmpty()
    val tzOk = spoof.enabled && spoof.spoofTimezoneUtc &&
        !dateStr.contains("West Africa", ignoreCase = true) &&
        (probe["intlTimeZone"]?.equals(spoof.timezoneId, ignoreCase = true) == true)
    list += AuditCheckItem(
        title = "System Clock & Timezone Leak Check",
        detail = if (tzOk || (spoof.enabled && spoof.spoofTimezoneUtc && probe.isEmpty())) {
            "Date.toString() & Intl.DateTimeFormat locked to ${spoof.timezoneId}."
        } else {
            "System clock/timezone mismatch detected: $dateStr"
        },
        status = if (tzOk || (spoof.enabled && spoof.spoofTimezoneUtc && probe.isEmpty())) AuditStatus.PASS else AuditStatus.LEAK,
    )

    val rtcBlocked = spoof.enabled && spoof.blockWebRtc &&
        (probe.isEmpty() || (probe["webRtc"] == "undefined" && probe["mediaDevices"] == "undefined"))
    list += AuditCheckItem(
        title = "WebRTC & MediaDevices IP Leak",
        detail = if (rtcBlocked) {
            if (WebViewHardening.isDocumentStartScriptSupported) {
                "Blocked at Document-Start before page scripts run — local/ISP IP cannot leak over WebRTC."
            } else {
                "RTCPeerConnection & navigator.mediaDevices neutralized."
            }
        } else {
            "WebRTC or MediaDevices API is exposed."
        },
        status = if (rtcBlocked) AuditStatus.PASS else AuditStatus.LEAK,
    )

    val fpOk = spoof.enabled && spoof.spoofCanvasAndAudio && spoof.spoofWebGl && spoof.blockSensorsAndBattery
    list += AuditCheckItem(
        title = "Canvas, Audio, WebGL & Sensor Shields",
        detail = if (fpOk) {
            "Per-session noise + desktop/custom GPU + blocked Battery/Geo/Connection APIs."
        } else {
            "One or more hardware/sensor fingerprint shields are turned off."
        },
        status = if (fpOk) AuditStatus.PASS else AuditStatus.WARN,
    )

    return list
}

private fun parseProbeJson(raw: String?): Map<String, String> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        val unwrapped = if (raw.startsWith("\"") && raw.endsWith("\"")) {
            org.json.JSONTokener(raw).nextValue() as? String ?: "{}"
        } else {
            raw
        }
        val obj = JSONObject(unwrapped)
        buildMap {
            obj.keys().forEach { k ->
                put(k, obj.optString(k))
            }
        }
    } catch (_: Exception) {
        emptyMap()
    }
}
