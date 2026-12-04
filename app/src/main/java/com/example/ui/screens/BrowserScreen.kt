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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.preferences.BrowserSettings
import com.example.privacy.WebSpoofingEngine
import com.example.tor.EmbeddedTorLifecycle
import com.example.ui.BrowserTab
import com.example.ui.BrowserUiState
import com.example.ui.BrowserViewModel
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.BurnCrimson
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerminalEmerald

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
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    var menuExpanded by remember { mutableStateOf(false) }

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

    BackHandler(enabled = activeTab.url.isNotBlank() || uiState.findInPageVisible) {
        if (uiState.findInPageVisible) {
            viewModel.toggleFindInPage(false)
        } else {
            viewModel.goBack()
        }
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
                    .statusBarsPadding(),
            ) {
                OmniboxBar(
                    urlText = uiState.addressBarText,
                    activeTab = activeTab,
                    uiState = uiState,
                    settings = settings,
                    isBookmarked = isBookmarked,
                    menuExpanded = menuExpanded,
                    onMenuExpandedChange = { menuExpanded = it },
                    onUrlTextChange = viewModel::onAddressBarChanged,
                    onSubmit = {
                        focusManager.clearFocus()
                        viewModel.navigateActiveTab(uiState.addressBarText)
                    },
                    onClear = { viewModel.onAddressBarChanged("") },
                    onReloadOrStop = viewModel::reloadOrStop,
                    onToggleBookmark = viewModel::toggleBookmarkForActiveTab,
                    onCopyUrl = {
                        if (activeTab.url.isNotBlank()) {
                            clipboard.setText(AnnotatedString(activeTab.url))
                            viewModel.showBanner("Copied URL")
                        }
                    },
                    onOpenVault = onOpenVault,
                    onOpenCircuit = onOpenCircuit,
                    onOpenSettings = onOpenSettings,
                    viewModel = viewModel,
                )

                AnimatedVisibility(visible = activeTab.isLoading) {
                    LinearProgressIndicator(
                        progress = { (activeTab.progress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = if (activeTab.url.contains(".onion", ignoreCase = true)) {
                            TerminalEmerald
                        } else {
                            DeepCyan
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }

                AnimatedVisibility(visible = uiState.findInPageVisible) {
                    FindInPageBar(
                        query = uiState.findQuery,
                        onQueryChange = viewModel::onFindQueryChange,
                        onPrev = { viewModel.findNextMatch(false) },
                        onNext = { viewModel.findNextMatch(true) },
                        onClose = { viewModel.toggleFindInPage(false) },
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        },
        bottomBar = {
            BrowserBottomBar(
                canGoBack = activeTab.canGoBack || activeTab.url.isNotBlank(),
                canGoForward = activeTab.canGoForward,
                splitActive = uiState.splitActive,
                tabCount = uiState.tabs.size,
                onBack = { viewModel.goBack() },
                onForward = { viewModel.goForward() },
                onHome = { viewModel.goHomeInActiveTab() },
                onSplitToggle = {
                    if (uiState.splitActive) {
                        viewModel.exitSplitViewKeepingActive()
                    } else {
                        viewModel.addNewBlankTab(joinSplit = true)
                    }
                },
                onBurn = { viewModel.burnIdentityAndRotateCircuit() },
                onTabs = onOpenTabs,
                onSettings = onOpenSettings,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (uiState.splitActive) {
                SplitViewWorkspace(
                    uiState = uiState,
                    settings = settings,
                    bookmarks = bookmarks,
                    viewModel = viewModel,
                    onOpenCircuit = onOpenCircuit,
                    onOpenVault = onOpenVault,
                    onOpenSettings = onOpenSettings,
                )
            } else {
                TabPaneBody(
                    tab = activeTab,
                    uiState = uiState,
                    settings = settings,
                    bookmarks = bookmarks,
                    viewModel = viewModel,
                    onOpenCircuit = onOpenCircuit,
                    onOpenVault = onOpenVault,
                    onOpenSettings = onOpenSettings,
                )
            }
        }
    }

    if (uiState.translateDialogVisible) {
        TranslateDialog(
            activeTab = activeTab,
            settings = settings,
            uiState = uiState,
            onSelectTargetLang = viewModel::setTranslateTargetLanguage,
            onTranslatePage = viewModel::translateActivePage,
            onRestoreOriginal = viewModel::restoreOriginalPageLanguage,
            onCustomInputChange = viewModel::onCustomTranslateInputChange,
            onTranslateCustom = viewModel::translateCustomText,
            onShowBanner = viewModel::showBanner,
            onDismiss = { viewModel.setTranslateDialogVisible(false) },
        )
    }

    uiState.sslPrompt?.let { prompt ->
        SslUnverifiedDialog(
            prompt = prompt,
            onProceed = { viewModel.resolveSslPrompt(true) },
            onCancel = { viewModel.resolveSslPrompt(false) },
        )
    }
}

@Composable
private fun OmniboxBar(
    urlText: String,
    activeTab: BrowserTab,
    uiState: BrowserUiState,
    settings: BrowserSettings,
    isBookmarked: Boolean,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onUrlTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenCircuit: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: BrowserViewModel,
) {
    val activeUrl = activeTab.url
    val isOnion = activeUrl.contains(".onion", ignoreCase = true) || urlText.contains(".onion", ignoreCase = true)
    val isHttps = activeUrl.startsWith("https://", ignoreCase = true)
    val isHttp = activeUrl.startsWith("http://", ignoreCase = true)
    val badgeColor = when {
        isOnion -> TerminalEmerald
        isHttps -> DeepCyan
        isHttp -> AmberAlert
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(44.dp),
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                width = 1.dp,
                color = if (isOnion) TerminalEmerald.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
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
                        .size(18.dp),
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
                        cursorBrush = SolidColor(TerminalEmerald),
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

                if (urlText.isNotEmpty() && activeUrl.isBlank()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("omnibox_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear URL",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (activeUrl.isNotBlank()) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("bookmark_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = stringResource(R.string.cd_bookmark),
                            tint = if (isBookmarked) TerminalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onReloadOrStop,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("reload_stop_button"),
                    ) {
                        Icon(
                            imageVector = if (activeTab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_reload),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(4.dp))

        Box {
            IconButton(
                onClick = { onMenuExpandedChange(true) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("omnibox_more_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.cd_menu),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            BrowserOverflowDropdown(
                expanded = menuExpanded,
                activeTab = activeTab,
                settings = settings,
                spoofEnabled = settings.spoofConfig.enabled,
                onDismiss = { onMenuExpandedChange(false) },
                onNewTab = {
                    onMenuExpandedChange(false)
                    viewModel.addNewBlankTab(joinSplit = false)
                },
                onJoinSplitPane = {
                    onMenuExpandedChange(false)
                    viewModel.addNewBlankTab(joinSplit = true)
                },
                onZoomDelta = { viewModel.adjustPageZoom(it) },
                onZoomReset = { viewModel.resetPageZoom() },
                onOpenTranslate = {
                    onMenuExpandedChange(false)
                    viewModel.setTranslateDialogVisible(true)
                },
                onRestoreOriginal = {
                    onMenuExpandedChange(false)
                    viewModel.restoreOriginalPageLanguage()
                },
                onToggleInspector = {
                    onMenuExpandedChange(false)
                    viewModel.toggleErudaInspector()
                },
                onOpenFind = {
                    onMenuExpandedChange(false)
                    viewModel.toggleFindInPage(true)
                },
                onCopyUrl = {
                    onMenuExpandedChange(false)
                    onCopyUrl()
                },
                onToggleSpoof = {
                    viewModel.setSpoofEnabled(!settings.spoofConfig.enabled)
                },
                onOpenVault = {
                    onMenuExpandedChange(false)
                    onOpenVault()
                },
                onOpenCircuit = {
                    onMenuExpandedChange(false)
                    onOpenCircuit()
                },
                onOpenSettings = {
                    onMenuExpandedChange(false)
                    onOpenSettings()
                },
            )
        }
    }
}

@Composable
private fun BrowserOverflowDropdown(
    expanded: Boolean,
    activeTab: BrowserTab,
    settings: BrowserSettings,
    spoofEnabled: Boolean,
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onJoinSplitPane: () -> Unit,
    onZoomDelta: (Int) -> Unit,
    onZoomReset: () -> Unit,
    onOpenTranslate: () -> Unit,
    onRestoreOriginal: () -> Unit,
    onToggleInspector: () -> Unit,
    onOpenFind: () -> Unit,
    onCopyUrl: () -> Unit,
    onToggleSpoof: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenCircuit: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(min = 248.dp)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp)),
    ) {
        // Inline Zoom Control Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "ZOOM",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onZoomDelta(-10) },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("menu_zoom_out_button"),
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "${settings.pageZoomPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = TerminalEmerald,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onZoomReset() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("menu_zoom_reset_button"),
                )
                IconButton(
                    onClick = { onZoomDelta(10) },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("menu_zoom_in_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        DropdownMenuItem(
            text = { Text("New Tab") },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onNewTab,
            modifier = Modifier.testTag("menu_new_tab"),
        )
        DropdownMenuItem(
            text = { Text("Join Split Pane") },
            leadingIcon = { Icon(Icons.Filled.Splitscreen, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onJoinSplitPane,
            modifier = Modifier.testTag("menu_join_split"),
        )
        DropdownMenuItem(
            text = { Text("Translate Page / Text") },
            leadingIcon = { Icon(Icons.Filled.Translate, contentDescription = null, tint = DeepCyan, modifier = Modifier.size(18.dp)) },
            onClick = onOpenTranslate,
            modifier = Modifier.testTag("menu_translate"),
        )
        if (activeTab.isTranslated) {
            DropdownMenuItem(
                text = { Text("Restore Original Language") },
                leadingIcon = { Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = onRestoreOriginal,
                modifier = Modifier.testTag("menu_restore_translate"),
            )
        }
        DropdownMenuItem(
            text = { Text("Web Inspector (Eruda)") },
            leadingIcon = { Icon(Icons.Filled.BugReport, contentDescription = null, tint = TerminalEmerald, modifier = Modifier.size(18.dp)) },
            onClick = onToggleInspector,
            modifier = Modifier.testTag("menu_inspector"),
        )
        DropdownMenuItem(
            text = { Text("Find in Page") },
            leadingIcon = { Icon(Icons.Filled.FindInPage, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onOpenFind,
            modifier = Modifier.testTag("menu_find_in_page"),
        )
        if (activeTab.url.isNotBlank()) {
            DropdownMenuItem(
                text = { Text("Copy Current URL") },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = onCopyUrl,
                modifier = Modifier.testTag("menu_copy_url"),
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        DropdownMenuItem(
            text = {
                Text(
                    text = if (spoofEnabled) "Spoof Shield: ON" else "Spoof Shield: OFF",
                    color = if (spoofEnabled) TerminalEmerald else BurnCrimson,
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Filled.Security,
                    contentDescription = null,
                    tint = if (spoofEnabled) TerminalEmerald else BurnCrimson,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = onToggleSpoof,
            modifier = Modifier.testTag("menu_toggle_spoof"),
        )
        DropdownMenuItem(
            text = { Text("Vault & Temp Mail") },
            leadingIcon = { Icon(Icons.Filled.Bookmarks, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onOpenVault,
            modifier = Modifier.testTag("menu_vault"),
        )
        DropdownMenuItem(
            text = { Text("Circuit & Relay Telemetry") },
            leadingIcon = { Icon(Icons.Filled.Hub, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onOpenCircuit,
            modifier = Modifier.testTag("menu_circuit"),
        )
        DropdownMenuItem(
            text = { Text("Settings & Spoofing") },
            leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onOpenSettings,
            modifier = Modifier.testTag("menu_settings"),
        )
    }
}

@Composable
private fun SplitViewWorkspace(
    uiState: BrowserUiState,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    viewModel: BrowserViewModel,
    onOpenCircuit: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val panes = uiState.splitTabIds.mapNotNull { id -> uiState.tabs.find { it.id == id } }
    if (panes.size < 2) {
        TabPaneBody(
            tab = uiState.activeTab,
            uiState = uiState,
            settings = settings,
            bookmarks = bookmarks,
            viewModel = viewModel,
            onOpenCircuit = onOpenCircuit,
            onOpenVault = onOpenVault,
            onOpenSettings = onOpenSettings,
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        if (isWide) {
            if (panes.size == 2) {
                Row(modifier = Modifier.fillMaxSize()) {
                    panes.forEach { pane ->
                        SplitPaneFrame(
                            pane = pane,
                            isFocused = pane.id == uiState.activeTab.id,
                            uiState = uiState,
                            settings = settings,
                            bookmarks = bookmarks,
                            viewModel = viewModel,
                            onFocus = { viewModel.focusTabById(pane.id) },
                            onClosePane = { viewModel.toggleTabInSplitView(pane.id) },
                            onOpenCircuit = onOpenCircuit,
                            onOpenVault = onOpenVault,
                            onOpenSettings = onOpenSettings,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                        )
                    }
                }
            } else {
                val topRow = panes.take(2)
                val bottomRow = panes.drop(2)
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        topRow.forEach { pane ->
                            SplitPaneFrame(
                                pane = pane,
                                isFocused = pane.id == uiState.activeTab.id,
                                uiState = uiState,
                                settings = settings,
                                bookmarks = bookmarks,
                                viewModel = viewModel,
                                onFocus = { viewModel.focusTabById(pane.id) },
                                onClosePane = { viewModel.toggleTabInSplitView(pane.id) },
                                onOpenCircuit = onOpenCircuit,
                                onOpenVault = onOpenVault,
                                onOpenSettings = onOpenSettings,
                                modifier = Modifier.weight(1f).fillMaxSize(),
                            )
                        }
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        bottomRow.forEach { pane ->
                            SplitPaneFrame(
                                pane = pane,
                                isFocused = pane.id == uiState.activeTab.id,
                                uiState = uiState,
                                settings = settings,
                                bookmarks = bookmarks,
                                viewModel = viewModel,
                                onFocus = { viewModel.focusTabById(pane.id) },
                                onClosePane = { viewModel.toggleTabInSplitView(pane.id) },
                                onOpenCircuit = onOpenCircuit,
                                onOpenVault = onOpenVault,
                                onOpenSettings = onOpenSettings,
                                modifier = Modifier.weight(1f).fillMaxSize(),
                            )
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                panes.forEach { pane ->
                    SplitPaneFrame(
                        pane = pane,
                        isFocused = pane.id == uiState.activeTab.id,
                        uiState = uiState,
                        settings = settings,
                        bookmarks = bookmarks,
                        viewModel = viewModel,
                        onFocus = { viewModel.focusTabById(pane.id) },
                        onClosePane = { viewModel.toggleTabInSplitView(pane.id) },
                        onOpenCircuit = onOpenCircuit,
                        onOpenVault = onOpenVault,
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitPaneFrame(
    pane: BrowserTab,
    isFocused: Boolean,
    uiState: BrowserUiState,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    viewModel: BrowserViewModel,
    onFocus: () -> Unit,
    onClosePane: () -> Unit,
    onOpenCircuit: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.border(
            width = if (isFocused) 1.5.dp else 1.dp,
            color = if (isFocused) TerminalEmerald else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(if (isFocused) TerminalEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface)
                .clickable { onFocus() }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = (if (isFocused) "● " else "○ ") + (pane.url.ifBlank { pane.title }),
                style = MaterialTheme.typography.labelSmall,
                color = if (isFocused) TerminalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onClosePane,
                modifier = Modifier
                    .size(26.dp)
                    .testTag("close_split_pane_${pane.id}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Remove pane from split view",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            TabPaneBody(
                tab = pane,
                uiState = uiState,
                settings = settings,
                bookmarks = bookmarks,
                viewModel = viewModel,
                onOpenCircuit = onOpenCircuit,
                onOpenVault = onOpenVault,
                onOpenSettings = onOpenSettings,
                onNavigatePane = { target ->
                    onFocus()
                    viewModel.navigateActiveTab(target)
                },
            )
        }
    }
}

@Composable
private fun TabPaneBody(
    tab: BrowserTab,
    uiState: BrowserUiState,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    viewModel: BrowserViewModel,
    onOpenCircuit: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigatePane: (String) -> Unit = viewModel::navigateActiveTab,
) {
    val focusManager = LocalFocusManager.current
    if (tab.url.isBlank()) {
        StartPageContent(
            uiState = uiState,
            settings = settings,
            bookmarks = bookmarks,
            onNavigate = { target ->
                focusManager.clearFocus()
                onNavigatePane(target)
            },
            onSplit = { viewModel.addNewBlankTab(joinSplit = true) },
            onTranslate = { viewModel.setTranslateDialogVisible(true) },
            onBurn = viewModel::burnIdentityAndRotateCircuit,
            onOpenCircuit = onOpenCircuit,
            onOpenVault = onOpenVault,
            onOpenSettings = onOpenSettings,
        )
    } else if (tab.waitingForTor) {
        TorBootstrapOverlay(
            targetUrl = tab.url,
            torState = uiState.torState,
            onRetryTor = viewModel::retryEmbeddedTor,
            onProceedDirect = viewModel::proceedDirectBypassingTorWait,
            onCancel = viewModel::goHomeInActiveTab,
        )
    } else {
        UnfilteredWebViewHost(
            tab = tab,
            settings = settings,
            epoch = uiState.telemetry.epoch,
            viewModel = viewModel,
        )
    }
}

@Composable
private fun StartPageContent(
    uiState: BrowserUiState,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    onNavigate: (String) -> Unit,
    onSplit: () -> Unit,
    onTranslate: () -> Unit,
    onBurn: () -> Unit,
    onOpenCircuit: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var quickQuery by remember { mutableStateOf("") }
    val telemetry = uiState.telemetry
    val torState = uiState.torState

    val torColor = when {
        uiState.torSocksReachable -> TerminalEmerald
        settings.useEmbeddedTor && torState.lifecycle == EmbeddedTorLifecycle.ERROR -> BurnCrimson
        settings.useEmbeddedTor -> AmberAlert
        else -> DeepCyan
    }
    val torText = when {
        settings.useEmbeddedTor && torState.isReady -> "TOR 0.4.9 :${torState.socksPort} LIVE"
        settings.useEmbeddedTor && torState.lifecycle == EmbeddedTorLifecycle.ERROR -> "TOR ERROR"
        settings.useEmbeddedTor -> "TOR BOOT ${torState.bootstrapPercent}%"
        uiState.torSocksReachable -> "SOCKS5 :${settings.socksPort}"
        else -> settings.routingMode.label.uppercase()
    }
    val spoofProfileShort = WebSpoofingEngine.resolveEffectiveProfile(
        settings.spoofConfig,
        telemetry.epoch,
    ).platform.uppercase()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 152.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Matte Terminal Identity Header
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(
                shape = RoundedCornerShape(6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "HEXTOR // ZERO-FILTER",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = torColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, torColor.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onOpenCircuit() }
                                .testTag("hero_tor_status_pill"),
                        ) {
                            Text(
                                text = torText,
                                style = MaterialTheme.typography.labelSmall,
                                color = torColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TerminalTag(
                            text = if (telemetry.isNativeCpp) "C++17 :${telemetry.localPort}" else "RELAY :${telemetry.localPort}",
                            color = DeepCyan,
                            onClick = onOpenCircuit,
                        )
                        TerminalTag(
                            text = if (settings.spoofConfig.enabled) "SPOOF: $spoofProfileShort" else "SPOOF: OFF",
                            color = if (settings.spoofConfig.enabled) TerminalEmerald else BurnCrimson,
                            onClick = onOpenSettings,
                        )
                    }

                    Text(
                        text = "Unfiltered .onion v3 & clearnet routing • Anti-fingerprint shield active",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Sharp Command / URL Bar
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = ">_",
                        style = MaterialTheme.typography.labelLarge,
                        color = TerminalEmerald,
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (quickQuery.isEmpty()) {
                            Text(
                                text = "Search via ${settings.searchEngine.label} or paste .onion",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                            cursorBrush = SolidColor(TerminalEmerald),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { onNavigate(quickQuery) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_search_input"),
                        )
                    }
                    Button(
                        onClick = { onNavigate(quickQuery) },
                        shape = RoundedCornerShape(5.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("start_go_button"),
                    ) {
                        Text("GO")
                    }
                }
            }
        }

        // Compact Utility Action Strip
        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    QuickActionButton(
                        icon = Icons.Filled.Splitscreen,
                        label = "Split",
                        tint = DeepCyan,
                        tag = "chip_split",
                        onClick = onSplit,
                    )
                }
                item {
                    QuickActionButton(
                        icon = Icons.Filled.AlternateEmail,
                        label = "Temp Mail",
                        tint = TerminalEmerald,
                        tag = "chip_tempmail",
                        onClick = onOpenVault,
                    )
                }
                item {
                    QuickActionButton(
                        icon = Icons.Filled.Translate,
                        label = "Translate",
                        tint = DeepCyan,
                        tag = "chip_translate",
                        onClick = onTranslate,
                    )
                }
                item {
                    QuickActionButton(
                        icon = Icons.Filled.Hub,
                        label = "Circuit",
                        tint = MaterialTheme.colorScheme.onSurface,
                        tag = "chip_circuit",
                        onClick = onOpenCircuit,
                    )
                }
                item {
                    QuickActionButton(
                        icon = Icons.Filled.LocalFireDepartment,
                        label = "Burn",
                        tint = BurnCrimson,
                        tag = "chip_burn",
                        onClick = onBurn,
                    )
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "VAULT SHORTCUTS",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onOpenVault,
                    modifier = Modifier.testTag("open_vault_button"),
                ) {
                    Text("Open Vault")
                }
            }
        }

        items(bookmarks, key = { it.id }) { bookmark ->
            Card(
                shape = RoundedCornerShape(6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (bookmark.isOnion) TerminalEmerald.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onNavigate(bookmark.url) }
                    .testTag("bookmark_card_${bookmark.id}"),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = if (bookmark.isOnion) Icons.Filled.Security else Icons.Filled.Public,
                            contentDescription = null,
                            tint = if (bookmark.isOnion) TerminalEmerald else DeepCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        if (bookmark.isOnion) {
                            Text(
                                text = ".ONION",
                                style = MaterialTheme.typography.labelSmall,
                                color = TerminalEmerald,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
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

@Composable
private fun TerminalTag(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun QuickActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun UnfilteredWebViewHost(
    tab: BrowserTab,
    settings: BrowserSettings,
    epoch: Long,
    viewModel: BrowserViewModel,
) {
    key(tab.id) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("browser_webview_${tab.id}"),
            factory = { ctx ->
                val existing = viewModel.getWebView(tab.id)
                if (existing != null) {
                    (existing.parent as? ViewGroup)?.removeView(existing)
                    configureWebViewSettings(existing, settings, epoch)
                    existing
                } else {
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        configureWebViewSettings(this, settings, epoch)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase().orEmpty()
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
                configureWebViewSettings(webView, settings, epoch)
                viewModel.injectHardeningAndHooks(webView)
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
private fun configureWebViewSettings(
    webView: WebView,
    settings: BrowserSettings,
    epoch: Long,
) {
    val ws = webView.settings
    ws.javaScriptEnabled = settings.javascriptEnabled
    ws.domStorageEnabled = true
    ws.databaseEnabled = !settings.ephemeralGhostMode
    ws.builtInZoomControls = true
    ws.displayZoomControls = false
    ws.textZoom = settings.pageZoomPercent
    ws.useWideViewPort = true
    ws.loadWithOverviewMode = true
    ws.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
    ws.allowFileAccess = false
    ws.allowContentAccess = false
    ws.setGeolocationEnabled(false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        ws.safeBrowsingEnabled = false
    }
    ws.userAgentString = WebSpoofingEngine.effectiveUserAgent(
        config = settings.spoofConfig,
        desktopUserAgentFallback = settings.desktopUserAgent,
        sessionEpoch = epoch,
    )
    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(webView, !settings.blockThirdPartyCookies)
}

@Composable
private fun BrowserBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    splitActive: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onSplitToggle: () -> Unit,
    onBurn: () -> Unit,
    onTabs: () -> Unit,
    onSettings: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(52.dp)
                .padding(horizontal = 4.dp),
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
                onClick = onSplitToggle,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("nav_split_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Splitscreen,
                    contentDescription = "Toggle split screen tabs",
                    tint = if (splitActive) TerminalEmerald else MaterialTheme.colorScheme.onSurface,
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
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onTabs)
                    .testTag("nav_tabs_button"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .border(1.5.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(4.dp)),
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
                onClick = onSettings,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("nav_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = "Privacy and Spoofing Settings",
                    tint = TerminalEmerald,
                )
            }
        }
    }
}
