package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiMarketPulse
import com.example.data.ai.AiStockForecast
import com.example.data.model.AlertConditionType
import com.example.ui.state.UiState
import com.example.ui.theme.LocalMarketColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMarketPulseCard(
    pulseState: UiState<AiMarketPulse>?,
    onAnalyzeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    val shape = RoundedCornerShape(22.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, marketColors.violet.copy(alpha = 0.45f), shape)
            .testTag("nse_trend_intelligence_card"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            marketColors.indigo.copy(alpha = 0.14f),
                            marketColors.violet.copy(alpha = 0.08f),
                            marketColors.cyan.copy(alpha = 0.06f)
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(marketColors.violet.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoGraph,
                            contentDescription = "NSE Trend Intelligence",
                            tint = marketColors.violet,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "NSE Trend Intelligence",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Real-time Breadth • VIX • Sector Engine",
                            style = MaterialTheme.typography.labelSmall,
                            color = marketColors.cyan
                        )
                    }
                }

                IconButton(
                    onClick = onAnalyzeClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_trend_intelligence_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh NSE Trend Intelligence",
                        tint = marketColors.violet
                    )
                }
            }

            when (pulseState) {
                null -> {
                    Text(
                        text = "Analyze live Nifty 50 breadth, sector momentum, and India VIX volatility to gauge current market regime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = marketColors.mutedText
                    )
                    Button(
                        onClick = onAnalyzeClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("analyze_market_pulse_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = marketColors.violet,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.Insights, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Compute Trend Intelligence")
                    }
                }

                is UiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = marketColors.violet,
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = "Computing NSE breadth and sector momentum...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = marketColors.mutedText
                        )
                    }
                }

                is UiState.Error -> {
                    Text(
                        text = pulseState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = marketColors.bearish
                    )
                    OutlinedButton(
                        onClick = onAnalyzeClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("retry_market_pulse_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Recompute Intelligence")
                    }
                }

                is UiState.Success -> {
                    val pulse = pulseState.data
                    val (regimeLabel, regimeColor, regimeBg) = when (pulse.marketRegime) {
                        "RISK_ON" -> Triple("RISK ON", marketColors.bullish, marketColors.bullishContainer)
                        "RISK_OFF" -> Triple("RISK OFF", marketColors.bearish, marketColors.bearishContainer)
                        "CAUTIOUS" -> Triple("CAUTIOUS", marketColors.amber, marketColors.amber.copy(alpha = 0.16f))
                        else -> Triple("CONSOLIDATING", marketColors.cyan, marketColors.cyan.copy(alpha = 0.16f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = regimeBg,
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(regimeColor)
                                )
                                Text(
                                    text = regimeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = regimeColor
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Sentiment",
                                style = MaterialTheme.typography.labelMedium,
                                color = marketColors.mutedText
                            )
                            Text(
                                text = "${pulse.sentimentScore}/100",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = regimeColor
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (pulse.sentimentScore / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = regimeColor,
                        trackColor = marketColors.cardBorder
                    )

                    Text(
                        text = pulse.executiveBrief,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (pulse.leadingSectors.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "LEADING SECTORS",
                                style = MaterialTheme.typography.labelSmall,
                                color = marketColors.mutedText
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pulse.leadingSectors.forEach { sector ->
                                    Surface(
                                        color = marketColors.bullishContainer.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = sector,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = marketColors.bullish,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (pulse.riskWatch.isNotBlank()) {
                        Surface(
                            color = marketColors.amber.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Risk Watch",
                                    tint = marketColors.amber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = pulse.riskWatch,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (pulse.actionableThemes.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "ACTIONABLE THEMES",
                                style = MaterialTheme.typography.labelSmall,
                                color = marketColors.mutedText
                            )
                            pulse.actionableThemes.forEach { theme ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = marketColors.cyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = theme,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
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

@Composable
fun AiStockForecastCard(
    forecastState: UiState<AiStockForecast>?,
    symbol: String,
    isIndex: Boolean,
    onGenerateClick: () -> Unit,
    onCreateSuggestedAlert: (AlertConditionType, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    val shape = RoundedCornerShape(20.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, marketColors.cyan.copy(alpha = 0.4f), shape)
            .testTag("stock_trend_forecast_card"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            marketColors.cyan.copy(alpha = 0.12f),
                            marketColors.indigo.copy(alpha = 0.08f)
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
                Column {
                    Text(
                        text = "$symbol Quantitative Trend Forecast",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "EMA(9/21) • MACD • RSI(14) • Bollinger(20,2)",
                        style = MaterialTheme.typography.labelSmall,
                        color = marketColors.cyan
                    )
                }

                IconButton(
                    onClick = onGenerateClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_stock_forecast_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Recompute Trend Forecast",
                        tint = marketColors.cyan
                    )
                }
            }

            when (forecastState) {
                null -> {
                    Button(
                        onClick = onGenerateClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_stock_forecast_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Run Technical Forecast")
                    }
                }

                is UiState.Loading -> {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = marketColors.cyan,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Analyzing OHLC technical confluence...",
                            style = MaterialTheme.typography.bodySmall,
                            color = marketColors.mutedText
                        )
                    }
                }

                is UiState.Error -> {
                    Text(
                        text = forecastState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = marketColors.bearish
                    )
                    OutlinedButton(
                        onClick = onGenerateClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("retry_stock_forecast_button")
                    ) {
                        Text("Retry Forecast")
                    }
                }

                is UiState.Success -> {
                    val fc = forecastState.data
                    val (badgeColor, badgeBg, icon) = when (fc.outlook) {
                        "BULLISH" -> Triple(marketColors.bullish, marketColors.bullishContainer, Icons.Rounded.TrendingUp)
                        "BEARISH" -> Triple(marketColors.bearish, marketColors.bearishContainer, Icons.Rounded.TrendingDown)
                        else -> Triple(marketColors.amber, marketColors.amber.copy(alpha = 0.16f), Icons.Rounded.AutoGraph)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${fc.outlook} • ${fc.confidencePct}% Conf.",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                            }
                        }

                        Text(
                            text = fc.horizon,
                            style = MaterialTheme.typography.labelSmall,
                            color = marketColors.mutedText
                        )
                    }

                    Surface(
                        color = marketColors.surfaceElevated.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "SUPPORT FLOOR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = marketColors.mutedText
                                )
                                Text(
                                    text = Formatters.formatPrice(fc.projectedTargetLow, isIndex),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = marketColors.bearish
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "TARGET RESISTANCE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = marketColors.mutedText
                                )
                                Text(
                                    text = Formatters.formatPrice(fc.projectedTargetHigh, isIndex),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = marketColors.bullish
                                )
                            }
                        }
                    }

                    Text(
                        text = fc.actionableInsight,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (fc.keyDrivers.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "TECHNICAL CONFLUENCE DRIVERS",
                                style = MaterialTheme.typography.labelSmall,
                                color = marketColors.mutedText
                            )
                            fc.keyDrivers.forEach { driver ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(marketColors.cyan)
                                    )
                                    Text(
                                        text = driver,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onCreateSuggestedAlert(fc.suggestedAlertType, fc.suggestedAlertTarget)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("create_suggested_alert_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = marketColors.amber
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val targetLabel = when (fc.suggestedAlertType) {
                            AlertConditionType.RSI_OVERBOUGHT, AlertConditionType.RSI_OVERSOLD ->
                                "${fc.suggestedAlertType.label} (${fc.suggestedAlertTarget.toInt()})"
                            else ->
                                "${fc.suggestedAlertType.label} ${Formatters.formatPrice(fc.suggestedAlertTarget, isIndex)}"
                        }
                        Text("Set Suggested Alert: $targetLabel")
                    }
                }
            }
        }
    }
}
