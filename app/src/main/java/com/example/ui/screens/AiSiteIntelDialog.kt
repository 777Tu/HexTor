package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.AiChatMessage
import com.example.data.preferences.BrowserSettings
import com.example.ui.BrowserUiState
import com.example.ui.theme.BurnCrimson
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerminalEmerald

private val quickPrompts = listOf(
    "Scam & phishing risk check?",
    "What is the site's plan?",
    "Summarize fetched sub-pages",
    "Any hidden red flags?",
)

@Composable
fun AiSiteIntelDialog(
    uiState: BrowserUiState,
    settings: BrowserSettings,
    onSelectModel: (String) -> Unit,
    onOpenModelManager: () -> Unit,
    onReanalyze: () -> Unit,
    onAnalyzeLoadedNow: () -> Unit,
    onChatInputChange: (String) -> Unit,
    onSendChat: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val aiConfig = settings.aiConfig
    val activeModel = aiConfig.activeModel
    var modelMenuOpen by remember { mutableStateOf(false) }
    var subLinksExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.aiSiteMessages.size) {
        if (uiState.aiSiteMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.aiSiteMessages.lastIndex)
        }
    }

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
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .widthIn(max = 620.dp)
                .heightIn(min = 420.dp, max = 760.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header with active model selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = null,
                            tint = TerminalEmerald,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "HexTor Site Intel",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (aiConfig.routeAiThroughTor) "AI via Tor relay" else "Site via Tor • AI via HTTPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Box {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (activeModel != null) DeepCyan.copy(alpha = 0.6f) else BurnCrimson.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { modelMenuOpen = true }
                                .testTag("ai_intel_model_switcher"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = activeModel?.title ?: "No Model",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (activeModel != null) DeepCyan else BurnCrimson,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 130.dp),
                                )
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = "Switch AI model",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = modelMenuOpen,
                            onDismissRequest = { modelMenuOpen = false },
                        ) {
                            aiConfig.models.forEach { m ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = m.title,
                                                fontWeight = if (m.id == activeModel?.id) FontWeight.Bold else FontWeight.Normal,
                                                color = if (m.id == activeModel?.id) TerminalEmerald else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = m.modelId,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSelectModel(m.id)
                                        modelMenuOpen = false
                                    },
                                )
                            }
                            if (aiConfig.models.isNotEmpty()) {
                                HorizontalDivider()
                            }
                            DropdownMenuItem(
                                text = { Text("Manage AI Models & Keys") },
                                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                onClick = {
                                    modelMenuOpen = false
                                    onDismiss()
                                    onOpenModelManager()
                                },
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_intel_close_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Site Intel")
                    }
                }

                // Target & sub-link context bar
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uiState.aiSiteContext?.snapshot?.url ?: uiState.activeTab.url,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = DeepCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = uiState.aiSiteContextNote ?: "Ready to extract site context",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TerminalEmerald,
                                )
                            }
                            IconButton(
                                onClick = onReanalyze,
                                enabled = !uiState.isFetchingSiteContext && !uiState.isAiChatResponding,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_intel_reanalyze_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Re-fetch site and analyze",
                                )
                            }
                            if (!uiState.aiSiteContext?.subLinks.isNullOrEmpty()) {
                                IconButton(
                                    onClick = { subLinksExpanded = !subLinksExpanded },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_intel_expand_sublinks_button"),
                                ) {
                                    Icon(
                                        imageVector = if (subLinksExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = "Toggle fetched sub-links list",
                                    )
                                }
                            }
                        }

                        if (uiState.isFetchingSiteContext) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = TerminalEmerald,
                            )
                        }

                        AnimatedVisibility(visible = subLinksExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                uiState.aiSiteContext?.subLinks?.forEach { sub ->
                                    val ok = sub.error == null
                                    Text(
                                        text = "${if (ok) "✓" else "✗"} ${sub.title.take(36)} — ${sub.url}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = if (ok) MaterialTheme.colorScheme.onSurfaceVariant else BurnCrimson,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Missing model banner or chat feed
                if (activeModel == null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Key, contentDescription = null, tint = TerminalEmerald)
                                Spacer(Modifier.width(8.dp))
                                Text("Add Your AI API Key", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "Configure a Gemini, OpenAI, Groq, OpenRouter, DeepSeek, or Claude key to analyze this site & chat about what it does.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenModelManager()
                                },
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("ai_intel_open_models_button"),
                            ) {
                                Text("Add AI Model")
                            }
                        }
                    }
                } else if (uiState.aiSiteMessages.isEmpty() && !uiState.isFetchingSiteContext && !uiState.isAiChatResponding) {
                    OutlinedButton(
                        onClick = onAnalyzeLoadedNow,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_intel_start_analysis_button"),
                    ) {
                        Text("Analyze Loaded Site with ${activeModel.title}")
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(uiState.aiSiteMessages) { msg ->
                        AiMessageBubble(
                            message = msg,
                            onCopy = { onCopyMessage(msg.text) },
                        )
                    }
                    if (uiState.isAiChatResponding) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = TerminalEmerald,
                                )
                                Text(
                                    text = "${activeModel?.title ?: "AI"} is analyzing page + sub-links...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (activeModel != null && uiState.aiSiteContext != null) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(quickPrompts) { prompt ->
                            AssistChip(
                                onClick = {
                                    onChatInputChange(prompt)
                                    onSendChat()
                                },
                                enabled = !uiState.isAiChatResponding && !uiState.isFetchingSiteContext,
                                label = { Text(prompt, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }

                // Composer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = uiState.aiSiteChatInput,
                        onValueChange = onChatInputChange,
                        placeholder = {
                            Text(
                                text = if (activeModel != null) "Ask about this site, links, risks..." else "Add a model key above first",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        enabled = activeModel != null && !uiState.isFetchingSiteContext,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSendChat() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_intel_chat_input"),
                    )
                    IconButton(
                        onClick = onSendChat,
                        enabled = activeModel != null &&
                            uiState.aiSiteChatInput.isNotBlank() &&
                            !uiState.isAiChatResponding &&
                            !uiState.isFetchingSiteContext,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_intel_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send question",
                            tint = TerminalEmerald,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    onCopy: () -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val isUser = message.role == "user"
    val borderColor = when {
        message.isError -> BurnCrimson.copy(alpha = 0.65f)
        isUser -> DeepCyan.copy(alpha = 0.45f)
        else -> TerminalEmerald.copy(alpha = 0.45f)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isUser) DeepCyan.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.86f else 1f),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when {
                            message.isError -> "ERROR"
                            isUser -> "YOU"
                            else -> "SITE INTEL"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            message.isError -> BurnCrimson
                            isUser -> DeepCyan
                            else -> TerminalEmerald
                        },
                    )
                    if (!isUser && message.text.isNotBlank()) {
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.text))
                                onCopy()
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy response",
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
