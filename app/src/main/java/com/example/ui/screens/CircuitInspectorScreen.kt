package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.BrowserUiState
import com.example.ui.BrowserViewModel
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.BurnCrimson
import com.example.ui.theme.CyberEmeraldBright
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OnionVioletBright

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircuitInspectorScreen(
    uiState: BrowserUiState,
    viewModel: BrowserViewModel,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val telemetry = uiState.telemetry
    var inspectUrlInput by remember(uiState.activeTab.url) {
        mutableStateOf(uiState.activeTab.url.ifBlank { "https://check.torproject.org" })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Deep Circuit & Inspector") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("circuit_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = CyberEmeraldBright)
                            Spacer(Modifier.width(8.dp))
                            Text("Native Relay Telemetry", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            text = telemetry.engineName,
                            style = MaterialTheme.typography.labelMedium,
                            color = DeepCyan,
                        )
                        TelemetryRow("Loopback Bind", "127.0.0.1:${telemetry.localPort}")
                        TelemetryRow("Relay Running", if (telemetry.running) "ACTIVE" else "STOPPED")
                        TelemetryRow(
                            "Embedded Tor Daemon",
                            "${uiState.torState.lifecycle.name} (${uiState.torState.bootstrapPercent}%)",
                        )
                        TelemetryRow(
                            "Upstream Tor SOCKS5",
                            "${telemetry.socksHost}:${telemetry.socksPort} (${if (uiState.torSocksReachable) "REACHABLE" else "CONNECTING"})",
                        )
                        TelemetryRow("Active / Total Streams", "${telemetry.activeStreams} / ${telemetry.totalConnections}")
                        TelemetryRow("Traffic (Out / In)", "${telemetry.bytesOut} B / ${telemetry.bytesIn} B")
                        TelemetryRow("Last Target Host", telemetry.lastTarget)
                        if (uiState.torState.lastNotice.isNotBlank()) {
                            Text(
                                text = uiState.torState.lastNotice,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, OnionVioletBright.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Hub, contentDescription = null, tint = OnionVioletBright)
                            Spacer(Modifier.width(8.dp))
                            Text("3-Hop Onion Circuit", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            text = "Circuit #${telemetry.circuitId} • Epoch ${telemetry.epoch}",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnionVioletBright,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HopBox("GUARD", telemetry.guardHop, Modifier.weight(1f))
                            HopBox("MIDDLE", telemetry.middleHop, Modifier.weight(1f))
                            HopBox("EXIT", telemetry.exitHop, Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = viewModel::burnIdentityAndRotateCircuit,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("circuit_rotate_button"),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Rotate Circuit")
                            }
                            OutlinedButton(
                                onClick = viewModel::runCellSelfTest,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("circuit_cell_test_button"),
                            ) {
                                Text("514B Cell Test")
                            }
                        }

                        uiState.cellSelfTestPassed?.let { ok ->
                            Text(
                                text = if (ok) "ChaCha20 3-layer 514B Tor cell wrap/peel: PASS"
                                else "Cell self-test: FAIL",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (ok) CyberEmeraldBright else BurnCrimson,
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = CyberEmeraldBright)
                            Spacer(Modifier.width(8.dp))
                            Text("v3 .onion Address Validator", style = MaterialTheme.typography.titleLarge)
                        }
                        OutlinedTextField(
                            value = uiState.onionValidationInput,
                            onValueChange = viewModel::onOnionValidationInput,
                            label = { Text("Paste 56-char v3 .onion hostname") },
                            placeholder = { Text("duckduckgogg42xjoc72x3sjasowoarfbgcmvfimaftt6twagswzczad.onion") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onion_validator_input"),
                        )
                        uiState.onionValidationResult?.let { isValid ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isValid) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (isValid) CyberEmeraldBright else BurnCrimson,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isValid) {
                                        "Valid Tor v3 address (56 base32 chars, 35B decoded, version 0x03)"
                                    } else {
                                        "Invalid v3 .onion format (must be 56 base32 chars + version 0x03)"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isValid) CyberEmeraldBright else BurnCrimson,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Raw HTTP Headers & Source Inspector", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = inspectUrlInput,
                            onValueChange = { inspectUrlInput = it },
                            label = { Text("Target URL") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inspector_url_input"),
                        )
                        Button(
                            onClick = { viewModel.inspectActiveOrUrl(inspectUrlInput) },
                            enabled = !uiState.isInspecting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inspector_fetch_button"),
                        ) {
                            if (uiState.isInspecting) {
                                CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Fetch Raw Headers & HTML via Relay")
                            }
                        }

                        uiState.inspection?.let { insp ->
                            if (insp.errorMessage != null) {
                                Text(
                                    text = "Error: ${insp.errorMessage}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BurnCrimson,
                                )
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "${insp.headers}\n--- SOURCE PREVIEW ---\n${insp.sourcePreview.take(2500)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Deep Onion Session Analyst", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = uiState.aiQueryInput,
                            onValueChange = viewModel::onAiQueryChanged,
                            label = { Text("Ask about headers, .onion routing, or circuit state") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analyst_query_input"),
                        )
                        OutlinedButton(
                            onClick = viewModel::runDiagnosticAnalysis,
                            enabled = !uiState.isAiAnalyzing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analyst_run_button"),
                        ) {
                            Text("Run Session & Header Diagnostics")
                        }

                        uiState.aiAnalysisResult?.let { analysis ->
                            Surface(
                                color = AmberAlert.copy(alpha = 0.12f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = analysis.notice,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AmberAlert,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = analysis.summary,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun HopBox(role: String, fingerprint: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = role,
                style = MaterialTheme.typography.labelSmall,
                color = CyberEmeraldBright,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = fingerprint.take(10),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
