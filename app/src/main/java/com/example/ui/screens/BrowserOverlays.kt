package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.preferences.BrowserSettings
import com.example.tor.EmbeddedTorLifecycle
import com.example.tor.EmbeddedTorState
import com.example.translate.TranslateLanguage
import com.example.ui.BrowserTab
import com.example.ui.BrowserUiState
import com.example.ui.SslWarningPrompt
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.BurnCrimson
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerminalEmerald

@Composable
fun FindInPageBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Find in page...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(TerminalEmerald),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onNext() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("find_in_page_input"),
                )
            }
            IconButton(
                onClick = onPrev,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("find_prev_button"),
            ) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous match")
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("find_next_button"),
            ) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next match")
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("find_close_button"),
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close find bar")
            }
        }
    }
}

@Composable
fun TranslateDialog(
    activeTab: BrowserTab,
    settings: BrowserSettings,
    uiState: BrowserUiState,
    onSelectTargetLang: (TranslateLanguage) -> Unit,
    onTranslatePage: (TranslateLanguage) -> Unit,
    onRestoreOriginal: () -> Unit,
    onCustomInputChange: (String) -> Unit,
    onTranslateCustom: (TranslateLanguage) -> Unit,
    onShowBanner: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val selectedLang = settings.translateTargetLang

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = null,
                            tint = DeepCyan,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("HexTor Translator", style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("translate_close_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close translator")
                    }
                }

                Text(
                    text = "TARGET LANGUAGE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(TranslateLanguage.entries, key = { it.code }) { lang ->
                        val selected = lang == selectedLang
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTargetLang(lang) },
                            label = {
                                Text(
                                    text = lang.label,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            shape = RoundedCornerShape(5.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TerminalEmerald.copy(alpha = 0.16f),
                                selectedLabelColor = TerminalEmerald,
                            ),
                            modifier = Modifier.testTag("lang_chip_${lang.code}"),
                        )
                    }
                }

                if (activeTab.url.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "ACTIVE PAGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = TerminalEmerald,
                            )
                            Text(
                                text = activeTab.title.ifBlank { activeTab.url },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onTranslatePage(selectedLang) },
                                    enabled = !uiState.isTranslatingPage,
                                    shape = RoundedCornerShape(5.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("translate_page_button"),
                                ) {
                                    if (uiState.isTranslatingPage) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Translating...")
                                    } else {
                                        Text("Translate to ${selectedLang.label}")
                                    }
                                }
                                if (activeTab.isTranslated) {
                                    OutlinedButton(
                                        onClick = onRestoreOriginal,
                                        shape = RoundedCornerShape(5.dp),
                                        modifier = Modifier.testTag("translate_restore_button"),
                                    ) {
                                        Icon(
                                            Icons.Filled.Restore,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Original")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text(
                    text = "TRANSLATE ANY TEXT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = uiState.customTranslateInput,
                    onValueChange = onCustomInputChange,
                    placeholder = { Text("Paste foreign text, message, or .onion notice...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translate_custom_input"),
                )

                Button(
                    onClick = { onTranslateCustom(selectedLang) },
                    enabled = !uiState.isTranslatingCustom && uiState.customTranslateInput.isNotBlank(),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translate_custom_button"),
                ) {
                    if (uiState.isTranslatingCustom) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Translating Text...")
                    } else {
                        Text("Translate Text -> ${selectedLang.label}")
                    }
                }

                uiState.customTranslateResult?.let { res ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (res.errorMessage != null) BurnCrimson.copy(alpha = 0.6f)
                            else TerminalEmerald.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (res.errorMessage != null) "ERROR"
                                    else "DETECTED: ${res.detectedSourceLang.uppercase()} -> ${selectedLang.code.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (res.errorMessage != null) BurnCrimson else TerminalEmerald,
                                )
                                if (res.translatedText.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(res.translatedText))
                                            onShowBanner("Copied translation")
                                        },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("translate_copy_result_button"),
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = "Copy translated text",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = res.errorMessage ?: res.translatedText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TorBootstrapOverlay(
    targetUrl: String,
    torState: EmbeddedTorState,
    onRetryTor: () -> Unit,
    onProceedDirect: () -> Unit,
    onCancel: () -> Unit,
) {
    val isOnion = targetUrl.contains(".onion", ignoreCase = true)
    val isError = torState.lifecycle == EmbeddedTorLifecycle.ERROR
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            shape = RoundedCornerShape(6.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                1.dp,
                if (isError) BurnCrimson.copy(alpha = 0.65f) else TerminalEmerald.copy(alpha = 0.5f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = if (isError) BurnCrimson else TerminalEmerald,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isOnion) "Connecting .onion Hidden Service" else "Bootstrapping HexTor Tor",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Text(
                    text = targetUrl,
                    style = MaterialTheme.typography.labelMedium,
                    color = DeepCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                LinearProgressIndicator(
                    progress = { (torState.bootstrapPercent / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = if (isError) BurnCrimson else TerminalEmerald,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text(
                    text = "${torState.bootstrapPercent}% • ${torState.statusLine}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isError) BurnCrimson else MaterialTheme.colorScheme.onSurface,
                )
                if (torState.lastNotice.isNotBlank()) {
                    Text(
                        text = torState.lastNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "Page loads automatically once the 3-hop Tor circuit is ready.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isError) {
                        Button(
                            onClick = onRetryTor,
                            shape = RoundedCornerShape(5.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tor_overlay_retry_button"),
                        ) {
                            Text("Retry Tor")
                        }
                    } else if (!isOnion) {
                        OutlinedButton(
                            onClick = onProceedDirect,
                            shape = RoundedCornerShape(5.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tor_overlay_direct_button"),
                        ) {
                            Text("Load Direct")
                        }
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tor_overlay_cancel_button"),
                    ) {
                        Text("Home")
                    }
                }
            }
        }
    }
}

@Composable
fun SslUnverifiedDialog(
    prompt: SslWarningPrompt,
    onProceed: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        shape = RoundedCornerShape(6.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Unverified / Self-Signed Certificate",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = "Host: ${prompt.host}\n${prompt.message}\n\n" +
                    "Hidden .onion services and private endpoints frequently use self-signed certificates. Proceed unfiltered?",
            )
        },
        confirmButton = {
            Button(
                onClick = onProceed,
                shape = RoundedCornerShape(5.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmberAlert),
                modifier = Modifier.testTag("ssl_proceed_button"),
            ) {
                Text("Proceed Anyway")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("ssl_cancel_button"),
            ) {
                Text("Go Back")
            }
        },
    )
}
