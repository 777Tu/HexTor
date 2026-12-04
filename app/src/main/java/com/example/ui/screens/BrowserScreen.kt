package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.RoutingMode
import com.example.ui.BrowserTab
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
fun BrowserScreen(
    uiState: BrowserUiState,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    viewModel: BrowserViewModel,
    onOpenTabs: () -> Unit,
    onOpenCircuit: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val activeTab = uiState.activeTab
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showToolsSheet by remember { mutableStateOf(false) }

    val isBookmarked = remember(activeTab.url, bookmarks) {
        activeTab.url.isNotBlank() && bookmarks.any { it.url == activeTab.url }
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    BackHandler(enabled = activeTab.url.isNotBlank()) {
        viewModel.goBack()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                OmniboxBar(
                    urlText = uiState.addressBarText,
                    activeUrl = activeTab.url,
                    isLoading = activeTab.isLoading,
                    isBookmarked = isBookmarked,
                    isGhost = activeTab.isGhostTab,
                    onUrlTextChange = viewModel::onAddressBarChanged,
                    onSubmit = {
                        focusManager.clearFocus()
                        viewModel.navigateActiveTab(uiState.addressBarText)
                    },
                    onClear = { viewModel.onAddressBarChanged("") },
                    onReloadOrStop = viewModel::reloadOrStop,
                    onToggleBookmark = viewModel::toggleBookmarkForActiveTab,
                )
                AnimatedVisibility(visible = activeTab.isLoading) {
                    LinearProgressIndicator(
                        progress = { (activeTab.progress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp)),
                        color = if (activeTab.url.contains(".onion", ignoreCase = true)) {
                            CyberEmeraldBright
                        } else {
                            OnionVioletBright
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
        },
        bottomBar = {
            BrowserBottomBar(
                canGoBack = activeTab.canGoBack || activeTab.url.isNotBlank(),
                canGoForward = activeTab.canGoForward,
                tabCount = uiState.tabs.size,
                onBack = { viewModel.goBack() },
                onForward = { viewModel.goForward() },
                onHome = { viewModel.goHomeInActiveTab() },
                onBurn = { viewModel.burnIdentityAndRotateCircuit() },
                onTabs = onOpenTabs,
                onTools = { showToolsSheet = true },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (activeTab.url.isBlank()) {
                StartPageContent(
                    uiState = uiState,
                    settings = settings,
                    bookmarks = bookmarks,
                    onNavigate = { target ->
                        focusManager.clearFocus()
                        viewModel.navigateActiveTab(target)
                    },
                    onBurn = viewModel::burnIdentityAndRotateCircuit,
                    onOpenCircuit = onOpenCircuit,
                    onOpenVault = onOpenVault,
                    onOpenSettings = onOpenSettings,
                )
            } else {
                UnfilteredWebViewHost(
                    tab = activeTab,
                    settings = settings,
                    viewModel = viewModel,
                )
            }
        }
    }

    if (showToolsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showToolsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            BrowserToolsSheet(
                activeTab = activeTab,
                uiState = uiState,
                settings = settings,
                onDismiss = { showToolsSheet = false },
                onInspectPage = {
                    showToolsSheet = false
                    viewModel.inspectActiveOrUrl(activeTab.url)
                    onOpenCircuit()
                },
                onOpenCircuit = {
                    showToolsSheet = false
                    onOpenCircuit()
                },
                onOpenVault = {
                    showToolsSheet = false
                    onOpenVault()
                },
                onOpenSettings = {
                    showToolsSheet = false
                    onOpenSettings()
                },
                onToggleDesktopUa = {
                    viewModel.setDesktopUserAgent(!settings.desktopUserAgent)
                    showToolsSheet = false
                },
                onBurn = {
                    viewModel.burnIdentityAndRotateCircuit()
                    showToolsSheet = false
                },
            )
        }
    }

    uiState.sslPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { viewModel.resolveSslPrompt(false) },
            title = { Text("Unverified / Self-Signed Certificate") },
            text = {
                Text(
                    "Host: ${prompt.host}\n${prompt.message}\n\n" +
                        "Hidden .onion services and private servers often use self-signed certificates. Proceed unfiltered?",
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.resolveSslPrompt(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberAlert),
                    modifier = Modifier.testTag("ssl_proceed_button"),
                ) {
                    Text("Proceed Anyway")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.resolveSslPrompt(false) },
                    modifier = Modifier.testTag("ssl_cancel_button"),
                ) {
                    Text("Go Back")
                }
            },
        )
    }
}

@Composable
private fun OmniboxBar(
    urlText: String,
    activeUrl: String,
    isLoading: Boolean,
    isBookmarked: Boolean,
    isGhost: Boolean,
    onUrlTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
    val isOnion = activeUrl.contains(".onion", ignoreCase = true) ||
        urlText.contains(".onion", ignoreCase = true)
    val isHttps = activeUrl.startsWith("https://", ignoreCase = true)
    val isHttp = activeUrl.startsWith("http://", ignoreCase = true)

    val badgeColor = when {
        isOnion -> CyberEmeraldBright
        isHttps -> OnionVioletBright
        isHttp -> AmberAlert
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (isOnion) CyberEmeraldBright.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = when {
                    isOnion -> Icons.Filled.Security
                    isHttps -> Icons.Filled.Lock
                    isHttp -> Icons.Filled.LockOpen
                    else -> Icons.Filled.Search
                },
                contentDescription = if (isOnion) "Onion route" else "Address security status",
                tint = badgeColor,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(20.dp),
            )

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (urlText.isEmpty()) {
                    Text(
                        text = stringResource(R.string.url_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = urlText,
                    onValueChange = onUrlTextChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(OnionVioletBright),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("omnibox_input"),
                )
            }

            if (isGhost && activeUrl.isBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = OnionVioletBright.copy(alpha = 0.16f),
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    Text(
                        text = "NO FILTER",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnionVioletBright,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }

            if (urlText.isNotEmpty() && activeUrl.isBlank()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("omnibox_clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear URL",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (activeUrl.isNotBlank()) {
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("bookmark_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = stringResource(R.string.cd_bookmark),
                        tint = if (isBookmarked) CyberEmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onReloadOrStop,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reload_stop_button"),
                ) {
                    Icon(
                        imageVector = if (isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.cd_reload),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun StartPageContent(
    uiState: BrowserUiState,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    onNavigate: (String) -> Unit,
    onBurn: () -> Unit,
    onOpenCircuit: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var quickQuery by remember { mutableStateOf("") }
    val telemetry = uiState.telemetry

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_onion_hero),
                        contentDescription = "DeepOnion layered network artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x6608090F),
                                        Color(0xE608090F),
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = CyberEmeraldBright.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, CyberEmeraldBright.copy(alpha = 0.5f)),
                            ) {
                                Text(
                                    text = if (telemetry.isNativeCpp) "C++17 NATIVE RELAY" else "UNFILTERED RELAY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberEmeraldBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (uiState.torSocksReachable) {
                                    CyberEmeraldBright.copy(alpha = 0.16f)
                                } else {
                                    OnionVioletBright.copy(alpha = 0.16f)
                                },
                            ) {
                                Text(
                                    text = if (uiState.torSocksReachable) {
                                        "TOR SOCKS5 :${settings.socksPort} LIVE"
                                    } else {
                                        settings.routingMode.label.uppercase()
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.torSocksReachable) CyberEmeraldBright else OnionVioletBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "DeepOnion",
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                            )
                            Text(
                                text = "Zero URL filtering • Direct IP & .onion v3 • Relay 127.0.0.1:${telemetry.localPort}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1),
                            )
                        }
                    }
                }
            }
        }

        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = null,
                        tint = OnionVioletBright,
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (quickQuery.isEmpty()) {
                            Text(
                                text = "Search via ${settings.searchEngine.label} or paste .onion",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = quickQuery,
                            onValueChange = { quickQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(CyberEmeraldBright),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { onNavigate(quickQuery) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_search_input"),
                        )
                    }
                    Button(
                        onClick = { onNavigate(quickQuery) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("start_go_button"),
                    ) {
                        Text("Go")
                    }
                }
            }
        }

        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = onOpenCircuit,
                    label = { Text("Circuit #${telemetry.circuitId.toString().takeLast(4)}") },
                    leadingIcon = {
                        Icon(Icons.Filled.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chip_circuit"),
                )
                AssistChip(
                    onClick = onOpenSettings,
                    label = {
                        Text(
                            if (settings.routingMode == RoutingMode.TOR_SOCKS5) "Tor Bridge" else "Direct Mode",
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chip_settings"),
                )
                AssistChip(
                    onClick = onBurn,
                    label = { Text("Burn") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = BurnCrimson,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    modifier = Modifier.testTag("chip_burn"),
                )
            }
        }

        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Quick Bookmarks",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TextButton(
                    onClick = onOpenVault,
                    modifier = Modifier.testTag("open_vault_button"),
                ) {
                    Text("Manage Vault")
                }
            }
        }

        items(bookmarks, key = { it.id }) { bookmark ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (bookmark.isOnion) CyberEmeraldBright.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { onNavigate(bookmark.url) }
                    .testTag("bookmark_card_${bookmark.id}"),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (bookmark.isOnion) CyberEmeraldBright.copy(alpha = 0.16f)
                                    else OnionVioletBright.copy(alpha = 0.16f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (bookmark.isOnion) Icons.Filled.Security else Icons.Filled.Public,
                                contentDescription = null,
                                tint = if (bookmark.isOnion) CyberEmeraldBright else OnionVioletBright,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (bookmark.isOnion) {
                            Text(
                                text = ".ONION",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberEmeraldBright,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = bookmark.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = bookmark.url.removePrefix("https://").removePrefix("http://"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun UnfilteredWebViewHost(
    tab: BrowserTab,
    settings: BrowserSettings,
    viewModel: BrowserViewModel,
) {
    androidx.compose.runtime.key(tab.id) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("browser_webview"),
            factory = { ctx ->
                val existing = viewModel.getWebView(tab.id)
                if (existing != null) {
                    (existing.parent as? ViewGroup)?.removeView(existing)
                    existing
                } else {
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        configureWebViewSettings(this, settings)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase().orEmpty()
                                // Zero URL/domain filtering: allow all http, https, about, data, blob directly in WebView.
                                if (scheme in setOf("http", "https", "about", "data", "blob")) {
                                    return false
                                }
                                return try {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    true
                                } catch (_: Exception) {
                                    true
                                }
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                if (!url.isNullOrBlank()) {
                                    viewModel.onWebPageStarted(tab.id, url)
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (view != null && !url.isNullOrBlank()) {
                                    viewModel.onWebPageFinished(
                                        tabId = tab.id,
                                        url = url,
                                        title = view.title,
                                        canBack = view.canGoBack(),
                                        canFwd = view.canGoForward(),
                                    )
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?,
                            ) {
                                if (handler != null) {
                                    val host = runCatching { Uri.parse(error?.url).host }.getOrNull().orEmpty()
                                    val desc = "SSL error code ${error?.primaryError ?: -1}"
                                    viewModel.onSslError(host, desc, handler)
                                }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                viewModel.onWebProgressChanged(tab.id, newProgress)
                            }
                        }
                        viewModel.registerWebView(tab.id, this)
                        if (tab.url.isNotBlank()) {
                            loadUrl(tab.url)
                        }
                    }
                }
            },
            update = { webView ->
                configureWebViewSettings(webView, settings)
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureWebViewSettings(webView: WebView, settings: BrowserSettings) {
    val ws = webView.settings
    ws.javaScriptEnabled = settings.javascriptEnabled
    ws.domStorageEnabled = true
    ws.databaseEnabled = !settings.ephemeralGhostMode
    ws.builtInZoomControls = true
    ws.displayZoomControls = false
    ws.useWideViewPort = true
    ws.loadWithOverviewMode = true
    ws.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
    ws.allowFileAccess = false
    ws.allowContentAccess = false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        // Unfiltered onion browser: disable Safe Browsing URL filtering
        ws.safeBrowsingEnabled = false
    }
    ws.userAgentString = if (settings.desktopUserAgent) {
        "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0"
    } else {
        "Mozilla/5.0 (Android 14; Mobile; rv:128.0) Gecko/128.0 Firefox/128.0"
    }
    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(webView, !settings.blockThirdPartyCookies)
}

@Composable
private fun BrowserBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onBurn: () -> Unit,
    onTabs: () -> Unit,
    onTools: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                enabled = canGoBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("nav_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = if (canGoBack) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                )
            }
            IconButton(
                onClick = onForward,
                enabled = canGoForward,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("nav_forward_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.cd_forward),
                    tint = if (canGoForward) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                )
            }
            IconButton(
                onClick = onHome,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("nav_home_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = stringResource(R.string.cd_home),
                )
            }
            IconButton(
                onClick = onBurn,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("nav_burn_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = stringResource(R.string.cd_burn),
                    tint = BurnCrimson,
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onTabs)
                    .testTag("nav_tabs_button"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tabCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            IconButton(
                onClick = onTools,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("nav_tools_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Hub,
                    contentDescription = stringResource(R.string.cd_menu),
                    tint = OnionVioletBright,
                )
            }
        }
    }
}

@Composable
private fun BrowserToolsSheet(
    activeTab: BrowserTab,
    uiState: BrowserUiState,
    settings: BrowserSettings,
    onDismiss: () -> Unit,
    onInspectPage: () -> Unit,
    onOpenCircuit: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleDesktopUa: () -> Unit,
    onBurn: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("DeepOnion Tools", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "${uiState.telemetry.engineName} • Port ${uiState.telemetry.localPort}",
            style = MaterialTheme.typography.labelMedium,
            color = CyberEmeraldBright,
        )
        Spacer(Modifier.height(4.dp))

        SheetActionRow(
            icon = Icons.Filled.Hub,
            title = "Circuit & C++ Relay Telemetry",
            subtitle = "Inspect 3-hop circuit, v3 .onion validator & raw source",
            onClick = onOpenCircuit,
            tag = "sheet_circuit_button",
        )
        if (activeTab.url.isNotBlank()) {
            SheetActionRow(
                icon = Icons.Filled.Security,
                title = "Inspect Active Page Headers & Source",
                subtitle = activeTab.url,
                onClick = onInspectPage,
                tag = "sheet_inspect_page_button",
            )
        }
        SheetActionRow(
            icon = Icons.Filled.Bookmarks,
            title = "Bookmarks & Local History Vault",
            subtitle = if (settings.ephemeralGhostMode) "Ghost Mode ON (no history saved)" else "Recording local history",
            onClick = onOpenVault,
            tag = "sheet_vault_button",
        )
        SheetActionRow(
            icon = Icons.Filled.Layers,
            title = if (settings.desktopUserAgent) "Switch to Mobile User-Agent" else "Switch to Desktop User-Agent",
            subtitle = "Current: ${if (settings.desktopUserAgent) "Desktop Firefox" else "Mobile Firefox"}",
            onClick = onToggleDesktopUa,
            tag = "sheet_ua_button",
        )
        SheetActionRow(
            icon = Icons.Filled.Settings,
            title = "Tor SOCKS5 & Privacy Settings",
            subtitle = "${settings.routingMode.label} (${settings.socksHost}:${settings.socksPort})",
            onClick = onOpenSettings,
            tag = "sheet_settings_button",
        )
        OutlinedButton(
            onClick = onBurn,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_burn_button"),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = BurnCrimson),
            border = BorderStroke(1.dp, BurnCrimson.copy(alpha = 0.5f)),
        ) {
            Icon(Icons.Filled.LocalFireDepartment, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Burn Identity, Cookies & Rotate Circuit")
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = DeepCyan)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
