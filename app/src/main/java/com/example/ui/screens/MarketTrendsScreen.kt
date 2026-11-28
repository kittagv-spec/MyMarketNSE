package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiMarketPulse
import com.example.data.model.MarketTrendsSnapshot
import com.example.data.model.SearchStockResult
import com.example.data.model.SectorTrend
import com.example.data.model.StockQuote
import com.example.data.preferences.ThemePreference
import com.example.data.remote.NseUniverse
import com.example.ui.components.AiMarketPulseCard
import com.example.ui.components.Formatters
import com.example.ui.components.SparklineChart
import com.example.ui.components.TerminalOverflowMenu
import com.example.ui.state.UiState
import com.example.ui.theme.LocalMarketColors
import com.example.ui.viewmodel.MarketFilterTab
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

@Composable
fun MarketTrendsScreen(
    marketState: UiState<MarketTrendsSnapshot>,
    aiPulseState: UiState<AiMarketPulse>?,
    selectedTab: MarketFilterTab,
    selectedSector: String?,
    searchQuery: String,
    searchResults: List<SearchStockResult>,
    isSearching: Boolean,
    isRefreshing: Boolean,
    watchlistSymbols: Set<String>,
    userDisplayName: String,
    themePreference: ThemePreference,
    isDarkTheme: Boolean,
    showFnoActivities: Boolean,
    onSelectThemePreference: (ThemePreference) -> Unit,
    onToggleDarkLight: () -> Unit,
    onToggleFnoActivities: (Boolean) -> Unit,
    onOpenFnoTab: () -> Unit,
    onRefresh: () -> Unit,
    onSelectTab: (MarketFilterTab) -> Unit,
    onSelectSector: (String?) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onAnalyzePulse: () -> Unit,
    onToggleWatchlist: (StockQuote) -> Unit,
    onOpenStockChart: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (marketState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = marketColors.bullish)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Loading live NSE India indices & equities...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = marketColors.mutedText
                    )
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
                    Text(
                        text = marketState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = marketColors.bearish
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onRefresh,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("market_retry_button")
                    ) {
                        Text("Retry Market Feed")
                    }
                }
            }

            is UiState.Success -> {
                val snapshot = marketState.data
                val displayedStocks = remember(snapshot, selectedTab, selectedSector) {
                    val base = when (selectedTab) {
                        MarketFilterTab.ALL -> snapshot.allStocks
                        MarketFilterTab.GAINERS -> snapshot.topGainers
                        MarketFilterTab.LOSERS -> snapshot.topLosers
                        MarketFilterTab.ACTIVE -> snapshot.mostActive
                    }
                    if (selectedSector.isNullOrBlank()) base
                    else base.filter { it.sector.equals(selectedSector, ignoreCase = true) }
                }

                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                        .testTag("market_trends_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Colorful Hero Header with Three-Dots Settings Menu
                    item(key = "hero_header") {
                        MarketHeroHeader(
                            userDisplayName = userDisplayName,
                            isRefreshing = isRefreshing,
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

                    // Dalal Street Session & F&O Tab Switch Strip
                    item(key = "dalal_tape_strip") {
                        DalalSessionAndFnoStrip(
                            snapshot = snapshot,
                            showFnoActivities = showFnoActivities,
                            onToggleFnoActivities = onToggleFnoActivities,
                            onOpenFnoTab = onOpenFnoTab
                        )
                    }

                    // Search Bar
                    item(key = "search_bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChanged,
                                placeholder = { Text("Search any NSE stock (e.g., ZOMATO, BEL, SBIN)") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (isSearching) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = onClearSearch,
                                            modifier = Modifier.testTag("clear_market_search_button")
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("market_search_input")
                            )

                            if (searchQuery.isNotBlank() && searchResults.isNotEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, marketColors.cardBorder, RoundedCornerShape(16.dp))
                                ) {
                                    Column {
                                        searchResults.forEachIndexed { index, item ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        onClearSearch()
                                                        onOpenStockChart(item.symbol)
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                                    .testTag("market_search_result_${item.shortSymbol}"),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.shortSymbol,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = item.companyName,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = marketColors.mutedText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Surface(
                                                    color = marketColors.cyan.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = item.sector,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = marketColors.cyan,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                            if (index < searchResults.lastIndex) {
                                                HorizontalDivider(color = marketColors.cardBorder)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Live Indices Carousel
                    item(key = "indices_strip") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(snapshot.indices, key = { it.symbol }) { indexQuote ->
                                IndexQuoteCard(
                                    quote = indexQuote,
                                    onClick = { onOpenStockChart(indexQuote.symbol) }
                                )
                            }
                        }
                    }

                    // Market Breadth Card
                    item(key = "breadth_card") {
                        MarketBreadthCard(
                            advancing = snapshot.advancingCount,
                            declining = snapshot.decliningCount,
                            scopeLabel = snapshot.marketScopeLabel
                        )
                    }

                    // Quantitative NSE Trend Intelligence Card
                    item(key = "nse_trend_intelligence") {
                        AiMarketPulseCard(
                            pulseState = aiPulseState,
                            onAnalyzeClick = onAnalyzePulse
                        )
                    }

                    // Sector Rotation Strip with visual intensity bars
                    if (snapshot.sectorPerformance.isNotEmpty()) {
                        item(key = "sector_rotation") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "SECTOR MOMENTUM HEAT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = marketColors.mutedText
                                    )
                                    if (!selectedSector.isNullOrBlank()) {
                                        Text(
                                            text = "Clear: $selectedSector",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = marketColors.cyan,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable { onSelectSector(null) }
                                        )
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(snapshot.sectorPerformance, key = { it.sector }) { trend ->
                                        SectorTrendChip(
                                            trend = trend,
                                            selected = selectedSector == trend.sector,
                                            onClick = { onSelectSector(trend.sector) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Market Filter Tabs
                    item(key = "filter_tabs") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "NSE MARKET MOVERS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = marketColors.mutedText
                                )
                                Surface(
                                    color = marketColors.cyan.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = snapshot.marketScopeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = marketColors.cyan,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(MarketFilterTab.entries, key = { it.name }) { tab ->
                                    FilterChip(
                                        selected = selectedTab == tab,
                                        onClick = { onSelectTab(tab) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag("market_filter_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    // Equity Quotes List
                    if (displayedStocks.isEmpty()) {
                        item(key = "empty_market_filter") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, marketColors.cardBorder, RoundedCornerShape(18.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "No ${selectedTab.label} Found",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "No tracked NSE equities currently meet this filter criterion.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = marketColors.mutedText
                                    )
                                    TextButton(
                                        onClick = {
                                            onSelectSector(null)
                                            onSelectTab(MarketFilterTab.ALL)
                                        }
                                    ) {
                                        Text("Show All Equities")
                                    }
                                }
                            }
                        }
                    } else {
                        items(displayedStocks, key = { it.symbol }) { quote ->
                            StockQuoteCard(
                                quote = quote,
                                isWatchlisted = watchlistSymbols.contains(quote.symbol.uppercase()),
                                onToggleWatchlist = { onToggleWatchlist(quote) },
                                onClick = { onOpenStockChart(quote.symbol) }
                            )
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketHeroHeader(
    userDisplayName: String,
    isRefreshing: Boolean,
    themePreference: ThemePreference,
    isDarkTheme: Boolean,
    showFnoActivities: Boolean,
    onSelectThemePreference: (ThemePreference) -> Unit,
    onToggleDarkLight: () -> Unit,
    onToggleFnoActivities: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val shape = RoundedCornerShape(22.dp)
    val sessionLabel = remember { computeNseSessionLabel() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 128.dp)
            .clip(shape)
            .border(1.dp, marketColors.cardBorder, shape)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_market_hero),
            contentDescription = "NSE Market Overview Banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF070C16).copy(alpha = 0.90f),
                            Color(0xFF0C1628).copy(alpha = 0.68f)
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 128.dp)
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = Color(0xFF07382D),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF00E09E))
                            )
                            Text(
                                text = sessionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF00E09E),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (isDarkTheme) "DARK" else "LIGHT",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "MyMarketScene",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                if (userDisplayName.isNotBlank()) {
                    Text(
                        text = userDisplayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("market_refresh_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color(0xFF00E09E),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh live market data",
                            tint = Color.White
                        )
                    }
                }

                TerminalOverflowMenu(
                    themePreference = themePreference,
                    isDarkTheme = isDarkTheme,
                    showFnoActivities = showFnoActivities,
                    onSelectThemePreference = onSelectThemePreference,
                    onToggleDarkLight = onToggleDarkLight,
                    onToggleFnoActivities = onToggleFnoActivities,
                    onRefresh = onRefresh,
                    onSignOut = onSignOut,
                    iconTint = Color.White
                )
            }
        }
    }
}

@Composable
private fun DalalSessionAndFnoStrip(
    snapshot: MarketTrendsSnapshot,
    showFnoActivities: Boolean,
    onToggleFnoActivities: (Boolean) -> Unit,
    onOpenFnoTab: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val vixQuote = snapshot.indices.firstOrNull { it.symbol.equals("^INDIAVIX", ignoreCase = true) }
    val adRatio = if (snapshot.decliningCount > 0) {
        snapshot.advancingCount.toDouble() / snapshot.decliningCount.toDouble()
    } else {
        snapshot.advancingCount.toDouble()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, marketColors.cardBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "A/D RATIO",
                        style = MaterialTheme.typography.labelSmall,
                        color = marketColors.mutedText
                    )
                    Text(
                        text = "${"%.2f".format(Locale.ENGLISH, adRatio)}x",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (adRatio >= 1.0) marketColors.bullish else marketColors.bearish
                    )
                }
                vixQuote?.let { vix ->
                    VerticalDivider(
                        color = marketColors.cardBorder,
                        modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "INDIA VIX",
                            style = MaterialTheme.typography.labelSmall,
                            color = marketColors.mutedText
                        )
                        Text(
                            text = "%.2f".format(Locale.ENGLISH, vix.price),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (vix.price >= 20.0) marketColors.bearish else marketColors.cyan
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showFnoActivities) {
                    Surface(
                        color = marketColors.amber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenFnoTab)
                            .testTag("open_fno_tab_shortcut")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = marketColors.amber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "F&O Desk",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = marketColors.amber
                            )
                        }
                    }
                }
                Switch(
                    checked = showFnoActivities,
                    onCheckedChange = onToggleFnoActivities,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = marketColors.onBullish,
                        checkedTrackColor = marketColors.amber
                    ),
                    modifier = Modifier.testTag("market_fno_quick_switch")
                )
            }
        }
    }
}

@Composable
private fun IndexQuoteCard(
    quote: StockQuote,
    onClick: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val isUp = quote.changePercent >= 0.0
    val accent = if (quote.symbol == "^INDIAVIX") {
        if (isUp) marketColors.amber else marketColors.bullish
    } else {
        if (isUp) marketColors.bullish else marketColors.bearish
    }
    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = Modifier
            .width(172.dp)
            .clip(shape)
            .border(1.dp, accent.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .testTag("index_card_${quote.shortSymbol.lowercase().replace(" ", "_")}"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (marketColors.isDark) 0.10f else 0.06f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = quote.shortSymbol,
                style = MaterialTheme.typography.labelMedium,
                color = marketColors.mutedText,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = Formatters.formatPrice(quote.price, isIndex = true),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.formatSignedPercent(quote.changePercent),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                if (quote.sparklineCloses.size >= 2) {
                    SparklineChart(
                        points = quote.sparklineCloses,
                        lineColor = accent,
                        modifier = Modifier
                            .width(54.dp)
                            .height(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MarketBreadthCard(
    advancing: Int,
    declining: Int,
    scopeLabel: String
) {
    val marketColors = LocalMarketColors.current
    val total = (advancing + declining).coerceAtLeast(1)
    val advFraction = (advancing.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, marketColors.cardBorder, RoundedCornerShape(16.dp))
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
                    text = "Advancing: $advancing",
                    style = MaterialTheme.typography.labelMedium,
                    color = marketColors.bullish,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = scopeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = marketColors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Declining: $declining",
                    style = MaterialTheme.typography.labelMedium,
                    color = marketColors.bearish,
                    fontWeight = FontWeight.SemiBold
                )
            }
            LinearProgressIndicator(
                progress = { advFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = marketColors.bullish,
                trackColor = marketColors.bearish.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun SectorTrendChip(
    trend: SectorTrend,
    selected: Boolean,
    onClick: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val isUp = trend.avgChangePercent >= 0.0
    val accent = if (isUp) marketColors.bullish else marketColors.bearish
    val bg = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface
    val intensity = (abs(trend.avgChangePercent) / 3.0).toFloat().coerceIn(0.15f, 1f)

    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, if (selected) accent else marketColors.cardBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("sector_chip_${trend.sector.lowercase()}"),
        shape = RoundedCornerShape(12.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = trend.sector,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = Formatters.formatSignedPercent(trend.avgChangePercent),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(marketColors.cardBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(intensity)
                        .fillMaxHeight()
                        .background(accent)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockQuoteCard(
    quote: StockQuote,
    isWatchlisted: Boolean,
    onToggleWatchlist: () -> Unit,
    onClick: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val isUp = quote.changePercent >= 0.0
    val accent = if (isUp) marketColors.bullish else marketColors.bearish
    val shape = RoundedCornerShape(18.dp)
    val daySpan = (quote.dayHigh - quote.dayLow).coerceAtLeast(0.0)
    val dayPos = if (daySpan > 0.0) ((quote.price - quote.dayLow) / daySpan).toFloat().coerceIn(0f, 1f) else 0.5f
    val near52High = quote.fiftyTwoWeekHigh > 0.0 && quote.price >= quote.fiftyTwoWeekHigh * 0.97
    val hasFno = NseUniverse.fnoLotSizes.containsKey(quote.symbol.uppercase())

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, marketColors.cardBorder, shape)
            .clickable(onClick = onClick)
            .testTag("stock_card_${quote.shortSymbol}"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = quote.shortSymbol,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Surface(
                            color = marketColors.surfaceElevated,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = quote.sector,
                                style = MaterialTheme.typography.labelSmall,
                                color = marketColors.cyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (hasFno) {
                            Surface(
                                color = marketColors.amber.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = "F&O",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = marketColors.amber,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (near52High) {
                            Surface(
                                color = marketColors.bullishContainer,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = "52W",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = marketColors.bullish,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = quote.companyName,
                        style = MaterialTheme.typography.bodySmall,
                        color = marketColors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (quote.sparklineCloses.size >= 2) {
                    SparklineChart(
                        points = quote.sparklineCloses,
                        lineColor = accent,
                        modifier = Modifier
                            .width(52.dp)
                            .height(24.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = Formatters.formatPrice(quote.price, quote.isIndex),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = if (isUp) marketColors.bullishContainer else marketColors.bearishContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = Formatters.formatSignedPercent(quote.changePercent),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Bottom Row: Intraday Range Bar (Day Low -> Day High) + Watchlist Bookmark Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "L ${Formatters.formatPrice(quote.dayLow, quote.isIndex)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = marketColors.mutedText
                    )
                    LinearProgressIndicator(
                        progress = { dayPos },
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50)),
                        color = accent,
                        trackColor = marketColors.cardBorder
                    )
                    Text(
                        text = "H ${Formatters.formatPrice(quote.dayHigh, quote.isIndex)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = marketColors.mutedText
                    )
                }

                IconButton(
                    onClick = onToggleWatchlist,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("watchlist_toggle_${quote.shortSymbol}")
                ) {
                    Icon(
                        imageVector = if (isWatchlisted) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isWatchlisted) "Remove from watchlist" else "Add to watchlist",
                        tint = if (isWatchlisted) marketColors.amber else marketColors.mutedText
                    )
                }
            }
        }
    }
}

private fun computeNseSessionLabel(): String {
    val istCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
    val dayOfWeek = istCal.get(Calendar.DAY_OF_WEEK)
    val isWeekend = dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY
    if (isWeekend) return "NSE WEEKEND"
    val minutes = istCal.get(Calendar.HOUR_OF_DAY) * 60 + istCal.get(Calendar.MINUTE)
    return when {
        minutes in 540..554 -> "NSE PRE-OPEN"
        minutes in 555..930 -> "NSE LIVE IST"
        else -> "NSE AFTER-HRS"
    }
}
