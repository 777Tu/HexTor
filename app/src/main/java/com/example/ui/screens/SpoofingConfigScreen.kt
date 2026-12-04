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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.preferences.BrowserSettings
import com.example.privacy.SpoofLocalePreset
import com.example.privacy.SpoofProfile
import com.example.privacy.SpoofTimezonePreset
import com.example.privacy.WebSpoofingEngine
import com.example.ui.BrowserUiState
import com.example.ui.BrowserViewModel
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerminalEmerald

private enum class SpoofSectionTab(val label: String) {
    DEVICE("Device & Screen"),
    TIME("Time & Locale"),
    GPU("GPU & Hash"),
    HEADERS("Headers & Sensors"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpoofingConfigScreen(
    settings: BrowserSettings,
    uiState: BrowserUiState,
    viewModel: BrowserViewModel,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val spoof = settings.spoofConfig
    var selectedSection by remember { mutableIntStateOf(0) }
    val resolved = remember(spoof, uiState.telemetry.epoch) {
        WebSpoofingEngine.resolveIdentity(spoof, uiState.telemetry.epoch)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Spoofing Studio") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("spoof_back_button"),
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Master Switch + Active Identity Summary
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = TerminalEmerald)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Web Spoofing Shield", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${resolved.deviceLabel} • ${resolved.screenWidth}x${resolved.screenHeight} • ${resolved.timezoneId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TerminalEmerald,
                            )
                        }
                        Switch(
                            checked = spoof.enabled,
                            onCheckedChange = viewModel::setSpoofEnabled,
                            modifier = Modifier.testTag("switch_spoof_master"),
                        )
                    }

                    // Labeled Section Tabs inside Spoofing
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(SpoofSectionTab.entries.size) { idx ->
                            val tab = SpoofSectionTab.entries[idx]
                            val sel = selectedSection == idx
                            FilterChip(
                                selected = sel,
                                onClick = { selectedSection = idx },
                                label = { Text(tab.label) },
                                shape = RoundedCornerShape(5.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TerminalEmerald.copy(alpha = 0.18f),
                                    selectedLabelColor = TerminalEmerald,
                                ),
                                modifier = Modifier.testTag("spoof_tab_${tab.name}"),
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (SpoofSectionTab.entries[selectedSection]) {
                    SpoofSectionTab.DEVICE -> {
                        item {
                            DevicePresetDropdownCard(
                                selectedProfile = spoof.profile,
                                onSelectProfile = viewModel::setSpoofProfile,
                            )
                        }
                        item {
                            ManualDeviceEditorCard(
                                settings = settings,
                                onApplyCustom = { name, ua, plat, w, h, dpr, cores, ram, touch ->
                                    viewModel.updateSpoofConfig { c ->
                                        c.copy(
                                            profile = SpoofProfile.CUSTOM_MANUAL,
                                            customDeviceName = name,
                                            customUserAgent = ua,
                                            customPlatform = plat,
                                            customScreenWidth = w,
                                            customScreenHeight = h,
                                            customPixelRatio = dpr,
                                            customHardwareConcurrency = cores,
                                            customDeviceMemory = ram,
                                            customMaxTouchPoints = touch,
                                        )
                                    }
                                    viewModel.showBanner("Applied manual device: $name (${w}x$h)")
                                },
                            )
                        }
                        item {
                            Card(
                                shape = RoundedCornerShape(6.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SpoofSwitchRow(
                                        title = "Mask Screen & Pixel Ratio",
                                        subtitle = "Overrides screen.width, height, availWidth & devicePixelRatio",
                                        checked = spoof.spoofScreenMetrics,
                                        onCheckedChange = { v -> viewModel.updateSpoofConfig { it.copy(spoofScreenMetrics = v) } },
                                        tag = "switch_spoof_screen",
                                    )
                                    SpoofSwitchRow(
                                        title = "Mask CPU Cores, RAM & Touch",
                                        subtitle = "Overrides hardwareConcurrency, deviceMemory & maxTouchPoints",
                                        checked = spoof.spoofHardwareStats,
                                        onCheckedChange = { v -> viewModel.updateSpoofConfig { it.copy(spoofHardwareStats = v) } },
                                        tag = "switch_spoof_hardware",
                                    )
                                }
                            }
                        }
                    }

                    SpoofSectionTab.TIME -> {
                        item {
                            TimeAndLocaleSectionCard(
                                settings = settings,
                                onToggleTz = { v -> viewModel.updateSpoofConfig { it.copy(spoofTimezoneUtc = v) } },
                                onUpdateTimeLocale = { tz, loc ->
                                    viewModel.updateSpoofConfig { it.copy(timezoneId = tz, localeTag = loc) }
                                    viewModel.showBanner("Time & Locale set: $tz ($loc)")
                                },
                            )
                        }
                    }

                    SpoofSectionTab.GPU -> {
                        item {
                            GpuAndFingerprintCard(
                                settings = settings,
                                onToggleWebGl = { v -> viewModel.updateSpoofConfig { it.copy(spoofWebGl = v) } },
                                onToggleCanvas = { v -> viewModel.updateSpoofConfig { it.copy(spoofCanvasAndAudio = v) } },
                                onApplyGpu = { vendor, renderer ->
                                    viewModel.updateSpoofConfig {
                                        it.copy(customWebGlVendor = vendor, customWebGlRenderer = renderer)
                                    }
                                    viewModel.showBanner("Updated WebGL GPU mask")
                                },
                            )
                        }
                    }

                    SpoofSectionTab.HEADERS -> {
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
                                        text = "HTTP HEADERS, WEBRTC & SENSORS",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = DeepCyan,
                                    )
                                    SpoofSwitchRow(
                                        title = "Strip X-Requested-With Header",
                                        subtitle = "Hides Android app package ID from HTTPS request headers",
                                        checked = spoof.stripRequestedWithHeader,
                                        onCheckedChange = { v -> viewModel.updateSpoofConfig { it.copy(stripRequestedWithHeader = v) } },
                                        tag = "switch_strip_xrw",
                                    )
                                    SpoofSwitchRow(
                                        title = "Spoof Sec-CH-UA Client Hints",
                                        subtitle = "Aligns HTTP Client Hints & navigator.userAgentData with selected device",
                                        checked = spoof.spoofClientHints,
                                        onCheckedChange = { v -> viewModel.updateSpoofConfig { it.copy(spoofClientHints = v) } },
                                        tag = "switch_spoof_ch",
                                    )
                                    SpoofSwitchRow(
                                        title = "Block WebRTC & MediaDevices",
                                        subtitle = "Neutralizes RTCPeerConnection & camera/mic device enumeration",
                                        checked = spoof.blockWebRtc,
                                        onCheckedChange = { v -> viewModel.updateSpoofConfig { it.copy(blockWebRtc = v) } },
                                        tag = "switch_block_webrtc",
                                    )
                                    SpoofSwitchRow(
                                        title = "Strip document.referrer",
                                        subtitle = "Prevents sites from reading previous visited URL in JS",
                                        checked = spoof.stripJsReferrer,
                                        onCheckedChange = { v -> viewModel.updateSpoofConfig { it.copy(stripJsReferrer = v) } },
                                        tag = "switch_strip_js_ref",
                                    )
                                    SpoofSwitchRow(
                                        title = "Block Battery, Geo & Network APIs",
                                        subtitle = "Disables getBattery(), geolocation, navigator.connection & bluetooth",
                                        checked = spoof.blockSensorsAndBattery,
                                        onCheckedChange = { v -> viewModel.updateSpoofConfig { it.copy(blockSensorsAndBattery = v) } },
                                        tag = "switch_block_sensors",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DevicePresetDropdownCard(
    selectedProfile: SpoofProfile,
    onSelectProfile: (SpoofProfile) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "PHONE / DEVICE PRESET DROPDOWN",
                style = MaterialTheme.typography.labelLarge,
                color = TerminalEmerald,
            )
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
            ) {
                OutlinedTextField(
                    value = "${selectedProfile.label} [${selectedProfile.category}]",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Select Device & Screen Preset") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("device_preset_dropdown"),
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    SpoofProfile.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = "${preset.label} (${preset.category})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (preset == selectedProfile) TerminalEmerald else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = preset.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = {
                                onSelectProfile(preset)
                                expanded = false
                            },
                            modifier = Modifier.testTag("preset_item_${preset.name}"),
                        )
                    }
                }
            }
            Text(
                text = selectedProfile.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ManualDeviceEditorCard(
    settings: BrowserSettings,
    onApplyCustom: (
        name: String,
        ua: String,
        platform: String,
        w: Int,
        h: Int,
        dpr: Float,
        cores: Int,
        ram: Int,
        touch: Int,
    ) -> Unit,
) {
    val c = settings.spoofConfig
    var deviceName by remember(c.customDeviceName) { mutableStateOf(c.customDeviceName) }
    var customUa by remember(c.customUserAgent) { mutableStateOf(c.customUserAgent) }
    var platform by remember(c.customPlatform) { mutableStateOf(c.customPlatform) }
    var widthText by remember(c.customScreenWidth) { mutableStateOf(c.customScreenWidth.toString()) }
    var heightText by remember(c.customScreenHeight) { mutableStateOf(c.customScreenHeight.toString()) }
    var dprText by remember(c.customPixelRatio) { mutableStateOf(c.customPixelRatio.toString()) }
    var coresText by remember(c.customHardwareConcurrency) { mutableStateOf(c.customHardwareConcurrency.toString()) }
    var ramText by remember(c.customDeviceMemory) { mutableStateOf(c.customDeviceMemory.toString()) }
    var touchText by remember(c.customMaxTouchPoints) { mutableStateOf(c.customMaxTouchPoints.toString()) }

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
                text = "MANUAL DEVICE & SCREEN EDITOR",
                style = MaterialTheme.typography.labelLarge,
                color = DeepCyan,
            )
            Text(
                text = "Type any custom phone model, screen dimensions, and hardware specs directly.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = deviceName,
                onValueChange = { deviceName = it },
                label = { Text("Phone / Device Model (e.g. Pixel 9, SM-S928B)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_device_name_input"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = widthText,
                    onValueChange = { widthText = it.filter(Char::isDigit) },
                    label = { Text("Width (px)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_screen_w_input"),
                )
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it.filter(Char::isDigit) },
                    label = { Text("Height (px)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_screen_h_input"),
                )
                OutlinedTextField(
                    value = dprText,
                    onValueChange = { dprText = it },
                    label = { Text("DPR") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_dpr_input"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = coresText,
                    onValueChange = { coresText = it.filter(Char::isDigit) },
                    label = { Text("CPU Cores") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = ramText,
                    onValueChange = { ramText = it.filter(Char::isDigit) },
                    label = { Text("RAM (GB)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = touchText,
                    onValueChange = { touchText = it.filter(Char::isDigit) },
                    label = { Text("Touch Pts") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = platform,
                onValueChange = { platform = it },
                label = { Text("navigator.platform (e.g. Linux armv8l, iPhone, Win32)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = customUa,
                onValueChange = { customUa = it },
                label = { Text("Custom User-Agent (optional — auto-built if blank)") },
                minLines = 2,
                maxLines = 3,
                textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_ua_input"),
            )
            Button(
                onClick = {
                    onApplyCustom(
                        deviceName.ifBlank { "Pixel 9" },
                        customUa,
                        platform.ifBlank { "Linux armv8l" },
                        widthText.toIntOrNull()?.coerceIn(240, 4096) ?: 412,
                        heightText.toIntOrNull()?.coerceIn(320, 4096) ?: 915,
                        dprText.toFloatOrNull()?.coerceIn(1.0f, 4.0f) ?: 3.0f,
                        coresText.toIntOrNull()?.coerceIn(1, 32) ?: 8,
                        ramText.toIntOrNull()?.coerceIn(1, 64) ?: 8,
                        touchText.toIntOrNull()?.coerceIn(0, 10) ?: 5,
                    )
                },
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_manual_device_button"),
            ) {
                Text("Apply Manual Phone & Screen Config")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeAndLocaleSectionCard(
    settings: BrowserSettings,
    onToggleTz: (Boolean) -> Unit,
    onUpdateTimeLocale: (tz: String, loc: String) -> Unit,
) {
    val c = settings.spoofConfig
    var tzExpanded by remember { mutableStateOf(false) }
    var locExpanded by remember { mutableStateOf(false) }
    var customTzText by remember(c.timezoneId) { mutableStateOf(c.timezoneId) }
    var customLocText by remember(c.localeTag) { mutableStateOf(c.localeTag) }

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
                text = "TIMEZONE, CLOCK & LOCALE",
                style = MaterialTheme.typography.labelLarge,
                color = TerminalEmerald,
            )
            SpoofSwitchRow(
                title = "Lock System Clock & Date to Spoofed Zone",
                subtitle = "Overrides Date.toString(), toLocaleString(), getTimezoneOffset() & Intl.DateTimeFormat to hide real OS timezone",
                checked = c.spoofTimezoneUtc,
                onCheckedChange = onToggleTz,
                tag = "switch_tz_spoof",
            )

            ExposedDropdownMenuBox(
                expanded = tzExpanded,
                onExpandedChange = { tzExpanded = !tzExpanded },
            ) {
                val curPreset = SpoofTimezonePreset.entries.firstOrNull {
                    it.zoneId.equals(customTzText, ignoreCase = true)
                }
                OutlinedTextField(
                    value = curPreset?.label ?: customTzText,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Timezone Preset") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tzExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("timezone_dropdown"),
                )
                ExposedDropdownMenu(
                    expanded = tzExpanded,
                    onDismissRequest = { tzExpanded = false },
                ) {
                    SpoofTimezonePreset.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = { Text("${preset.label} (${preset.gmtBadge})") },
                            onClick = {
                                customTzText = preset.zoneId
                                tzExpanded = false
                                onUpdateTimeLocale(preset.zoneId, customLocText)
                            },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = customTzText,
                onValueChange = { customTzText = it },
                label = { Text("Custom IANA Timezone (e.g. UTC, Europe/Berlin)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                modifier = Modifier.fillMaxWidth(),
            )

            ExposedDropdownMenuBox(
                expanded = locExpanded,
                onExpandedChange = { locExpanded = !locExpanded },
            ) {
                val curLoc = SpoofLocalePreset.entries.firstOrNull {
                    it.tag.equals(customLocText, ignoreCase = true)
                }
                OutlinedTextField(
                    value = curLoc?.let { "${it.label} (${it.tag})" } ?: customLocText,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Browser Language / Locale") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = locExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("locale_dropdown"),
                )
                ExposedDropdownMenu(
                    expanded = locExpanded,
                    onDismissRequest = { locExpanded = false },
                ) {
                    SpoofLocalePreset.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = { Text("${preset.label} (${preset.tag})") },
                            onClick = {
                                customLocText = preset.tag
                                locExpanded = false
                                onUpdateTimeLocale(customTzText, preset.tag)
                            },
                        )
                    }
                }
            }

            Button(
                onClick = { onUpdateTimeLocale(customTzText, customLocText) },
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_time_locale_button"),
            ) {
                Text("Apply Timezone & Locale")
            }
        }
    }
}

@Composable
private fun GpuAndFingerprintCard(
    settings: BrowserSettings,
    onToggleWebGl: (Boolean) -> Unit,
    onToggleCanvas: (Boolean) -> Unit,
    onApplyGpu: (vendor: String, renderer: String) -> Unit,
) {
    val c = settings.spoofConfig
    var vendorText by remember(c.customWebGlVendor) { mutableStateOf(c.customWebGlVendor) }
    var rendererText by remember(c.customWebGlRenderer) { mutableStateOf(c.customWebGlRenderer) }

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
                text = "GPU & HARDWARE HASH SPOOFING",
                style = MaterialTheme.typography.labelLarge,
                color = DeepCyan,
            )
            SpoofSwitchRow(
                title = "Spoof Canvas & AudioContext Hash",
                subtitle = "Injects per-session micro-noise into Canvas 2D & AudioBuffer output",
                checked = c.spoofCanvasAndAudio,
                onCheckedChange = onToggleCanvas,
                tag = "switch_canvas_audio",
            )
            SpoofSwitchRow(
                title = "Spoof WebGL GPU Vendor & Renderer",
                subtitle = "Masks real phone Adreno/Mali GPU behind selected desktop or mobile GPU",
                checked = c.spoofWebGl,
                onCheckedChange = onToggleWebGl,
                tag = "switch_webgl_spoof",
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val presets = listOf(
                    "Mesa llvmpipe" to ("Mesa" to "ANGLE (Mesa, llvmpipe, OpenGL 4.5)"),
                    "Apple GPU" to ("Apple Inc." to "Apple GPU"),
                    "Adreno 750" to ("Qualcomm" to "Adreno (TM) 750"),
                    "Reset Default" to ("" to ""),
                )
                items(presets) { (title, pair) ->
                    OutlinedButton(
                        onClick = {
                            vendorText = pair.first
                            rendererText = pair.second
                            onApplyGpu(pair.first, pair.second)
                        },
                        shape = RoundedCornerShape(4.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(title, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            OutlinedTextField(
                value = vendorText,
                onValueChange = { vendorText = it },
                label = { Text("Custom WebGL Vendor (blank = profile default)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = rendererText,
                onValueChange = { rendererText = it },
                label = { Text("Custom WebGL Renderer (blank = profile default)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onApplyGpu(vendorText, rendererText) },
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_gpu_button"),
            ) {
                Text("Save WebGL Override")
            }
        }
    }
}

@Composable
private fun SpoofSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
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
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}
