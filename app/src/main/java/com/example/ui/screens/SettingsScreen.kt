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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.privacy.WebSpoofingEngine
import com.example.translate.TranslateLanguage
import com.example.ui.BrowserUiState
import com.example.ui.BrowserViewModel
import com.example.ui.theme.BurnCrimson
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
    onOpenFootprint: () -> Unit,
    onOpenSpoofing: () -> Unit,
    onOpenAiModels: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var socksHostInput by remember(settings.socksHost) { mutableStateOf(settings.socksHost) }
    var socksPortInput by remember(settings.socksPort) { mutableStateOf(settings.socksPort.toString()) }
    var customSearchInput by remember(settings.customSearchUrl) { mutableStateOf(settings.customSearchUrl) }
    var translateMenuOpen by remember { mutableStateOf(false) }

    val resolvedSpoof = remember(settings.spoofConfig, uiState.telemetry.epoch) {
        WebSpoofingEngine.resolveIdentity(settings.spoofConfig, uiState.telemetry.epoch)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Browser Settings") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val torState = uiState.torState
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
                            Text("Built-in Tor 0.4.9 Daemon", style = MaterialTheme.typography.titleLarge)
                        }
                        SettingSwitchRow(
                            title = "Use Built-in Tor Engine",
                            subtitle = "Runs Tor inside HexTor so .onion v3 & dark web links work without Orbot",
                            checked = settings.useEmbeddedTor,
                            onCheckedChange = viewModel::setUseEmbeddedTor,
                            tag = "switch_embedded_tor",
                        )
                        if (settings.useEmbeddedTor) {
                            Text(
                                text = "${torState.statusLine} (${torState.bootstrapPercent}%)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (torState.isReady) CyberEmeraldBright else DeepCyan,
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
                                    label = { Text("SOCKS5 / Proxy Host") },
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
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Search Engine", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Select default Omnibox engine or tap Open to browse an .onion index directly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        SearchEngineOption.entries.forEach { option ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setSearchEngine(option) }
                                    .padding(vertical = 4.dp)
                                    .testTag("search_engine_${option.name}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = settings.searchEngine == option,
                                    onClick = { viewModel.setSearchEngine(option) },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                if (option != SearchEngineOption.CUSTOM) {
                                    TextButton(
                                        onClick = {
                                            viewModel.navigateActiveTab(option.homeUrl)
                                            onBack()
                                        },
                                        modifier = Modifier.testTag("search_engine_open_${option.name}"),
                                    ) {
                                        Text("Open", color = DeepCyan)
                                    }
                                }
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
                val aiConfig = settings.aiConfig
                val activeModel = aiConfig.activeModel
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Psychology, contentDescription = null, tint = CyberEmeraldBright)
                            Spacer(Modifier.width(8.dp))
                            Text("AI Site Intel & Models", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            text = if (activeModel != null) {
                                "Active Model: ${activeModel.title} (${activeModel.modelId}) • ${aiConfig.models.size} saved"
                            } else {
                                "No API keys configured yet. Add your Gemini, OpenAI, Groq, OpenRouter, DeepSeek, or Claude key locally."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SettingSwitchRow(
                            title = "Floating AI Button on Websites",
                            subtitle = "Displays quick AI Intel overlay button on loaded pages",
                            checked = aiConfig.floatingAiButtonEnabled,
                            onCheckedChange = viewModel::setFloatingAiButtonEnabled,
                            tag = "settings_switch_ai_floating",
                        )
                        Button(
                            onClick = onOpenAiModels,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_open_ai_models_button"),
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Manage AI Models & API Keys")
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Browser Behavior & Display", style = MaterialTheme.typography.titleLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Default Page Zoom: ${settings.pageZoomPercent}%", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { viewModel.adjustPageZoom(-10) }) { Text("-") }
                                OutlinedButton(onClick = { viewModel.resetPageZoom() }) { Text("100%") }
                                OutlinedButton(onClick = { viewModel.adjustPageZoom(10) }) { Text("+") }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = translateMenuOpen,
                            onExpandedChange = { translateMenuOpen = it },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = settings.translateTargetLang.label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Default Translation Target") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = translateMenuOpen)
                                },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("settings_translate_dropdown"),
                            )
                            ExposedDropdownMenu(
                                expanded = translateMenuOpen,
                                onDismissRequest = { translateMenuOpen = false },
                            ) {
                                TranslateLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = { Text("${lang.label} (${lang.code})") },
                                        onClick = {
                                            viewModel.setTranslateTargetLanguage(lang)
                                            translateMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }

                        SettingSwitchRow(
                            title = "Ephemeral Ghost Mode",
                            subtitle = "Never write browsing history or site DBs to disk",
                            checked = settings.ephemeralGhostMode,
                            onCheckedChange = viewModel::setEphemeralGhostMode,
                            tag = "switch_ghost_mode",
                        )
                        SettingSwitchRow(
                            title = "JavaScript Engine",
                            subtitle = "Disable for strict static hidden-service hardening",
                            checked = settings.javascriptEnabled,
                            onCheckedChange = viewModel::setJavascriptEnabled,
                            tag = "switch_js",
                        )
                        SettingSwitchRow(
                            title = "Strip Referer Header",
                            subtitle = "Strips Referer headers inside native relay",
                            checked = settings.stripReferer,
                            onCheckedChange = viewModel::setStripReferer,
                            tag = "switch_strip_referer",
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
                val spoofEnabled = settings.spoofConfig.enabled
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (spoofEnabled) CyberEmeraldBright.copy(alpha = 0.5f) else BurnCrimson.copy(alpha = 0.6f),
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Shield,
                                contentDescription = null,
                                tint = if (spoofEnabled) CyberEmeraldBright else BurnCrimson,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Identity & Spoofing Studio", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            text = if (spoofEnabled) {
                                "Active Identity: ${resolvedSpoof.deviceLabel} • ${resolvedSpoof.screenWidth}x${resolvedSpoof.screenHeight} • ${resolvedSpoof.timezoneId}"
                            } else {
                                "Spoofing shield disabled — real phone parameters exposed"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onOpenFootprint,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_open_footprint_button"),
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = CyberEmeraldBright)
                                Spacer(Modifier.width(6.dp))
                                Text("Leak Audit")
                            }
                            Button(
                                onClick = onOpenSpoofing,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_open_spoofing_button"),
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Spoofing")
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Build, contentDescription = null, tint = DeepCyan)
                            Spacer(Modifier.width(8.dp))
                            Text("C++17 NDK Engine", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            text = "Active Runtime: ${uiState.telemetry.engineName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnionVioletBright,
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
            .padding(vertical = 4.dp),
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
