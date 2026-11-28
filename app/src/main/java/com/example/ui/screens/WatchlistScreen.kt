package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertConditionType
import com.example.data.model.StockQuote
import com.example.data.model.WatchlistItem
import com.example.data.remote.NseUniverse
import com.example.data.preferences.ThemePreference
import com.example.ui.components.AlertEditorSheet
import com.example.ui.components.Formatters
import com.example.ui.components.SparklineChart
import com.example.ui.components.TerminalOverflowMenu
import com.example.ui.state.UiState
import com.example.ui.theme.LocalMarketColors

@Composable
fun WatchlistScreen(
    watchlistState: UiState<List<WatchlistItem>>,
    liveQuotesMap: Map<String, StockQuote>,
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    isDarkTheme: Boolean = true,
    showFnoActivities: Boolean = true,
    onSelectThemePreference: (ThemePreference) -> Unit = {},
    onToggleDarkLight: () -> Unit = {},
    onToggleFnoActivities: (Boolean) -> Unit = {},
    onSignOut: () -> Unit = {},
    onRefreshQuotes: () -> Unit,
    onOpenStockChart: (String) -> Unit,
    onUpdateNotes: (docId: String, notes: String) -> Unit,
    onRemoveItem: (docId: String) -> Unit,
    onCreateAlert: (symbol: String, displayName: String, AlertConditionType, Double, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    var editingNotesItem by remember { mutableStateOf<WatchlistItem?>(null) }
    var alertTargetItem by remember { mutableStateOf<WatchlistItem?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (watchlistState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = marketColors.amber)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Syncing your cloud watchlist...", color = marketColors.mutedText)
                }
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(watchlistState.message, color = marketColors.bearish)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onRefreshQuotes, modifier = Modifier.height(48.dp)) {
                        Text("Refresh")
                    }
                }
            }

            is UiState.Success -> {
                val items = watchlistState.data
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                        .testTag("watchlist_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "watchlist_header") {
                        val headerShape = RoundedCornerShape(22.dp)
                        Surface(
                            shape = headerShape,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(headerShape)
                                .border(1.dp, marketColors.cyan.copy(alpha = 0.42f), headerShape)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                marketColors.cyan.copy(alpha = if (marketColors.isDark) 0.14f else 0.08f),
                                                marketColors.indigo.copy(alpha = if (marketColors.isDark) 0.10f else 0.05f)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(marketColors.cyan.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bookmark,
                                            contentDescription = null,
                                            tint = marketColors.cyan,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Watchlist",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${items.size} NSE stock(s) synced across devices",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = marketColors.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = onRefreshQuotes,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("watchlist_refresh_button")
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh watchlist quotes")
                                    }
                                    TerminalOverflowMenu(
                                        themePreference = themePreference,
                                        isDarkTheme = isDarkTheme,
                                        showFnoActivities = showFnoActivities,
                                        onSelectThemePreference = onSelectThemePreference,
                                        onToggleDarkLight = onToggleDarkLight,
                                        onToggleFnoActivities = onToggleFnoActivities,
                                        onRefresh = onRefreshQuotes,
                                        onSignOut = onSignOut
                                    )
                                }
                            }
                        }
                    }

                    if (items.isEmpty()) {
                        item(key = "empty_watchlist") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, marketColors.cardBorder, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Your Watchlist Is Empty",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Tap the bookmark icon on any NSE stock in the Market tab or Chart screen to track it here.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = marketColors.mutedText
                                    )
                                }
                            }
                        }
                    } else {
                        items(items, key = { it.id.ifBlank { it.symbol } }) { item ->
                            val quote = liveQuotesMap[item.symbol]
                            val isUp = (quote?.changePercent ?: 0.0) >= 0.0
                            val accent = if (isUp) marketColors.bullish else marketColors.bearish
                            val docId = item.id.ifBlank { NseUniverse.sanitizeFirestoreDocId(item.symbol) }
                            val shortSym = NseUniverse.toShortSymbol(item.symbol)

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(1.dp, marketColors.cardBorder, RoundedCornerShape(18.dp))
                                    .clickable { onOpenStockChart(item.symbol) }
                                    .testTag("watchlist_card_$shortSym"),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = shortSym,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Surface(
                                                    color = marketColors.surfaceElevated,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = item.sector,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = marketColors.cyan,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = item.displayName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = marketColors.mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (quote != null && quote.sparklineCloses.size >= 2) {
                                            SparklineChart(
                                                points = quote.sparklineCloses,
                                                lineColor = accent,
                                                modifier = Modifier
                                                    .width(56.dp)
                                                    .height(26.dp)
                                            )
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = quote?.let { Formatters.formatPrice(it.price, it.isIndex) } ?: "—",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            quote?.let {
                                                Text(
                                                    text = Formatters.formatSignedPercent(it.changePercent),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accent
                                                )
                                            }
                                        }
                                    }

                                    if (item.notes.isNotBlank()) {
                                        Surface(
                                            color = marketColors.surfaceElevated.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = item.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = marketColors.cardBorder.copy(alpha = 0.65f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tap card for chart",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = marketColors.mutedText
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { editingNotesItem = item },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("watchlist_edit_note_$shortSym")
                                        ) {
                                            Icon(
                                                Icons.Rounded.EditNote,
                                                contentDescription = "Edit watchlist note",
                                                tint = marketColors.cyan
                                            )
                                        }
                                        IconButton(
                                            onClick = { alertTargetItem = item },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("watchlist_alert_$shortSym")
                                        ) {
                                            Icon(
                                                Icons.Rounded.NotificationsActive,
                                                contentDescription = "Create stock alert",
                                                tint = marketColors.amber
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemoveItem(docId) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("watchlist_remove_$shortSym")
                                        ) {
                                            Icon(
                                                Icons.Rounded.BookmarkRemove,
                                                contentDescription = "Remove from watchlist",
                                                tint = marketColors.bearish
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
        }
    }

    editingNotesItem?.let { item ->
        var noteDraft by remember(item) { mutableStateOf(item.notes) }
        val docId = item.id.ifBlank { NseUniverse.sanitizeFirestoreDocId(item.symbol) }
        AlertDialog(
            onDismissRequest = { editingNotesItem = null },
            title = { Text("Note • ${NseUniverse.toShortSymbol(item.symbol)}") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it.take(500) },
                    label = { Text("Thesis / Entry Plan") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("watchlist_note_dialog_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateNotes(docId, noteDraft)
                        editingNotesItem = null
                    },
                    modifier = Modifier.testTag("watchlist_note_save_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingNotesItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    alertTargetItem?.let { item ->
        val quote = liveQuotesMap[item.symbol]
        AlertEditorSheet(
            symbol = item.symbol,
            displayName = item.displayName,
            currentPrice = quote?.price,
            onDismiss = { alertTargetItem = null },
            onSave = { cond, target, note ->
                onCreateAlert(item.symbol, item.displayName, cond, target, note)
                alertTargetItem = null
            }
        )
    }
}
