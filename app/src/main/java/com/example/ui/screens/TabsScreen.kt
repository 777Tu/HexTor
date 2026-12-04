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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.BrowserTab
import com.example.ui.theme.BurnCrimson
import com.example.ui.theme.CyberEmeraldBright
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.OnionVioletBright

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabsScreen(
    tabs: List<BrowserTab>,
    activeTabIndex: Int,
    splitTabIds: List<String>,
    onSelectTab: (Int) -> Unit,
    onToggleSplitTab: (String) -> Unit,
    onCloseTab: (Int) -> Unit,
    onNewTab: (joinSplit: Boolean) -> Unit,
    onBurnAll: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tabs (${tabs.size}) // Split ${splitTabIds.size}") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("tabs_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to browser")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            onNewTab(true)
                            onBack()
                        },
                        modifier = Modifier.testTag("tabs_new_split_button"),
                    ) {
                        Icon(
                            Icons.Filled.Splitscreen,
                            contentDescription = "New split pane",
                            tint = DeepCyan,
                        )
                    }
                    IconButton(
                        onClick = onBurnAll,
                        modifier = Modifier.testTag("tabs_burn_button"),
                    ) {
                        Icon(
                            Icons.Filled.LocalFireDepartment,
                            contentDescription = "Burn identity",
                            tint = BurnCrimson,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    onNewTab(false)
                    onBack()
                },
                containerColor = CyberEmeraldBright,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("tabs_new_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Open new tab")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (splitTabIds.size >= 2) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, CyberEmeraldBright.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${splitTabIds.size} tabs joined in Split View",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberEmeraldBright,
                        )
                        Button(
                            onClick = onBack,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("open_split_view_button"),
                        ) {
                            Text("View Split")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(tabs, key = { _, t -> t.id }) { index, tab ->
                    val isSelected = index == activeTabIndex
                    val isOnion = tab.url.contains(".onion", ignoreCase = true)
                    val isSplit = splitTabIds.contains(tab.id)
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
                            else MaterialTheme.colorScheme.surface,
                        ),
                        border = BorderStroke(
                            width = if (isSelected || isSplit) 1.5.dp else 1.dp,
                            color = when {
                                isSplit -> DeepCyan
                                isSelected -> CyberEmeraldBright
                                isOnion -> CyberEmeraldBright.copy(alpha = 0.4f)
                                else -> MaterialTheme.colorScheme.outline
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                onSelectTab(index)
                                onBack()
                            }
                            .testTag("tab_card_$index"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = if (isOnion) CyberEmeraldBright else DeepCyan,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = tab.title.ifBlank { "Terminal Home" },
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (tab.isGhostTab) {
                                        Surface(
                                            color = OnionVioletBright.copy(alpha = 0.14f),
                                            shape = MaterialTheme.shapes.extraSmall,
                                        ) {
                                            Text(
                                                text = "GHOST",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnionVioletBright,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = tab.url.ifBlank { "hextor://terminal" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FilterChip(
                                selected = isSplit,
                                onClick = { onToggleSplitTab(tab.id) },
                                label = { Text(if (isSplit) "SPLIT" else "+JOIN") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = DeepCyan,
                                ),
                                modifier = Modifier.testTag("split_toggle_$index"),
                            )
                            IconButton(
                                onClick = { onCloseTab(index) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("close_tab_$index"),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Close tab")
                            }
                        }
                    }
                }
            }
        }
    }
}
