package com.example.data.ai

import com.example.nativebridge.RelayTelemetry

data class OnionAnalysisResult(
    val summary: String,
    val isFirebaseAiActive: Boolean,
    val notice: String,
)

interface OnionAiRepository {
    suspend fun analyzeTarget(
        query: String,
        currentUrl: String,
        headersPreview: String,
        telemetry: RelayTelemetry,
    ): OnionAnalysisResult
}

/**
 * Local diagnostic fallback used when Firebase AI Logic setup has not been confirmed/provisioned.
 * Performs deterministic inspection of URL structure, v3 .onion formatting, HTTP headers, and
 * native relay telemetry, while surfacing a clear notice that cloud Gemini Thinking Mode requires
 * Firebase AI Logic provisioning.
 */
class LocalDiagnosticAiRepository : OnionAiRepository {
    override suspend fun analyzeTarget(
        query: String,
        currentUrl: String,
        headersPreview: String,
        telemetry: RelayTelemetry,
    ): OnionAnalysisResult {
        val host = runCatching { java.net.URI(currentUrl).host.orEmpty() }.getOrDefault("")
        val isOnion = host.endsWith(".onion", ignoreCase = true)
        val headerLines = headersPreview.lines().filter { it.isNotBlank() }.take(10)

        val report = buildString {
            appendLine("DeepOnion Local Diagnostic Report")
            appendLine("Query: ${query.ifBlank { "Inspect current session & target" }}")
            appendLine()
            appendLine("• Target URL: ${currentUrl.ifBlank { "Start Page (no active URL)" }}")
            appendLine("• Onion Routing: ${if (isOnion) ".onion hidden service target (remote SOCKS5 DNS active)" else "Clearnet / IP target"}")
            appendLine("• Relay Engine: ${telemetry.engineName} (port ${telemetry.localPort})")
            appendLine("• Active Circuit: #${telemetry.circuitId} (Epoch ${telemetry.epoch})")
            appendLine("  Guard=${telemetry.guardHop.take(8)} -> Middle=${telemetry.middleHop.take(8)} -> Exit=${telemetry.exitHop.take(8)}")
            appendLine("• Traffic Counters: ↑ ${telemetry.bytesOut} B out / ↓ ${telemetry.bytesIn} B in")
            if (headerLines.isNotEmpty()) {
                appendLine()
                appendLine("Captured HTTP Headers:")
                headerLines.forEach { appendLine("  $it") }
            }
        }

        return OnionAnalysisResult(
            summary = report,
            isFirebaseAiActive = false,
            notice = "Cloud Gemini Thinking Mode requires Firebase AI Logic setup in AI Studio. Currently running offline local circuit & header diagnostics.",
        )
    }
}
