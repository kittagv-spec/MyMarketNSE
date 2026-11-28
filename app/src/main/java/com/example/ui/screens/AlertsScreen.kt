package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AlertConditionType
import com.example.data.model.AlertStatus
import com.example.data.model.StockAlert
import com.example.data.model.StockQuote
import com.example.data.preferences.ThemePreference
import com.example.data.remote.NseUniverse
import com.example.ui.components.Formatters
import com.example.ui.components.TerminalOverflowMenu
import com.example.ui.state.UiState
import com.example.ui.theme.LocalMarketColors
import java.util.Locale

@Composable
fun AlertsScreen(
    alertsState: UiState<List<StockAlert>>,
    liveQuotesMap: Map<String, StockQuote>,
    isScanning: Boolean,
    lastScanSummary: String?,
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    isDarkTheme: Boolean = true,
    showFnoActivities: Boolean = true,
    onSelectThemePreference: (ThemePreference) -> Unit = {},
    onToggleDarkLight: () -> Unit = {},
    onToggleFnoActivities: (Boolean) -> Unit = {},
    onSignOut: () -> Unit = {},
    onScanNow: () -> Unit,
    onUpdateStatus: (StockAlert, AlertStatus) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onOpenStockChart: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val marketColors = LocalMarketColors.current

    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (alertsState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = marketColors.amber)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Loading price & RSI alerts...", color = marketColors.mutedText)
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
                    Text(alertsState.message, color = marketColors.bearish)
                }
            }

            is UiState.Success -> {
                val alerts = alertsState.data
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                        .testTag("alerts_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "alerts_header") {
                        val headerShape = RoundedCornerShape(22.dp)
                        val activeCount = alerts.count { it.parsedStatus() == AlertStatus.ACTIVE }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = headerShape,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(headerShape)
                                    .border(1.dp, marketColors.amber.copy(alpha = 0.42f), headerShape)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    marketColors.amber.copy(alpha = if (marketColors.isDark) 0.14f else 0.08f),
                                                    marketColors.bullish.copy(alpha = if (marketColors.isDark) 0.08f else 0.04f)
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
                                                .background(marketColors.amber.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.NotificationsActive,
                                                contentDescription = null,
                                                tint = marketColors.amber,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "Price & RSI Alerts",
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "$activeCount active • ${alerts.size} total rules",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = marketColors.mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
                                        onRefresh = onScanNow,
                                        onSignOut = onSignOut
                                    )
                                }
                            }

                            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Surface(
                                    color = marketColors.amber.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Enable notifications so triggered NSE alerts reach you instantly.",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        OutlinedButton(
                                            onClick = {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("grant_notifications_button")
                                        ) {
                                            Text("Enable")
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = onScanNow,
                                enabled = !isScanning,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("scan_alerts_now_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Scanning Live Quotes...")
                                } else {
                                    Icon(Icons.Rounded.Radar, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Scan Active Alerts Now")
                                }
                            }

                            if (!lastScanSummary.isNullOrBlank()) {
                                Text(
                                    text = lastScanSummary,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = marketColors.cyan
                                )
                            }
                        }
                    }

                    if (alerts.isEmpty()) {
                        item(key = "empty_alerts") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, marketColors.cardBorder, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_empty_alerts),
                                        contentDescription = "No active price alerts",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(150.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                    )
                                    Text(
                                        text = "No Alerts Configured",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Open any NSE stock chart or watchlist card to set price target, % move, or RSI(14) breakout alerts.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = marketColors.mutedText
                                    )
                                }
                            }
                        }
                    } else {
                        items(alerts, key = { it.id.ifBlank { "${it.symbol}_${it.targetValue}" } }) { alert ->
                            val status = alert.parsedStatus()
                            val condition = alert.parsedConditionType()
                            val quote = liveQuotesMap[alert.symbol]
                            val shortSym = NseUniverse.toShortSymbol(alert.symbol)
                            val (statusColor, statusBg) = when (status) {
                                AlertStatus.ACTIVE -> marketColors.bullish to marketColors.bullishContainer
                                AlertStatus.TRIGGERED -> marketColors.amber to marketColors.amber.copy(alpha = 0.18f)
                                AlertStatus.PAUSED -> marketColors.mutedText to marketColors.surfaceElevated
                            }

                            val targetFormatted = when (condition) {
                                AlertConditionType.PRICE_ABOVE, AlertConditionType.PRICE_BELOW ->
                                    Formatters.formatPrice(alert.targetValue, quote?.isIndex == true)
                                AlertConditionType.PCT_CHANGE_UP, AlertConditionType.PCT_CHANGE_DOWN ->
                                    "${"%.2f".format(Locale.ENGLISH, alert.targetValue)}%"
                                AlertConditionType.RSI_OVERBOUGHT, AlertConditionType.RSI_OVERSOLD ->
                                    "RSI ${"%.1f".format(Locale.ENGLISH, alert.targetValue)}"
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(1.dp, marketColors.cardBorder, RoundedCornerShape(18.dp))
                                    .clickable { onOpenStockChart(alert.symbol) }
                                    .testTag("alert_card_$shortSym"),
                                shape = RoundedCornerShape(18.dp),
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
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.NotificationsActive,
                                                contentDescription = null,
                                                tint = statusColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = shortSym,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${condition.label} • $targetFormatted",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = marketColors.cyan
                                                )
                                            }
                                        }

                                        Surface(color = statusBg, shape = RoundedCornerShape(50)) {
                                            Text(
                                                text = status.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = statusColor,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                                            text = quote?.let { "Live: ${Formatters.formatPrice(it.price, it.isIndex)}" } ?: alert.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = marketColors.mutedText
                                        )

                                        Row {
                                            val nextStatus = if (status == AlertStatus.ACTIVE) AlertStatus.PAUSED else AlertStatus.ACTIVE
                                            IconButton(
                                                onClick = { onUpdateStatus(alert, nextStatus) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("alert_toggle_status_${alert.id}")
                                            ) {
                                                Icon(
                                                    imageVector = if (status == AlertStatus.ACTIVE) {
                                                        Icons.Rounded.PauseCircleOutline
                                                    } else {
                                                        Icons.Rounded.PlayCircleOutline
                                                    },
                                                    contentDescription = if (status == AlertStatus.ACTIVE) "Pause alert" else "Resume alert",
                                                    tint = marketColors.cyan
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteAlert(alert.id) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("alert_delete_${alert.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete alert",
                                                    tint = marketColors.bearish
                                                )
                                            }
                                        }
                                    }

                                    if (alert.note.isNotBlank()) {
                                        Text(
                                            text = alert.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = marketColors.mutedText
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
