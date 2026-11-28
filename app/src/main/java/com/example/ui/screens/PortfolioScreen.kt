package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PortfolioHolding
import com.example.data.model.SearchStockResult
import com.example.data.model.StockQuote
import com.example.data.preferences.ThemePreference
import com.example.data.remote.NseUniverse
import com.example.ui.components.Formatters
import com.example.ui.components.HoldingEditorSheet
import com.example.ui.components.TerminalOverflowMenu
import com.example.ui.state.UiState
import com.example.ui.theme.LocalMarketColors
import com.example.ui.viewmodel.HoldingValuation
import com.example.ui.viewmodel.PortfolioSummary
import java.util.Locale

enum class PortfolioSort(val label: String) {
    VALUE("Market Value"),
    GAIN_PCT("Total P&L %"),
    DAY_PCT("Today %"),
    ALPHABETICAL("A–Z")
}

@Composable
fun PortfolioScreen(
    holdingsState: UiState<List<PortfolioHolding>>,
    summary: PortfolioSummary,
    liveQuotesMap: Map<String, StockQuote>,
    holdingSearchQuery: String,
    holdingSearchResults: List<SearchStockResult>,
    isSearchingHoldings: Boolean,
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    isDarkTheme: Boolean = true,
    showFnoActivities: Boolean = true,
    onSelectThemePreference: (ThemePreference) -> Unit = {},
    onToggleDarkLight: () -> Unit = {},
    onToggleFnoActivities: (Boolean) -> Unit = {},
    onSignOut: () -> Unit = {},
    onHoldingSearchQueryChanged: (String) -> Unit,
    onSelectStockSymbol: (String) -> Unit,
    onClearHoldingSearch: () -> Unit,
    onRefreshQuotes: () -> Unit,
    onSaveHolding: (symbol: String, displayName: String, sector: String, quantity: Double, avgBuyPrice: Double?) -> Unit,
    onDeleteHolding: (docId: String) -> Unit,
    onOpenStockChart: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    var sortBy by remember { mutableStateOf(PortfolioSort.VALUE) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingHolding by remember { mutableStateOf<PortfolioHolding?>(null) }

    val sortedHoldings = remember(summary.holdings, sortBy) {
        when (sortBy) {
            PortfolioSort.VALUE -> summary.holdings.sortedByDescending { it.marketValue }
            PortfolioSort.GAIN_PCT -> summary.holdings.sortedByDescending { it.profitLossPercent }
            PortfolioSort.DAY_PCT -> summary.holdings.sortedByDescending { it.dayChangePercent }
            PortfolioSort.ALPHABETICAL -> summary.holdings.sortedBy { NseUniverse.toShortSymbol(it.holding.symbol) }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (summary.holdingsCount < summary.maxHoldings) {
                FloatingActionButton(
                    onClick = {
                        editingHolding = null
                        onClearHoldingSearch()
                        showEditorSheet = true
                    },
                    containerColor = marketColors.bullish,
                    contentColor = marketColors.onBullish,
                    modifier = Modifier.testTag("add_portfolio_stock_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Stock to Portfolio")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (holdingsState) {
                is UiState.Loading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = marketColors.bullish)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Loading your portfolio valuation...", color = marketColors.mutedText)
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
                        Text(holdingsState.message, color = marketColors.bearish)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onRefreshQuotes, modifier = Modifier.height(48.dp)) {
                            Text("Retry")
                        }
                    }
                }

                is UiState.Success -> {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                            .testTag("portfolio_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "portfolio_hero") {
                            PortfolioValuationHero(
                                summary = summary,
                                themePreference = themePreference,
                                isDarkTheme = isDarkTheme,
                                showFnoActivities = showFnoActivities,
                                onSelectThemePreference = onSelectThemePreference,
                                onToggleDarkLight = onToggleDarkLight,
                                onToggleFnoActivities = onToggleFnoActivities,
                                onSignOut = onSignOut,
                                onRefresh = onRefreshQuotes
                            )
                        }

                        if (summary.holdings.isNotEmpty()) {
                            item(key = "allocation_bar") {
                                PortfolioAllocationStrip(holdings = summary.holdings)
                            }

                            item(key = "sort_row") {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(PortfolioSort.entries, key = { it.name }) { sortOption ->
                                        FilterChip(
                                            selected = sortBy == sortOption,
                                            onClick = { sortBy = sortOption },
                                            label = { Text(sortOption.label) },
                                            modifier = Modifier.testTag("portfolio_sort_${sortOption.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            items(sortedHoldings, key = { it.holding.symbol }) { item ->
                                PortfolioHoldingCard(
                                    valuation = item,
                                    onEdit = {
                                        editingHolding = item.holding
                                        showEditorSheet = true
                                    },
                                    onDelete = {
                                        val docId = item.holding.id.ifBlank {
                                            NseUniverse.sanitizeFirestoreDocId(item.holding.symbol)
                                        }
                                        onDeleteHolding(docId)
                                    },
                                    onOpenChart = { onOpenStockChart(item.holding.symbol) }
                                )
                            }
                        } else {
                            item(key = "portfolio_empty") {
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
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(marketColors.bullish.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PieChart,
                                                contentDescription = null,
                                                tint = marketColors.bullish,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                        Text(
                                            text = "Build Your NSE Portfolio",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Add up to ${summary.maxHoldings} held stocks and quantities to track real-time market value, allocation mix, today's move, and total P&L %.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = marketColors.mutedText
                                        )
                                        Button(
                                            onClick = {
                                                editingHolding = null
                                                onClearHoldingSearch()
                                                showEditorSheet = true
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("add_first_holding_button"),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Add Held Stock")
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(72.dp))
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        HoldingEditorSheet(
            editingHolding = editingHolding,
            currentHoldingsCount = summary.holdingsCount,
            searchQuery = holdingSearchQuery,
            searchResults = holdingSearchResults,
            isSearching = isSearchingHoldings,
            liveQuotesMap = liveQuotesMap,
            onSearchQueryChanged = onHoldingSearchQueryChanged,
            onSelectStockSymbol = onSelectStockSymbol,
            onSave = { symbol, name, sector, qty, avgPrice, keepOpen ->
                onSaveHolding(symbol, name, sector, qty, avgPrice)
                if (!keepOpen) {
                    showEditorSheet = false
                    editingHolding = null
                }
            },
            onDismiss = {
                showEditorSheet = false
                editingHolding = null
            }
        )
    }
}

@Composable
private fun PortfolioValuationHero(
    summary: PortfolioSummary,
    themePreference: ThemePreference,
    isDarkTheme: Boolean,
    showFnoActivities: Boolean,
    onSelectThemePreference: (ThemePreference) -> Unit,
    onToggleDarkLight: () -> Unit,
    onToggleFnoActivities: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onRefresh: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val hasInvested = summary.totalInvestedValue > 0.0
    val totalUp = summary.totalProfitLossAmount >= 0.0
    val dayUp = summary.todayProfitLossAmount >= 0.0
    val totalPnlColor = if (totalUp) marketColors.bullish else marketColors.bearish
    val dayPnlColor = if (dayUp) marketColors.bullish else marketColors.bearish
    val shape = RoundedCornerShape(22.dp)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, marketColors.bullish.copy(alpha = 0.42f), shape)
            .testTag("portfolio_hero_card")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            marketColors.bullish.copy(alpha = if (marketColors.isDark) 0.14f else 0.08f),
                            marketColors.cyan.copy(alpha = if (marketColors.isDark) 0.08f else 0.04f)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header Row: Title + Count Pill on left, Refresh & ⋮ Menu on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "PORTFOLIO VALUE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = marketColors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = marketColors.surfaceElevated,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${summary.holdingsCount}/${summary.maxHoldings}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = marketColors.cyan,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("portfolio_refresh_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh portfolio prices")
                    }
                    TerminalOverflowMenu(
                        themePreference = themePreference,
                        isDarkTheme = isDarkTheme,
                        showFnoActivities = showFnoActivities,
                        onSelectThemePreference = onSelectThemePreference,
                        onToggleDarkLight = onToggleDarkLight,
                        onToggleFnoActivities = onToggleFnoActivities,
                        onRefresh = onRefresh,
                        onSignOut = onSignOut
                    )
                }
            }

            // Hero Value Row: Full-width rupee amount + overall/day % pill cleanly aligned
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.formatInr(summary.totalMarketValue),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val badgeUp = if (hasInvested) totalUp else dayUp
                val badgeColor = if (badgeUp) marketColors.bullish else marketColors.bearish
                val badgeBg = if (badgeUp) marketColors.bullishContainer else marketColors.bearishContainer
                val badgeLabel = if (hasInvested) {
                    Formatters.formatSignedPercent(summary.totalProfitLossPercent)
                } else {
                    "Day ${Formatters.formatSignedPercent(summary.todayProfitLossPercent)}"
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Equal-Weight 3-Column Metrics Box aligned cleanly to content
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (marketColors.isDark) 0.72f else 0.90f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, marketColors.cardBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PortfolioHeroMetricCell(
                        label = "INVESTED",
                        amountText = if (hasInvested) Formatters.formatInr(summary.totalInvestedValue) else "—",
                        amountColor = MaterialTheme.colorScheme.onSurface,
                        subText = if (hasInvested) "Cost Basis" else "${summary.holdingsCount} Held",
                        subColor = marketColors.mutedText,
                        subBg = null,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        color = marketColors.cardBorder,
                        modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp)
                    )
                    PortfolioHeroMetricCell(
                        label = "TOTAL P&L",
                        amountText = if (hasInvested) Formatters.formatSignedCurrency(summary.totalProfitLossAmount) else "—",
                        amountColor = if (hasInvested) totalPnlColor else marketColors.mutedText,
                        subText = if (hasInvested) Formatters.formatSignedPercent(summary.totalProfitLossPercent) else "Add Avg",
                        subColor = if (hasInvested) totalPnlColor else marketColors.mutedText,
                        subBg = if (hasInvested) {
                            if (totalUp) marketColors.bullishContainer else marketColors.bearishContainer
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        color = marketColors.cardBorder,
                        modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp)
                    )
                    PortfolioHeroMetricCell(
                        label = "TODAY",
                        amountText = Formatters.formatSignedCurrency(summary.todayProfitLossAmount),
                        amountColor = dayPnlColor,
                        subText = Formatters.formatSignedPercent(summary.todayProfitLossPercent),
                        subColor = dayPnlColor,
                        subBg = if (dayUp) marketColors.bullishContainer else marketColors.bearishContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PortfolioHeroMetricCell(
    label: String,
    amountText: String,
    amountColor: Color,
    subText: String,
    subColor: Color,
    subBg: Color?,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = marketColors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = amountText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = amountColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subBg != null) {
            Surface(
                color = subBg,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = subColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        } else {
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PortfolioAllocationStrip(holdings: List<HoldingValuation>) {
    val marketColors = LocalMarketColors.current
    val palette = listOf(
        marketColors.bullish,
        marketColors.cyan,
        marketColors.violet,
        marketColors.amber,
        marketColors.indigo,
        marketColors.bearish
    )
    val positiveAllocations = holdings.filter { it.allocationPercent > 0.5 }.sortedByDescending { it.allocationPercent }
    if (positiveAllocations.isEmpty()) return

    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, marketColors.cardBorder, shape)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ALLOCATION MIX",
                    style = MaterialTheme.typography.labelSmall,
                    color = marketColors.mutedText,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${positiveAllocations.size} active positions",
                    style = MaterialTheme.typography.labelSmall,
                    color = marketColors.cyan
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
            ) {
                positiveAllocations.forEachIndexed { idx, item ->
                    val weight = item.allocationPercent.toFloat().coerceAtLeast(1f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .background(palette[idx % palette.size])
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                positiveAllocations.take(6).forEachIndexed { idx, item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(palette[idx % palette.size])
                        )
                        Text(
                            text = "${NseUniverse.toShortSymbol(item.holding.symbol)} ${"%.0f".format(Locale.ENGLISH, item.allocationPercent)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortfolioHoldingCard(
    valuation: HoldingValuation,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenChart: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val shortSym = NseUniverse.toShortSymbol(valuation.holding.symbol)
    val hasCost = valuation.investedValue > 0.0
    val pnlUp = valuation.profitLossAmount >= 0.0
    val dayUp = valuation.dayChangeAmount >= 0.0
    val pnlColor = if (pnlUp) marketColors.bullish else marketColors.bearish
    val dayColor = if (dayUp) marketColors.bullish else marketColors.bearish
    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, marketColors.cardBorder, shape)
            .clickable(onClick = onOpenChart)
            .testTag("portfolio_card_$shortSym"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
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
                                text = "${"%.1f".format(Locale.ENGLISH, valuation.allocationPercent)}% wt",
                                style = MaterialTheme.typography.labelSmall,
                                color = marketColors.cyan,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = valuation.holding.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = marketColors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = Formatters.formatInr(valuation.marketValue),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = if (hasCost) {
                            if (pnlUp) marketColors.bullishContainer else marketColors.bearishContainer
                        } else {
                            if (dayUp) marketColors.bullishContainer else marketColors.bearishContainer
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (hasCost) {
                                "${Formatters.formatSignedCurrency(valuation.profitLossAmount)} (${Formatters.formatSignedPercent(valuation.profitLossPercent)})"
                            } else {
                                "Day ${Formatters.formatSignedPercent(valuation.dayChangePercent)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (hasCost) pnlColor else dayColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = marketColors.cardBorder.copy(alpha = 0.65f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HoldingMicroMetric(
                        label = "QTY",
                        value = Formatters.formatQuantity(valuation.holding.quantity)
                    )
                    HoldingMicroMetric(
                        label = "AVG",
                        value = if (hasCost) Formatters.formatInr(valuation.holding.avgBuyPrice) else "—"
                    )
                    HoldingMicroMetric(
                        label = "LTP",
                        value = Formatters.formatInr(valuation.effectivePrice),
                        valueColor = dayColor
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("portfolio_edit_$shortSym")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit holding", tint = marketColors.cyan)
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("portfolio_delete_$shortSym")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete holding", tint = marketColors.bearish)
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldingMicroMetric(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalMarketColors.current.mutedText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1
        )
    }
}
