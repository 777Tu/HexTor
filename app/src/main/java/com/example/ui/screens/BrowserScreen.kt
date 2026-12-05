package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.preferences.BrowserSettings
import com.example.privacy.WebSpoofingEngine
import com.example.privacy.WebViewHardening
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
    onOpenFootprint: () -> Unit,
    onOpenSpoofing: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiModels: () -> Unit,
) {
    val activeTab = uiState.activeTab
    val focusManager = LocalFocusManager.current
    @Suppress("DEPRECATION")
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
                    onOpenFootprint = onOpenFootprint,
                    onOpenSpoofing = onOpenSpoofing,
                    onOpenSettings = onOpenSettings,
                    onOpenAiModels = onOpenAiModels,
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
                tabCount = uiState.tabs.size,
                spoofEnabled = settings.spoofConfig.enabled,
                onBack = { viewModel.goBack() },
                onForward = { viewModel.goForward() },
                onHome = { viewModel.goHomeInActiveTab() },
                onBurn = { viewModel.burnIdentityAndRotateCircuit() },
                onTabs = onOpenTabs,
                onFootprint = onOpenFootprint,
                onSettings = onOpenSettings,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TabPaneBody(
                tab = activeTab,
                uiState = uiState,
                settings = settings,
                bookmarks = bookmarks,
                viewModel = viewModel,
                onOpenCircuit = onOpenCircuit,
                onOpenVault = onOpenVault,
                onOpenFootprint = onOpenFootprint,
                onOpenSpoofing = onOpenSpoofing,
            )

            if (activeTab.url.isNotBlank() &&
                !activeTab.waitingForTor &&
                settings.aiConfig.floatingAiButtonEnabled
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.65f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 14.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { viewModel.openAiSiteIntel() }
                        .testTag("floating_ai_intel_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = "Analyze site with AI",
                            tint = TerminalEmerald,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "AI Intel",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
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

    if (uiState.aiSiteIntelVisible) {
        AiSiteIntelDialog(
            uiState = uiState,
            settings = settings,
            onSelectModel = viewModel::selectActiveAiModel,
            onOpenModelManager = onOpenAiModels,
            onReanalyze = viewModel::reanalyzeActiveSite,
            onAnalyzeLoadedNow = viewModel::analyzeLoadedSiteWithActiveModel,
            onChatInputChange = viewModel::onAiSiteChatInputChange,
            onSendChat = viewModel::sendAiSiteChatMessage,
            onCopyMessage = { viewModel.showBanner("Copied AI analysis") },
            onDismiss = viewModel::closeAiSiteIntel,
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
    onOpenFootprint: () -> Unit,
    onOpenSpoofing: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiModels: () -> Unit,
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
                onDismiss = { onMenuExpandedChange(false) },
                onNewTab = {
                    onMenuExpandedChange(false)
                    viewModel.addNewBlankTab()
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
                onOpenFootprint = {
                    onMenuExpandedChange(false)
                    onOpenFootprint()
                },
                onOpenSpoofing = {
                    onMenuExpandedChange(false)
                    onOpenSpoofing()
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
                onOpenAiSiteIntel = {
                    onMenuExpandedChange(false)
                    viewModel.openAiSiteIntel()
                },
                onOpenAiModels = {
                    onMenuExpandedChange(false)
                    onOpenAiModels()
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
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onZoomDelta: (Int) -> Unit,
    onZoomReset: () -> Unit,
    onOpenTranslate: () -> Unit,
    onRestoreOriginal: () -> Unit,
    onToggleInspector: () -> Unit,
    onOpenFind: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenFootprint: () -> Unit,
    onOpenSpoofing: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenCircuit: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiSiteIntel: () -> Unit,
    onOpenAiModels: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(min = 256.dp)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp)),
    ) {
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
        if (activeTab.url.isNotBlank()) {
            DropdownMenuItem(
                text = { Text("AI Site Intel & Chat", color = TerminalEmerald) },
                leadingIcon = { Icon(Icons.Filled.Psychology, contentDescription = null, tint = TerminalEmerald, modifier = Modifier.size(18.dp)) },
                onClick = onOpenAiSiteIntel,
                modifier = Modifier.testTag("menu_ai_site_intel"),
            )
        }
        DropdownMenuItem(
            text = { Text("AI Models & Keys") },
            leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = DeepCyan, modifier = Modifier.size(18.dp)) },
            onClick = onOpenAiModels,
            modifier = Modifier.testTag("menu_ai_models"),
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
            text = { Text("Web Inspector (Chrome DevTools)") },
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
                    text = "Website Footprint & Leaks",
                    color = if (settings.spoofConfig.enabled) TerminalEmerald else BurnCrimson,
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Filled.Shield,
                    contentDescription = null,
                    tint = if (settings.spoofConfig.enabled) TerminalEmerald else BurnCrimson,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = onOpenFootprint,
            modifier = Modifier.testTag("menu_footprint"),
        )
        DropdownMenuItem(
            text = { Text("Spoofing Studio") },
            leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null, tint = DeepCyan, modifier = Modifier.size(18.dp)) },
            onClick = onOpenSpoofing,
            modifier = Modifier.testTag("menu_spoofing"),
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
            text = { Text("Browser Settings") },
            leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onOpenSettings,
            modifier = Modifier.testTag("menu_settings"),
        )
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
    onOpenFootprint: () -> Unit,
    onOpenSpoofing: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    if (tab.url.isBlank()) {
        StartPageContent(
            uiState = uiState,
            settings = settings,
            bookmarks = bookmarks,
            onNavigate = { target ->
                focusManager.clearFocus()
                viewModel.navigateActiveTab(target)
            },
            onOpenCircuit = onOpenCircuit,
            onOpenVault = onOpenVault,
            onOpenFootprint = onOpenFootprint,
            onOpenSpoofing = onOpenSpoofing,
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
    onOpenCircuit: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenFootprint: () -> Unit,
    onOpenSpoofing: () -> Unit,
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
    val resolvedSpoof = remember(settings.spoofConfig, telemetry.epoch) {
        WebSpoofingEngine.resolveIdentity(settings.spoofConfig, telemetry.epoch)
    }
    val bookmarkRows = remember(bookmarks) { bookmarks.chunked(2) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
            // Crisp Browser Masthead (status + segmented controls, zero badge clipping)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = TerminalEmerald, fontWeight = FontWeight.Bold)) {
                                    append("HexTor")
                                }
                                withStyle(SpanStyle(color = Color(0xFF566376))) {
                                    append(" // ")
                                }
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)) {
                                    append("NO FILTER")
                                }
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "TZ ${resolvedSpoof.timezoneId} · ${resolvedSpoof.screenWidth}×${resolvedSpoof.screenHeight} · Strict Onion Proxy",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = torColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, torColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onOpenCircuit() }
                            .testTag("hero_tor_status_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(torColor),
                            )
                            Text(
                                text = torText,
                                style = MaterialTheme.typography.labelSmall,
                                color = torColor,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Segmented telemetry & quick-control bar
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TelemetryCell(
                            label = if (telemetry.isNativeCpp) "RELAY C++17" else "RELAY",
                            value = ":${telemetry.localPort}",
                            accent = DeepCyan,
                            onClick = onOpenCircuit,
                            modifier = Modifier.weight(0.95f),
                        )
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            color = MaterialTheme.colorScheme.outline,
                        )
                        TelemetryCell(
                            label = if (settings.spoofConfig.enabled) "MASK ACTIVE" else "MASK",
                            value = if (settings.spoofConfig.enabled) resolvedSpoof.deviceLabel else "OFF",
                            accent = if (settings.spoofConfig.enabled) TerminalEmerald else BurnCrimson,
                            onClick = onOpenSpoofing,
                            modifier = Modifier.weight(1.45f),
                        )
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            color = MaterialTheme.colorScheme.outline,
                        )
                        TelemetryCell(
                            label = "PRIVACY",
                            value = "AUDIT",
                            accent = if (settings.spoofConfig.enabled) TerminalEmerald else AmberAlert,
                            onClick = onOpenFootprint,
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Primary Home Command / Search Bar
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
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
                                text = "Search ${settings.searchEngine.label} or paste .onion",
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
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("start_go_button"),
                    ) {
                        Text("GO", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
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
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("open_vault_button"),
                ) {
                    Text("Vault & Temp Mail →", color = TerminalEmerald)
                }
            }

            if (bookmarks.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenVault() }
                        .testTag("empty_bookmarks_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bookmarks,
                            contentDescription = null,
                            tint = TerminalEmerald,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No bookmarks saved yet",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Only your saved bookmarks appear here. Open Vault or tap ★ on any site to pin shortcuts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    bookmarkRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { bookmark ->
                                BookmarkShortcutCard(
                                    bookmark = bookmark,
                                    onClick = { onNavigate(bookmark.url) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BookmarkShortcutCard(
    bookmark: BookmarkEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cleanHost = remember(bookmark.url) {
        bookmark.url.removePrefix("https://").removePrefix("http://").substringBefore("/")
    }
    Card(
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (bookmark.isOnion) TerminalEmerald.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag("bookmark_card_${bookmark.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
                Text(
                    text = if (bookmark.isOnion) ".ONION" else "WEB",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bookmark.isOnion) TerminalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = cleanHost,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
                    WebViewHardening.configure(existing, settings, epoch)
                    existing
                } else {
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        WebViewHardening.configure(this, settings, epoch)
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
                WebViewHardening.configure(webView, settings, epoch)
                viewModel.injectHardeningAndHooks(webView)
            },
        )
    }
}

@Composable
private fun BrowserBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    spoofEnabled: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onBurn: () -> Unit,
    onTabs: () -> Unit,
    onFootprint: () -> Unit,
    onSettings: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(52.dp)
                    .padding(horizontal = 2.dp),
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
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onTabs)
                    .testTag("nav_tabs_button"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(23.dp)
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
                onClick = onFootprint,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("nav_footprint_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "Website footprint and leak audit",
                    tint = if (spoofEnabled) TerminalEmerald else BurnCrimson,
                )
            }
            IconButton(
                onClick = onSettings,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("nav_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        }
    }
}
