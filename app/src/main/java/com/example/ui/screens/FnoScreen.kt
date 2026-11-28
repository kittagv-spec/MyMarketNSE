package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FnoActivitySnapshot
import com.example.data.model.FnoBuildupType
import com.example.data.model.FnoContractActivity
import com.example.data.model.FnoOptionStrikeBar
import com.example.data.preferences.ThemePreference
import com.example.data.remote.NseUniverse
import com.example.ui.components.Formatters
import com.example.ui.components.TerminalOverflowMenu
import com.example.ui.state.UiState
import com.example.ui.theme.LocalMarketColors
import java.util.Locale
import kotlin.math.roundToLong

enum class FnoScreenFilter(val label: String) {
    ALL("All Contracts"),
    LONG("Long Momentum"),
    SHORT("Short Pressure"),
    COVERING("Short Covering"),
    UNWINDING("Unwinding")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FnoScreen(
    fnoState: UiState<FnoActivitySnapshot>?,
    selectedBenchmark: String,
    isRefreshing: Boolean,
    themePreference: ThemePreference,
    isDarkTheme: Boolean,
    showFnoActivities: Boolean,
    onSelectThemePreference: (ThemePreference) -> Unit,
    onToggleDarkLight: () -> Unit,
    onToggleFnoActivities: (Boolean) -> Unit,
    onSelectBenchmark: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenStockChart: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    var selectedFilter by remember { mutableStateOf(FnoScreenFilter.ALL) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .testTag("fno_screen_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // F&O Hero Header
            item(key = "fno_hero") {
                val shape = RoundedCornerShape(22.dp)
                Surface(
                    shape = shape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .border(1.dp, marketColors.amber.copy(alpha = 0.45f), shape)
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        marketColors.amber.copy(alpha = if (marketColors.isDark) 0.16f else 0.10f),
                                        marketColors.violet.copy(alpha = if (marketColors.isDark) 0.12f else 0.06f)
                                    )
                                )
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(marketColors.amber.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = "F&O Derivatives",
                                        tint = marketColors.amber,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "NSE F&O Terminal",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val subtitle = (fnoState as? UiState.Success)?.data?.feedMode?.badgeLabel
                                        ?: "DERIVATIVES • VIX • LOT POSITIONING"
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = marketColors.amber,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("fno_refresh_button")
                                ) {
                                    if (isRefreshing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = marketColors.amber,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh F&O feed")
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
                                    onSignOut = onSignOut
                                )
                            }
                        }

                        // Benchmark selector (NIFTY / BANKNIFTY)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("NIFTY", "BANKNIFTY").forEach { sym ->
                                val selected = selectedBenchmark.equals(sym, ignoreCase = true)
                                val lot = if (sym == "BANKNIFTY") 30 else 75
                                Surface(
                                    color = if (selected) marketColors.amber.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            1.dp,
                                            if (selected) marketColors.amber else marketColors.cardBorder,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSelectBenchmark(sym) }
                                        .testTag("fno_tab_benchmark_${sym.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$sym • Lot $lot",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) marketColors.amber else marketColors.mutedText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (fnoState) {
                null, is UiState.Loading -> {
                    item(key = "fno_loading") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = marketColors.amber)
                            Text(
                                text = "Scanning live NSE F&O option chain & lot turnover...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = marketColors.mutedText
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "fno_error") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(text = fnoState.message, color = marketColors.bearish)
                            Button(onClick = onRefresh, modifier = Modifier.height(48.dp)) {
                                Text("Retry F&O Desk")
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val data = fnoState.data

                    // Telemetry Grid Card (Aligned 3-column grid)
                    item(key = "fno_telemetry") {
                        val telemetryCells = buildList {
                            add(
                                FnoStatItem(
                                    label = "${data.benchmarkSymbol} SPOT",
                                    value = Formatters.formatPrice(data.benchmarkSpot, isIndex = true),
                                    sub = Formatters.formatSignedPercent(data.benchmarkChangePct),
                                    color = if (data.benchmarkChangePct >= 0) marketColors.bullish else marketColors.bearish
                                )
                            )
                            data.indiaVix?.let { vix ->
                                add(
                                    FnoStatItem(
                                        label = "INDIA VIX",
                                        value = "%.2f".format(Locale.ENGLISH, vix),
                                        sub = when {
                                            vix <= 13.5 -> "Calm Vol"
                                            vix >= 20.0 -> "High Fear"
                                            else -> "Moderate"
                                        },
                                        color = if (vix >= 20.0) marketColors.bearish else marketColors.cyan
                                    )
                                )
                            }
                            data.pcrOi?.let { pcr ->
                                add(
                                    FnoStatItem(
                                        label = "PCR (OI)",
                                        value = "%.2f".format(Locale.ENGLISH, pcr),
                                        sub = if (pcr >= 1.0) "Put Heavy" else "Call Heavy",
                                        color = if (pcr >= 1.0) marketColors.bullish else marketColors.bearish
                                    )
                                )
                            }
                            data.maxPainStrike?.let { mp ->
                                add(
                                    FnoStatItem(
                                        label = "MAX PAIN",
                                        value = mp.roundToLong().toString(),
                                        sub = "Expiry Anchor",
                                        color = marketColors.violet
                                    )
                                )
                            }
                            data.expectedDailyMovePts?.let { pts ->
                                add(
                                    FnoStatItem(
                                        label = "1D MOVE (1σ)",
                                        value = "±${pts.roundToLong()} pts",
                                        sub = "VIX Daily",
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                            data.expectedWeeklyMovePts?.let { pts ->
                                add(
                                    FnoStatItem(
                                        label = "5D MOVE (1σ)",
                                        value = "±${pts.roundToLong()} pts",
                                        sub = "68% Range",
                                        color = marketColors.amber
                                    )
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, marketColors.cardBorder, RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val rows = telemetryCells.chunked(3)
                                rows.forEachIndexed { rowIdx, rowItems ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        for (colIdx in 0 until 3) {
                                            val cell = rowItems.getOrNull(colIdx)
                                            if (cell != null) {
                                                FnoStatCell(
                                                    label = cell.label,
                                                    value = cell.value,
                                                    sub = cell.sub,
                                                    color = cell.color,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                            if (colIdx < 2) {
                                                VerticalDivider(
                                                    color = marketColors.cardBorder.copy(alpha = 0.7f),
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .padding(vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (rowIdx < rows.lastIndex) {
                                        HorizontalDivider(color = marketColors.cardBorder.copy(alpha = 0.65f))
                                    }
                                }
                            }
                        }
                    }

                    // Strike OI Chart OR VIX Cone Visualization
                    item(key = "fno_chart_visual") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, marketColors.cardBorder, RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (data.strikeBars.isNotEmpty()) {
                                    FnoStrikeOiBars(
                                        spot = data.benchmarkSpot,
                                        strikeBars = data.strikeBars,
                                        callWall = data.callWallStrike,
                                        putWall = data.putWallStrike
                                    )
                                } else if (data.benchmarkSpot > 0.0 && data.expectedWeeklyMovePts != null) {
                                    FnoVixMoveCone(
                                        benchmarkSymbol = data.benchmarkSymbol,
                                        spot = data.benchmarkSpot,
                                        weeklySigmaPts = data.expectedWeeklyMovePts
                                    )
                                }
                            }
                        }
                    }

                    // 2x2 Buildup Matrix Cards
                    item(key = "fno_buildup_matrix") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "F&O POSITIONING MATRIX",
                                style = MaterialTheme.typography.labelSmall,
                                color = marketColors.mutedText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BuildupQuadrantCard(
                                    title = "Long Momentum",
                                    count = data.longCount,
                                    accent = marketColors.bullish,
                                    selected = selectedFilter == FnoScreenFilter.LONG,
                                    onClick = {
                                        selectedFilter = if (selectedFilter == FnoScreenFilter.LONG) FnoScreenFilter.ALL else FnoScreenFilter.LONG
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                BuildupQuadrantCard(
                                    title = "Short Pressure",
                                    count = data.shortCount,
                                    accent = marketColors.bearish,
                                    selected = selectedFilter == FnoScreenFilter.SHORT,
                                    onClick = {
                                        selectedFilter = if (selectedFilter == FnoScreenFilter.SHORT) FnoScreenFilter.ALL else FnoScreenFilter.SHORT
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BuildupQuadrantCard(
                                    title = "Short Covering",
                                    count = data.coveringCount,
                                    accent = marketColors.cyan,
                                    selected = selectedFilter == FnoScreenFilter.COVERING,
                                    onClick = {
                                        selectedFilter = if (selectedFilter == FnoScreenFilter.COVERING) FnoScreenFilter.ALL else FnoScreenFilter.COVERING
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                BuildupQuadrantCard(
                                    title = "Long Unwinding",
                                    count = data.unwindingCount,
                                    accent = marketColors.amber,
                                    selected = selectedFilter == FnoScreenFilter.UNWINDING,
                                    onClick = {
                                        selectedFilter = if (selectedFilter == FnoScreenFilter.UNWINDING) FnoScreenFilter.ALL else FnoScreenFilter.UNWINDING
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Filter Chips
                    item(key = "fno_filter_chips") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(FnoScreenFilter.entries, key = { it.name }) { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = { Text(filter.label) },
                                    modifier = Modifier.testTag("fno_screen_filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }

                    val filtered = when (selectedFilter) {
                        FnoScreenFilter.ALL -> data.activeContracts
                        FnoScreenFilter.LONG -> data.activeContracts.filter { it.buildup == FnoBuildupType.LONG_BUILDUP }
                        FnoScreenFilter.SHORT -> data.activeContracts.filter { it.buildup == FnoBuildupType.SHORT_BUILDUP }
                        FnoScreenFilter.COVERING -> data.activeContracts.filter { it.buildup == FnoBuildupType.SHORT_COVERING }
                        FnoScreenFilter.UNWINDING -> data.activeContracts.filter { it.buildup == FnoBuildupType.LONG_UNWINDING }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "fno_empty_filter") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, marketColors.cardBorder, RoundedCornerShape(16.dp))
                            ) {
                                Text(
                                    text = "No F&O contracts currently match ${selectedFilter.label}. Tap All Contracts to view full desk.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = marketColors.mutedText,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { "${it.contractLabel}_${it.expiryDate}" }) { contract ->
                            FnoFullContractRow(
                                contract = contract,
                                onClick = { onOpenStockChart(contract.symbol) }
                            )
                        }
                    }

                    item(key = "fno_bottom_spacer") {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

private data class FnoStatItem(
    val label: String,
    val value: String,
    val sub: String,
    val color: Color
)

@Composable
private fun FnoStatCell(
    label: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalMarketColors.current.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = LocalMarketColors.current.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BuildupQuadrantCard(
    title: String,
    count: Int,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (selected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
        modifier = modifier
            .clip(shape)
            .border(1.dp, if (selected) accent else marketColors.cardBorder, shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun FnoStrikeOiBars(
    spot: Double,
    strikeBars: List<FnoOptionStrikeBar>,
    callWall: Double?,
    putWall: Double?
) {
    val marketColors = LocalMarketColors.current
    val maxOi = strikeBars.maxOfOrNull { maxOf(it.callOi, it.putOi) }?.coerceAtLeast(1L) ?: 1L

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "OPTION CHAIN OI WALLS",
            style = MaterialTheme.typography.labelSmall,
            color = marketColors.mutedText
        )
        Text(
            text = "PE Support ${putWall?.roundToLong() ?: "—"} • CE Resist ${callWall?.roundToLong() ?: "—"}",
            style = MaterialTheme.typography.labelSmall,
            color = marketColors.cyan
        )
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(marketColors.surfaceElevated.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        val count = strikeBars.size.coerceAtLeast(1)
        val groupW = size.width / count.toFloat()
        val barW = (groupW * 0.30f).coerceIn(5f, 26f)
        val chartH = size.height - 6f

        strikeBars.forEachIndexed { index, bar ->
            val centerX = groupW * index + groupW / 2f
            val putRatio = (bar.putOi.toFloat() / maxOi.toFloat()).coerceIn(0.05f, 1f)
            val callRatio = (bar.callOi.toFloat() / maxOi.toFloat()).coerceIn(0.05f, 1f)
            val putH = chartH * putRatio
            val callH = chartH * callRatio

            drawRoundRect(
                color = marketColors.bullish,
                topLeft = Offset(centerX - barW - 2f, size.height - putH),
                size = Size(barW, putH),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = marketColors.bearish,
                topLeft = Offset(centerX + 2f, size.height - callH),
                size = Size(barW, callH),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }

        val minStrike = strikeBars.first().strike
        val maxStrike = strikeBars.last().strike
        if (spot in minStrike..maxStrike && maxStrike > minStrike) {
            val frac = ((spot - minStrike) / (maxStrike - minStrike)).toFloat().coerceIn(0f, 1f)
            val x = frac * size.width
            drawLine(
                color = marketColors.amber,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        strikeBars.forEach { bar ->
            Text(
                text = bar.strike.roundToLong().toString(),
                style = MaterialTheme.typography.labelSmall,
                color = marketColors.mutedText
            )
        }
    }
}

@Composable
private fun FnoVixMoveCone(
    benchmarkSymbol: String,
    spot: Double,
    weeklySigmaPts: Double
) {
    val marketColors = LocalMarketColors.current
    val step = NseUniverse.strikeStepFor(benchmarkSymbol)
    val upper1 = ((spot + weeklySigmaPts) / step).roundToLong() * step.toLong()
    val lower1 = ((spot - weeklySigmaPts) / step).roundToLong() * step.toLong()
    val atm = (spot / step).roundToLong() * step.toLong()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "INDIA VIX 5-DAY CONE",
            style = MaterialTheme.typography.labelSmall,
            color = marketColors.mutedText
        )
        Text(
            text = "ATM $atm • 1σ Band $lower1–$upper1",
            style = MaterialTheme.typography.labelSmall,
            color = marketColors.cyan
        )
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(98.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(marketColors.surfaceElevated.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        val midY = size.height / 2f
        val endX = size.width
        val oneSigmaSpread = size.height * 0.28f
        val twoSigmaSpread = size.height * 0.46f

        val outerPath = Path().apply {
            moveTo(0f, midY)
            cubicTo(
                endX * 0.45f, midY - twoSigmaSpread * 0.55f,
                endX * 0.75f, midY - twoSigmaSpread * 0.9f,
                endX, midY - twoSigmaSpread
            )
            lineTo(endX, midY + twoSigmaSpread)
            cubicTo(
                endX * 0.75f, midY + twoSigmaSpread * 0.9f,
                endX * 0.45f, midY + twoSigmaSpread * 0.55f,
                0f, midY
            )
            close()
        }
        drawPath(path = outerPath, color = marketColors.amber.copy(alpha = 0.14f))

        val innerPath = Path().apply {
            moveTo(0f, midY)
            cubicTo(
                endX * 0.45f, midY - oneSigmaSpread * 0.55f,
                endX * 0.75f, midY - oneSigmaSpread * 0.9f,
                endX, midY - oneSigmaSpread
            )
            lineTo(endX, midY + oneSigmaSpread)
            cubicTo(
                endX * 0.75f, midY + oneSigmaSpread * 0.9f,
                endX * 0.45f, midY + oneSigmaSpread * 0.55f,
                0f, midY
            )
            close()
        }
        drawPath(path = innerPath, color = marketColors.cyan.copy(alpha = 0.24f))
        drawPath(path = innerPath, color = marketColors.cyan, style = Stroke(width = 2.2f))

        drawLine(
            color = marketColors.mutedText.copy(alpha = 0.65f),
            start = Offset(0f, midY),
            end = Offset(endX, midY),
            strokeWidth = 1.6f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )
        drawCircle(color = marketColors.bullish, radius = 6f, center = Offset(4f, midY))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FnoFullContractRow(
    contract: FnoContractActivity,
    onClick: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val isUp = contract.changePercent >= 0.0
    val priceColor = if (isUp) marketColors.bullish else marketColors.bearish

    val (buildupColor, buildupBg) = when (contract.buildup) {
        FnoBuildupType.LONG_BUILDUP -> marketColors.bullish to marketColors.bullishContainer
        FnoBuildupType.SHORT_BUILDUP -> marketColors.bearish to marketColors.bearishContainer
        FnoBuildupType.SHORT_COVERING -> marketColors.cyan to marketColors.cyan.copy(alpha = 0.16f)
        FnoBuildupType.LONG_UNWINDING -> marketColors.amber to marketColors.amber.copy(alpha = 0.16f)
        FnoBuildupType.NEUTRAL -> marketColors.mutedText to marketColors.surfaceElevated
    }

    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, marketColors.cardBorder, shape)
            .clickable(onClick = onClick)
            .testTag("fno_row_${contract.shortSymbol}"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = contract.contractLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Surface(
                            color = buildupBg,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = contract.buildup.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = buildupColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val metaLine = buildString {
                        append("1 Lot: ${Formatters.formatCompactInr(contract.contractNotionalInr)}")
                        append(" • Turnover: ${Formatters.formatCompactInr(contract.turnoverInr)}")
                        if (contract.isLiveOi && contract.openInterest != null) {
                            append(" • OI ${Formatters.formatVolume(contract.openInterest)}")
                        }
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = marketColors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatPrice(contract.underlyingPrice, contract.symbol.startsWith("^")),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = if (isUp) marketColors.bullishContainer else marketColors.bearishContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = Formatters.formatSignedPercent(contract.changePercent),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = priceColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { contract.intradayRangePos.toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = buildupColor,
                trackColor = marketColors.cardBorder
            )
        }
    }
}
