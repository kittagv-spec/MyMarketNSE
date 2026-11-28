package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiStockForecast
import com.example.data.model.AlertConditionType
import com.example.data.model.ChartRange
import com.example.data.model.ChartStyle
import com.example.data.model.StockFundamentals
import com.example.data.remote.NseUniverse
import com.example.ui.components.AiStockForecastCard
import com.example.ui.components.AlertEditorSheet
import com.example.ui.components.Formatters
import com.example.ui.components.TechnicalChartsCanvas
import com.example.ui.state.UiState
import com.example.ui.theme.LocalMarketColors
import com.example.ui.viewmodel.ChartAnalysisData
import com.example.ui.viewmodel.IndicatorConfig
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChartAnalysisScreen(
    symbol: String,
    chartState: UiState<ChartAnalysisData>,
    aiForecastState: UiState<AiStockForecast>?,
    selectedRange: ChartRange,
    chartStyle: ChartStyle,
    indicators: IndicatorConfig,
    isWatchlisted: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectRange: (ChartRange) -> Unit,
    onSelectChartStyle: (ChartStyle) -> Unit,
    onToggleEma: () -> Unit,
    onToggleBollinger: () -> Unit,
    onToggleRsi: () -> Unit,
    onToggleMacd: () -> Unit,
    onGenerateForecast: () -> Unit,
    onToggleWatchlist: (displayName: String, sector: String) -> Unit,
    onCreateAlert: (symbol: String, displayName: String, AlertConditionType, Double, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    var showAlertSheet by remember { mutableStateOf(false) }
    var presetCondition by remember { mutableStateOf(AlertConditionType.PRICE_ABOVE) }
    var presetTarget by remember { mutableStateOf<Double?>(null) }

    val loadedQuote = (chartState as? UiState.Success)?.data?.quote
    val displaySymbol = loadedQuote?.shortSymbol ?: NseUniverse.toShortSymbol(symbol)
    val displayName = loadedQuote?.companyName ?: NseUniverse.findMeta(symbol)?.companyName ?: displaySymbol
    val displaySector = loadedQuote?.sector ?: NseUniverse.findMeta(symbol)?.sector ?: "NSE"

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chart_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = displaySymbol,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$displayName • $displaySector",
                            style = MaterialTheme.typography.bodySmall,
                            color = marketColors.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chart_refresh_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh chart")
                    }
                    IconButton(
                        onClick = { onToggleWatchlist(displayName, displaySector) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chart_watchlist_toggle")
                    ) {
                        Icon(
                            imageVector = if (isWatchlisted) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Toggle Watchlist",
                            tint = if (isWatchlisted) marketColors.amber else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = {
                            presetCondition = AlertConditionType.PRICE_ABOVE
                            presetTarget = null
                            showAlertSheet = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chart_open_alert_sheet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Create Alert",
                            tint = marketColors.amber
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (chartState) {
                is UiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = marketColors.cyan)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Fetching OHLC candles & technicals for $displaySymbol...",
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
                            text = chartState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = marketColors.bearish
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRefresh,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("chart_retry_button")
                        ) {
                            Text("Retry Chart")
                        }
                    }
                }

                is UiState.Success -> {
                    val data = chartState.data
                    val quote = data.quote
                    val analysis = data.analysis
                    val isUp = quote.changePercent >= 0.0
                    val accent = if (isUp) marketColors.bullish else marketColors.bearish

                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Quote Price Header Card
                        item(key = "quote_header") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, marketColors.cardBorder, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = Formatters.formatPrice(quote.price, quote.isIndex),
                                            style = MaterialTheme.typography.displaySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Surface(
                                            color = if (isUp) marketColors.bullishContainer else marketColors.bearishContainer,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "${Formatters.formatSignedCurrency(quote.change, quote.isIndex)} (${Formatters.formatSignedPercent(quote.changePercent)})",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        MetricMini("Day Range", "${Formatters.formatPrice(quote.dayLow, quote.isIndex)} – ${Formatters.formatPrice(quote.dayHigh, quote.isIndex)}")
                                        MetricMini("Volume", Formatters.formatVolume(quote.volume))
                                        MetricMini("Volatility", "${"%.1f".format(Locale.ENGLISH, analysis.annualizedVolatilityPct)}%")
                                    }

                                    Text(
                                        text = analysis.trendSignalSummary,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = marketColors.cyan
                                    )
                                }
                            }
                        }

                        // Range & Chart Style Controls
                        item(key = "chart_controls") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(ChartRange.entries, key = { it.name }) { range ->
                                        FilterChip(
                                            selected = selectedRange == range,
                                            onClick = { onSelectRange(range) },
                                            label = { Text(range.label) },
                                            modifier = Modifier.testTag("chart_range_${range.label.lowercase()}")
                                        )
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ChartStyle.entries.forEach { style ->
                                        FilterChip(
                                            selected = chartStyle == style,
                                            onClick = { onSelectChartStyle(style) },
                                            label = { Text(style.label) },
                                            modifier = Modifier.testTag("chart_style_${style.name.lowercase()}")
                                        )
                                    }
                                    FilterChip(
                                        selected = indicators.showEmaOverlays,
                                        onClick = onToggleEma,
                                        label = { Text("EMA 9/21") },
                                        modifier = Modifier.testTag("toggle_ema_chip")
                                    )
                                    FilterChip(
                                        selected = indicators.showBollingerBands,
                                        onClick = onToggleBollinger,
                                        label = { Text("BB (20,2)") },
                                        modifier = Modifier.testTag("toggle_bb_chip")
                                    )
                                    FilterChip(
                                        selected = indicators.showRsi,
                                        onClick = onToggleRsi,
                                        label = { Text("RSI (14)") },
                                        modifier = Modifier.testTag("toggle_rsi_chip")
                                    )
                                    FilterChip(
                                        selected = indicators.showMacd,
                                        onClick = onToggleMacd,
                                        label = { Text("MACD") },
                                        modifier = Modifier.testTag("toggle_macd_chip")
                                    )
                                }
                            }
                        }

                        // Technical Charts Canvas
                        item(key = "technical_canvas") {
                            TechnicalChartsCanvas(
                                analysis = analysis,
                                range = selectedRange,
                                chartStyle = chartStyle,
                                indicators = indicators,
                                isIndex = quote.isIndex
                            )
                        }

                        // Token-Free Quantitative Forecast Card
                        item(key = "forecast_card") {
                            AiStockForecastCard(
                                forecastState = aiForecastState,
                                symbol = displaySymbol,
                                isIndex = quote.isIndex,
                                onGenerateClick = onGenerateForecast,
                                onCreateSuggestedAlert = { cond, target ->
                                    presetCondition = cond
                                    presetTarget = target
                                    showAlertSheet = true
                                }
                            )
                        }

                        // Fundamentals Section
                        data.fundamentals?.let { fund ->
                            item(key = "fundamentals_card") {
                                FundamentalsCard(fundamentals = fund, isIndex = quote.isIndex)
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

    if (showAlertSheet) {
        AlertEditorSheet(
            symbol = symbol,
            displayName = displayName,
            currentPrice = loadedQuote?.price,
            initialCondition = presetCondition,
            initialTarget = presetTarget,
            onDismiss = { showAlertSheet = false },
            onSave = { cond, target, note ->
                onCreateAlert(symbol, displayName, cond, target, note)
                showAlertSheet = false
            }
        )
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalMarketColors.current.mutedText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FundamentalsCard(
    fundamentals: StockFundamentals,
    isIndex: Boolean
) {
    val marketColors = LocalMarketColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, marketColors.cardBorder, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Fundamentals & Key Ratios",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricMini("Market Cap", Formatters.formatCompactInr(fundamentals.marketCapInr))
                MetricMini("P/E (TTM)", fundamentals.trailingPe?.let { "%.2f".format(Locale.ENGLISH, it) } ?: "—")
                MetricMini("P/B", fundamentals.priceToBook?.let { "%.2f".format(Locale.ENGLISH, it) } ?: "—")
                MetricMini("EPS", fundamentals.epsTtm?.let { Formatters.formatPrice(it, isIndex) } ?: "—")
                MetricMini("ROE", fundamentals.roePct?.let { "%.1f%%".format(Locale.ENGLISH, it) } ?: "—")
                MetricMini("Div Yield", fundamentals.dividendYieldPct?.let { "%.2f%%".format(Locale.ENGLISH, it) } ?: "—")
                MetricMini("Beta", fundamentals.beta?.let { "%.2f".format(Locale.ENGLISH, it) } ?: "—")
                MetricMini("52W High", fundamentals.fiftyTwoWeekHigh?.let { Formatters.formatPrice(it, isIndex) } ?: "—")
                MetricMini("52W Low", fundamentals.fiftyTwoWeekLow?.let { Formatters.formatPrice(it, isIndex) } ?: "—")
            }

            if (!fundamentals.businessSummary.isNullOrBlank()) {
                Text(
                    text = fundamentals.businessSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = marketColors.mutedText,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
