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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.AiModelProfile
import com.example.ai.AiProviderFormat
import com.example.ai.BUILT_IN_AI_PRESETS
import com.example.data.preferences.BrowserSettings
import com.example.ui.BrowserViewModel
import com.example.ui.theme.BurnCrimson
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerminalEmerald
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiModelsScreen(
    settings: BrowserSettings,
    viewModel: BrowserViewModel,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val aiConfig = settings.aiConfig
    var editorTarget by remember { mutableStateOf<AiModelProfile?>(null) }
    var editorVisible by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Models & API Keys") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_models_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            editorTarget = null
                            editorVisible = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_models_add_action"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add AI model", tint = TerminalEmerald)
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
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Psychology, contentDescription = null, tint = DeepCyan)
                            Spacer(Modifier.width(8.dp))
                            Text("Assistant & Privacy Controls", style = MaterialTheme.typography.titleLarge)
                        }
                        AiToggleRow(
                            title = "Floating AI Button on Websites",
                            subtitle = "Show quick AI Intel pill on open pages (also available in ⋮ menu)",
                            checked = aiConfig.floatingAiButtonEnabled,
                            onCheckedChange = viewModel::setFloatingAiButtonEnabled,
                            tag = "switch_ai_floating_button",
                        )
                        AiToggleRow(
                            title = "Route AI Requests Through Tor",
                            subtitle = "Off (recommended): sends API calls over direct HTTPS so Gemini/OpenAI/Groq don't block Tor exits. Linked site pages still scrape over Tor.",
                            checked = aiConfig.routeAiThroughTor,
                            onCheckedChange = viewModel::setRouteAiThroughTor,
                            tag = "switch_ai_route_tor",
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "CONFIGURED MODELS (${aiConfig.models.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            editorTarget = null
                            editorVisible = true
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("ai_models_add_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Model")
                    }
                }
            }

            if (aiConfig.models.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.4f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = null,
                                tint = TerminalEmerald,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "Bring Your Own API Key",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Add one or more AI models (Gemini, OpenAI, Groq, OpenRouter, DeepSeek, Claude, or any custom endpoint). Keys are stored locally on your device only.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    editorTarget = null
                                    editorVisible = true
                                },
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("ai_empty_add_button"),
                            ) {
                                Text("Add First AI Model")
                            }
                        }
                    }
                }
            } else {
                items(aiConfig.models, key = { it.id }) { profile ->
                    val isActive = aiConfig.activeModel?.id == profile.id
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isActive) TerminalEmerald else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.selectActiveAiModel(profile.id) }
                            .testTag("ai_model_card_${profile.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isActive,
                                onClick = { viewModel.selectActiveAiModel(profile.id) },
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = profile.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isActive) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = TerminalEmerald.copy(alpha = 0.16f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    Icons.Filled.CheckCircle,
                                                    contentDescription = null,
                                                    tint = TerminalEmerald,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "ACTIVE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TerminalEmerald,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "${profile.provider.name} · ${profile.modelId}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = DeepCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Key: ${maskApiKey(profile.apiKey)} · ${profile.baseUrl}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    editorTarget = profile
                                    editorVisible = true
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_edit_button_${profile.id}"),
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit model")
                            }
                            IconButton(
                                onClick = { viewModel.deleteAiModelProfile(profile.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_delete_button_${profile.id}"),
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete model", tint = BurnCrimson)
                            }
                        }
                    }
                }
            }
        }
    }

    if (editorVisible) {
        AiModelEditorDialog(
            existing = editorTarget,
            onDismiss = { editorVisible = false },
            onSave = { saved ->
                viewModel.saveAiModelProfile(saved)
                editorVisible = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiModelEditorDialog(
    existing: AiModelProfile?,
    onDismiss: () -> Unit,
    onSave: (AiModelProfile) -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "Gemini 2.5 Flash") }
    var provider by remember(existing) { mutableStateOf(existing?.provider ?: AiProviderFormat.GEMINI) }
    var baseUrl by remember(existing) { mutableStateOf(existing?.baseUrl ?: AiProviderFormat.GEMINI.defaultBaseUrl) }
    var modelId by remember(existing) { mutableStateOf(existing?.modelId ?: AiProviderFormat.GEMINI.defaultModelId) }
    var apiKey by remember(existing) { mutableStateOf(existing?.apiKey ?: "") }
    var showKey by remember { mutableStateOf(false) }
    var providerDropdownOpen by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 560.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (existing == null) "Add AI Model" else "Edit AI Model",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )

                Text(
                    text = "QUICK PRESETS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(BUILT_IN_AI_PRESETS, key = { it.title }) { preset ->
                        val isMatch = title == preset.title && modelId == preset.modelId
                        FilterChip(
                            selected = isMatch,
                            onClick = {
                                title = preset.title
                                provider = preset.provider
                                baseUrl = preset.baseUrl
                                modelId = preset.modelId
                            },
                            label = { Text(preset.title, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TerminalEmerald.copy(alpha = 0.16f),
                                selectedLabelColor = TerminalEmerald,
                            ),
                            modifier = Modifier.testTag("ai_preset_${preset.title}"),
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Display Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_editor_title_input"),
                )

                ExposedDropdownMenuBox(
                    expanded = providerDropdownOpen,
                    onExpandedChange = { providerDropdownOpen = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = provider.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("API Format") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerDropdownOpen)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("ai_editor_provider_dropdown"),
                    )
                    ExposedDropdownMenu(
                        expanded = providerDropdownOpen,
                        onDismissRequest = { providerDropdownOpen = false },
                    ) {
                        AiProviderFormat.entries.forEach { fmt ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(fmt.label, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            fmt.helpText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                onClick = {
                                    provider = fmt
                                    baseUrl = fmt.defaultBaseUrl
                                    modelId = fmt.defaultModelId
                                    providerDropdownOpen = false
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_editor_model_id_input"),
                )

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("API Base / Endpoint URL") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_editor_base_url_input"),
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key (stored locally on device)") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showKey) "Hide key" else "Show key",
                            )
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_editor_api_key_input"),
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("ai_editor_cancel_button"),
                    ) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = title.isNotBlank() &&
                            modelId.isNotBlank() &&
                            baseUrl.isNotBlank() &&
                            apiKey.isNotBlank(),
                        onClick = {
                            onSave(
                                AiModelProfile(
                                    id = existing?.id ?: UUID.randomUUID().toString(),
                                    title = title.trim(),
                                    provider = provider,
                                    baseUrl = baseUrl.trim(),
                                    modelId = modelId.trim(),
                                    apiKey = apiKey.trim(),
                                ),
                            )
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("ai_editor_save_button"),
                    ) {
                        Text("Save Model")
                    }
                }
            }
        }
    }
}

@Composable
private fun AiToggleRow(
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
                style = MaterialTheme.typography.bodySmall,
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

private fun maskApiKey(key: String): String {
    val t = key.trim()
    return if (t.length <= 8) "••••" else "${t.take(4)}••••${t.takeLast(4)}"
}
