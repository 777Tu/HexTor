package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.RoutingMode
import com.example.data.preferences.SearchEngineOption
import com.example.ui.BrowserUiState
import com.example.ui.BrowserViewModel
import com.example.ui.theme.CyberEmeraldBright
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OnionVioletBright

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: BrowserSettings,
    uiState: BrowserUiState,
    viewModel: BrowserViewModel,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var socksHostInput by remember(settings.socksHost) { mutableStateOf(settings.socksHost) }
    var socksPortInput by remember(settings.socksPort) { mutableStateOf(settings.socksPort.toString()) }
    var customSearchInput by remember(settings.customSearchUrl) { mutableStateOf(settings.customSearchUrl) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Relay & Privacy Settings") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button"),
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
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Routing Architecture", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        RoutingMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setRoutingMode(mode) }
                                    .padding(vertical = 8.dp)
                                    .testTag("routing_mode_${mode.name}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = settings.routingMode == mode,
                                    onClick = { viewModel.setRoutingMode(mode) },
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(mode.label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        mode.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                val torState = uiState.torState
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, CyberEmeraldBright.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = CyberEmeraldBright)
                            Spacer(Modifier.width(8.dp))
                            Text("Built-in Tor 0.4.9 Daemon", style = MaterialTheme.typography.titleLarge)
                        }
                        SettingSwitchRow(
                            title = "Use Built-in Tor Engine",
                            subtitle = "Runs Tor inside DeepOnion so .onion v3 & dark web links work without Orbot",
                            checked = settings.useEmbeddedTor,
                            onCheckedChange = viewModel::setUseEmbeddedTor,
                            tag = "switch_embedded_tor",
                        )
                        if (settings.useEmbeddedTor) {
                            Text(
                                text = "${torState.statusLine} (${torState.bootstrapPercent}%)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (torState.isReady) CyberEmeraldBright else OnionVioletBright,
                            )
                            if (torState.lastNotice.isNotBlank()) {
                                Text(
                                    text = torState.lastNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = viewModel::retryEmbeddedTor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("restart_embedded_tor_button"),
                            ) {
                                Text("Restart Built-in Tor Daemon")
                            }
                        } else {
                            Text(
                                text = if (uiState.torSocksReachable) {
                                    "External SOCKS5 reachable on ${settings.socksHost}:${settings.socksPort}"
                                } else {
                                    "No external SOCKS5 daemon detected on ${settings.socksHost}:${settings.socksPort}."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (uiState.torSocksReachable) CyberEmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = socksHostInput,
                                    onValueChange = { socksHostInput = it },
                                    label = { Text("SOCKS5 Host") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    modifier = Modifier
                                        .weight(2f)
                                        .testTag("socks_host_input"),
                                )
                                OutlinedTextField(
                                    value = socksPortInput,
                                    onValueChange = { socksPortInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Port") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("socks_port_input"),
                                )
                            }
                            Button(
                                onClick = {
                                    val port = socksPortInput.toIntOrNull() ?: 9050
                                    viewModel.updateSocksConfig(socksHostInput, port)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("apply_socks_button"),
                            ) {
                                Text("Apply External SOCKS5 Config")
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
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Zero-Filter & Privacy Controls", style = MaterialTheme.typography.titleLarge)
                        SettingSwitchRow(
                            title = "Ephemeral Ghost Mode",
                            subtitle = "Never write browsing history or site DBs to disk",
                            checked = settings.ephemeralGhostMode,
                            onCheckedChange = viewModel::setEphemeralGhostMode,
                            tag = "switch_ghost_mode",
                        )
                        SettingSwitchRow(
                            title = "JavaScript Engine",
                            subtitle = "Disable for maximum hidden-service hardening",
                            checked = settings.javascriptEnabled,
                            onCheckedChange = viewModel::setJavascriptEnabled,
                            tag = "switch_js",
                        )
                        SettingSwitchRow(
                            title = "Desktop User-Agent",
                            subtitle = "Mask mobile device model with Firefox ESR desktop UA",
                            checked = settings.desktopUserAgent,
                            onCheckedChange = viewModel::setDesktopUserAgent,
                            tag = "switch_desktop_ua",
                        )
                        SettingSwitchRow(
                            title = "Block Third-Party Cookies",
                            subtitle = "Isolate cross-site tracking cookies",
                            checked = settings.blockThirdPartyCookies,
                            onCheckedChange = viewModel::setBlockThirdPartyCookies,
                            tag = "switch_3p_cookies",
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Search Engine", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        SearchEngineOption.entries.forEach { option ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setSearchEngine(option) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = settings.searchEngine == option,
                                    onClick = { viewModel.setSearchEngine(option) },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(option.label, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        if (settings.searchEngine == SearchEngineOption.CUSTOM) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customSearchInput,
                                onValueChange = {
                                    customSearchInput = it
                                    viewModel.setCustomSearchUrl(it)
                                },
                                label = { Text("Template URL (use %s for query)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, OnionVioletBright.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Build, contentDescription = null, tint = DeepCyan)
                            Spacer(Modifier.width(8.dp))
                            Text("C++17 NDK & GitHub CI/CD", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            text = "Native C++17 engine sources (onion_crypto.cpp, socks5_relay.cpp, jni_bridge.cpp) " +
                                "compile automatically via .github/workflows/android-build.yml for arm64-v8a, armeabi-v7a, and x86_64.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Active Runtime: ${uiState.telemetry.engineName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberEmeraldBright,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}
