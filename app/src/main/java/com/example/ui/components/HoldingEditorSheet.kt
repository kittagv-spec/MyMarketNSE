package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.PortfolioHolding
import com.example.data.model.SearchStockResult
import com.example.data.model.StockQuote
import com.example.data.remote.NseUniverse
import com.example.data.repository.UserPortfolioRepository
import com.example.ui.theme.LocalMarketColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HoldingEditorSheet(
    editingHolding: PortfolioHolding?,
    currentHoldingsCount: Int,
    searchQuery: String,
    searchResults: List<SearchStockResult>,
    isSearching: Boolean,
    liveQuotesMap: Map<String, StockQuote>,
    onSearchQueryChanged: (String) -> Unit,
    onSelectStockSymbol: (String) -> Unit,
    onSave: (symbol: String, displayName: String, sector: String, quantity: Double, avgBuyPrice: Double?, keepOpenForNext: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = editingHolding != null

    var selectedSymbol by remember(editingHolding) { mutableStateOf(editingHolding?.symbol ?: "") }
    var selectedName by remember(editingHolding) { mutableStateOf(editingHolding?.displayName ?: "") }
    var selectedSector by remember(editingHolding) { mutableStateOf(editingHolding?.sector ?: "NSE") }

    var quantityText by remember(editingHolding) {
        mutableStateOf(editingHolding?.let { Formatters.formatQuantity(it.quantity) } ?: "")
    }
    var avgPriceText by remember(editingHolding) {
        mutableStateOf(
            if (editingHolding != null && editingHolding.avgBuyPrice > 0.0) {
                "%.2f".format(Locale.ENGLISH, editingHolding.avgBuyPrice)
            } else ""
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val selectedQuote = liveQuotesMap[selectedSymbol]

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isEditing) "Edit Holding" else "Add Portfolio Stock",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Holdings: $currentHoldingsCount / ${UserPortfolioRepository.MAX_PORTFOLIO_HOLDINGS} max",
                        style = MaterialTheme.typography.labelSmall,
                        color = marketColors.mutedText
                    )
                }
            }

            if (!isEditing) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChanged,
                    label = { Text("Search NSE Stock (e.g., RELIANCE, TCS)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_search_input")
                )

                if (searchResults.isNotEmpty()) {
                    Surface(
                        color = marketColors.surfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            searchResults.take(5).forEachIndexed { idx, result ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedSymbol = result.symbol
                                            selectedName = result.companyName
                                            selectedSector = result.sector
                                            validationError = null
                                            onSelectStockSymbol(result.symbol)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("holding_search_result_${result.shortSymbol}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = result.shortSymbol,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = result.companyName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = marketColors.mutedText
                                        )
                                    }
                                    Text(
                                        text = result.sector,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = marketColors.cyan
                                    )
                                }
                                if (idx < minOf(4, searchResults.lastIndex)) {
                                    HorizontalDivider(color = marketColors.cardBorder)
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "POPULAR NSE PICKS",
                        style = MaterialTheme.typography.labelSmall,
                        color = marketColors.mutedText
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NseUniverse.trackedEquities.take(8).forEach { stock ->
                            AssistChip(
                                onClick = {
                                    selectedSymbol = stock.symbol
                                    selectedName = stock.companyName
                                    selectedSector = stock.sector
                                    validationError = null
                                    onSelectStockSymbol(stock.symbol)
                                },
                                label = { Text(stock.shortSymbol) },
                                modifier = Modifier.testTag("holding_quick_pick_${stock.shortSymbol}")
                            )
                        }
                    }
                }
            }

            if (selectedSymbol.isNotBlank()) {
                Surface(
                    color = marketColors.bullishContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = NseUniverse.toShortSymbol(selectedSymbol),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$selectedName • $selectedSector",
                                style = MaterialTheme.typography.bodySmall,
                                color = marketColors.mutedText
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = selectedQuote?.let { Formatters.formatPrice(it.price, it.isIndex) } ?: "Fetching LTP...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = marketColors.bullish
                            )
                            selectedQuote?.let {
                                Text(
                                    text = Formatters.formatSignedPercent(it.changePercent),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (it.changePercent >= 0.0) marketColors.bullish else marketColors.bearish
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = {
                        quantityText = it
                        validationError = null
                    },
                    label = { Text("Quantity Held") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("holding_quantity_input")
                )

                OutlinedTextField(
                    value = avgPriceText,
                    onValueChange = {
                        avgPriceText = it
                        validationError = null
                    },
                    label = { Text("Avg Buy Price (₹)") },
                    placeholder = { Text("Optional") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("holding_avg_price_input")
                )
            }

            if (!validationError.isNullOrBlank()) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = marketColors.bearish
                )
            }

            fun validateAndSubmit(keepOpen: Boolean) {
                if (selectedSymbol.isBlank()) {
                    validationError = "Please select an NSE stock first."
                    return
                }
                val qty = quantityText.trim().toDoubleOrNull()
                if (qty == null || qty <= 0.0 || qty > 100_000_000.0) {
                    validationError = "Enter a valid quantity greater than 0."
                    return
                }
                val avgPrice = if (avgPriceText.trim().isEmpty()) {
                    null
                } else {
                    val parsed = avgPriceText.trim().toDoubleOrNull()
                    if (parsed == null || parsed < 0.0 || parsed > 10_000_000.0) {
                        validationError = "Average buy price must be 0 or positive."
                        return
                    }
                    parsed
                }
                if (!isEditing && currentHoldingsCount >= UserPortfolioRepository.MAX_PORTFOLIO_HOLDINGS) {
                    validationError = "Maximum ${UserPortfolioRepository.MAX_PORTFOLIO_HOLDINGS} portfolio stocks allowed."
                    return
                }

                onSave(selectedSymbol, selectedName, selectedSector, qty, avgPrice, keepOpen)
                if (keepOpen) {
                    selectedSymbol = ""
                    selectedName = ""
                    selectedSector = "NSE"
                    quantityText = ""
                    avgPriceText = ""
                    onSearchQueryChanged("")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isEditing) {
                    OutlinedButton(
                        onClick = { validateAndSubmit(keepOpen = true) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("holding_save_and_next_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save & Next")
                    }
                } else {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("holding_cancel_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }
                }

                Button(
                    onClick = { validateAndSubmit(keepOpen = false) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("holding_save_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isEditing) "Update" else "Save Stock")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
