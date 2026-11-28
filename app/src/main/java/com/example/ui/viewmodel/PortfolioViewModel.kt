package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AlertConditionType
import com.example.data.model.AlertStatus
import com.example.data.model.PortfolioHolding
import com.example.data.model.SearchStockResult
import com.example.data.model.StockAlert
import com.example.data.model.StockQuote
import com.example.data.model.WatchlistItem
import com.example.data.remote.NseUniverse
import com.example.data.repository.NseMarketRepository
import com.example.data.repository.UserPortfolioRepository
import com.example.notifications.AlertNotificationHelper
import com.example.ui.components.Formatters
import com.example.ui.state.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HoldingValuation(
    val holding: PortfolioHolding,
    val liveQuote: StockQuote?,
    val effectivePrice: Double,
    val marketValue: Double,
    val investedValue: Double,
    val profitLossAmount: Double,
    val profitLossPercent: Double,
    val dayChangeAmount: Double,
    val dayChangePercent: Double,
    val allocationPercent: Double
)

data class PortfolioSummary(
    val holdings: List<HoldingValuation> = emptyList(),
    val totalMarketValue: Double = 0.0,
    val totalInvestedValue: Double = 0.0,
    val totalProfitLossAmount: Double = 0.0,
    val totalProfitLossPercent: Double = 0.0,
    val todayProfitLossAmount: Double = 0.0,
    val todayProfitLossPercent: Double = 0.0,
    val holdingsCount: Int = 0,
    val maxHoldings: Int = UserPortfolioRepository.MAX_PORTFOLIO_HOLDINGS
)

object PortfolioValuationCalculator {
    fun compute(
        holdings: List<PortfolioHolding>,
        liveQuotes: Map<String, StockQuote>
    ): PortfolioSummary {
        if (holdings.isEmpty()) {
            return PortfolioSummary()
        }

        val provisional = holdings.map { holding ->
            val quote = liveQuotes[holding.symbol]
            val effectivePrice = when {
                quote != null && quote.price > 0.0 -> quote.price
                holding.avgBuyPrice > 0.0 -> holding.avgBuyPrice
                else -> 0.0
            }
            val marketValue = holding.quantity * effectivePrice
            val hasCostBasis = holding.avgBuyPrice > 0.0
            val investedValue = if (hasCostBasis) holding.quantity * holding.avgBuyPrice else 0.0
            val profitLossAmount = if (hasCostBasis && effectivePrice > 0.0) {
                marketValue - investedValue
            } else 0.0
            val profitLossPercent = if (hasCostBasis && investedValue > 0.0) {
                (profitLossAmount / investedValue) * 100.0
            } else 0.0
            val dayChangeAmount = if (quote != null) holding.quantity * quote.change else 0.0
            val dayChangePercent = quote?.changePercent ?: 0.0

            HoldingValuation(
                holding = holding,
                liveQuote = quote,
                effectivePrice = effectivePrice,
                marketValue = marketValue,
                investedValue = investedValue,
                profitLossAmount = profitLossAmount,
                profitLossPercent = profitLossPercent,
                dayChangeAmount = dayChangeAmount,
                dayChangePercent = dayChangePercent,
                allocationPercent = 0.0
            )
        }

        val totalMarketValue = provisional.sumOf { it.marketValue }
        val totalInvestedValue = provisional.sumOf { it.investedValue }
        val totalProfitLossAmount = provisional.sumOf { it.profitLossAmount }
        val totalProfitLossPercent = if (totalInvestedValue > 0.0) {
            (totalProfitLossAmount / totalInvestedValue) * 100.0
        } else 0.0

        val todayProfitLossAmount = provisional.sumOf { it.dayChangeAmount }
        val previousMarketValue = totalMarketValue - todayProfitLossAmount
        val todayProfitLossPercent = if (previousMarketValue > 0.0) {
            (todayProfitLossAmount / previousMarketValue) * 100.0
        } else 0.0

        val withAllocations = provisional.map { item ->
            val alloc = if (totalMarketValue > 0.0) (item.marketValue / totalMarketValue) * 100.0 else 0.0
            item.copy(allocationPercent = alloc)
        }

        return PortfolioSummary(
            holdings = withAllocations,
            totalMarketValue = totalMarketValue,
            totalInvestedValue = totalInvestedValue,
            totalProfitLossAmount = totalProfitLossAmount,
            totalProfitLossPercent = totalProfitLossPercent,
            todayProfitLossAmount = todayProfitLossAmount,
            todayProfitLossPercent = todayProfitLossPercent,
            holdingsCount = holdings.size,
            maxHoldings = UserPortfolioRepository.MAX_PORTFOLIO_HOLDINGS
        )
    }
}

class PortfolioViewModel(
    private val portfolioRepository: UserPortfolioRepository,
    private val marketRepository: NseMarketRepository,
    private val currentUserId: String,
    private val appContext: Context
) : ViewModel() {

    companion object {
        private const val TAG = "PortfolioVM"
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }

    val watchlistState: StateFlow<UiState<List<WatchlistItem>>> =
        portfolioRepository.observeWatchlist(currentUserId)
            .map<List<WatchlistItem>, UiState<List<WatchlistItem>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Error observing watchlist", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load watchlist"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val alertsState: StateFlow<UiState<List<StockAlert>>> =
        portfolioRepository.observeAlerts(currentUserId)
            .map<List<StockAlert>, UiState<List<StockAlert>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Error observing alerts", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load alerts"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val holdingsState: StateFlow<UiState<List<PortfolioHolding>>> =
        portfolioRepository.observeHoldings(currentUserId)
            .map<List<PortfolioHolding>, UiState<List<PortfolioHolding>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Error observing holdings", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load portfolio holdings"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _liveQuotesMap = MutableStateFlow<Map<String, StockQuote>>(emptyMap())
    val liveQuotesMap: StateFlow<Map<String, StockQuote>> = _liveQuotesMap.asStateFlow()

    val portfolioSummary: StateFlow<PortfolioSummary> = combine(
        holdingsState,
        liveQuotesMap
    ) { holdingsUi, quotes ->
        val holdings = (holdingsUi as? UiState.Success)?.data.orEmpty()
        PortfolioValuationCalculator.compute(holdings, quotes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PortfolioSummary()
    )

    private val _isScanningAlerts = MutableStateFlow(false)
    val isScanningAlerts: StateFlow<Boolean> = _isScanningAlerts.asStateFlow()

    private val _lastScanSummary = MutableStateFlow<String?>(null)
    val lastScanSummary: StateFlow<String?> = _lastScanSummary.asStateFlow()

    private val _holdingSearchQuery = MutableStateFlow("")
    val holdingSearchQuery: StateFlow<String> = _holdingSearchQuery.asStateFlow()

    private val _holdingSearchResults = MutableStateFlow<List<SearchStockResult>>(emptyList())
    val holdingSearchResults: StateFlow<List<SearchStockResult>> = _holdingSearchResults.asStateFlow()

    private val _isSearchingHoldings = MutableStateFlow(false)
    val isSearchingHoldings: StateFlow<Boolean> = _isSearchingHoldings.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    private var holdingSearchJob: Job? = null

    init {
        viewModelScope.launch {
            combine(watchlistState, alertsState, holdingsState) { wl, al, ho ->
                val symbols = mutableSetOf<String>()
                (wl as? UiState.Success)?.data?.forEach { symbols += it.symbol }
                (al as? UiState.Success)?.data?.forEach { symbols += it.symbol }
                (ho as? UiState.Success)?.data?.forEach { symbols += it.symbol }
                symbols.toList()
            }.collect { symbols ->
                if (symbols.isNotEmpty()) {
                    refreshPortfolioQuotes(symbols)
                }
            }
        }
        startAlertPollingLoop()
    }

    private fun startAlertPollingLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(60_000L)
                scanActiveAlertsNow(showSummaryMessage = false)
            }
        }
    }

    fun refreshPortfolioQuotes(symbolsOverride: List<String>? = null) {
        viewModelScope.launch {
            val symbols = symbolsOverride ?: buildList {
                (watchlistState.value as? UiState.Success)?.data?.forEach { add(it.symbol) }
                (alertsState.value as? UiState.Success)?.data?.forEach { add(it.symbol) }
                (holdingsState.value as? UiState.Success)?.data?.forEach { add(it.symbol) }
            }.distinct()
            if (symbols.isEmpty()) return@launch
            val fetched = marketRepository.fetchQuotesForSymbols(symbols)
            if (fetched.isNotEmpty()) {
                _liveQuotesMap.value = _liveQuotesMap.value + fetched
            }
        }
    }

    fun fetchQuoteForSelectedStock(symbol: String) {
        viewModelScope.launch {
            val fetched = marketRepository.fetchQuotesForSymbols(listOf(symbol))
            if (fetched.isNotEmpty()) {
                _liveQuotesMap.value = _liveQuotesMap.value + fetched
            }
        }
    }

    fun onHoldingSearchQueryChanged(query: String) {
        _holdingSearchQuery.value = query
        holdingSearchJob?.cancel()
        if (query.trim().isEmpty()) {
            _holdingSearchResults.value = emptyList()
            _isSearchingHoldings.value = false
            return
        }
        holdingSearchJob = viewModelScope.launch {
            delay(250L)
            _isSearchingHoldings.value = true
            marketRepository.searchNseStocks(query).onSuccess { list ->
                _holdingSearchResults.value = list
            }
            _isSearchingHoldings.value = false
        }
    }

    fun clearHoldingSearch() {
        holdingSearchJob?.cancel()
        _holdingSearchQuery.value = ""
        _holdingSearchResults.value = emptyList()
        _isSearchingHoldings.value = false
    }

    fun toggleWatchlist(symbol: String, displayName: String, sector: String) {
        viewModelScope.launch {
            val existing = (watchlistState.value as? UiState.Success)?.data
                ?.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
            if (existing != null) {
                val docId = existing.id.ifBlank { NseUniverse.sanitizeFirestoreDocId(symbol) }
                portfolioRepository.removeFromWatchlist(currentUserId, docId)
                    .onSuccess { _uiMessages.tryEmit("${NseUniverse.toShortSymbol(symbol)} removed from watchlist") }
                    .onFailure { _uiMessages.tryEmit(it.message ?: "Could not remove from watchlist") }
            } else {
                portfolioRepository.addToWatchlist(currentUserId, symbol, displayName, sector)
                    .onSuccess { _uiMessages.tryEmit("${NseUniverse.toShortSymbol(symbol)} added to watchlist") }
                    .onFailure { _uiMessages.tryEmit(it.message ?: "Could not add to watchlist") }
            }
        }
    }

    fun updateWatchlistNotes(docId: String, notes: String) {
        viewModelScope.launch {
            portfolioRepository.updateWatchlistNotes(currentUserId, docId, notes)
                .onSuccess { _uiMessages.tryEmit("Watchlist note saved") }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Failed to save note") }
        }
    }

    fun removeWatchlistItem(docId: String) {
        viewModelScope.launch {
            portfolioRepository.removeFromWatchlist(currentUserId, docId)
                .onSuccess { _uiMessages.tryEmit("Removed from watchlist") }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Failed to remove item") }
        }
    }

    fun saveHolding(
        symbol: String,
        displayName: String,
        sector: String,
        quantity: Double,
        avgBuyPrice: Double?
    ) {
        viewModelScope.launch {
            portfolioRepository.upsertHolding(
                userId = currentUserId,
                symbol = symbol,
                displayName = displayName,
                sector = sector,
                quantity = quantity,
                avgBuyPrice = (avgBuyPrice ?: 0.0).coerceAtLeast(0.0)
            ).onSuccess {
                fetchQuoteForSelectedStock(symbol)
                _uiMessages.tryEmit("Saved ${NseUniverse.toShortSymbol(symbol)} holding")
            }.onFailure {
                _uiMessages.tryEmit(it.message ?: "Failed to save holding")
            }
        }
    }

    fun deleteHolding(docId: String) {
        viewModelScope.launch {
            portfolioRepository.deleteHolding(currentUserId, docId)
                .onSuccess { _uiMessages.tryEmit("Holding removed from portfolio") }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Failed to remove holding") }
        }
    }

    fun createAlert(
        symbol: String,
        displayName: String,
        conditionType: AlertConditionType,
        targetValue: Double,
        note: String = ""
    ) {
        viewModelScope.launch {
            portfolioRepository.createAlert(
                userId = currentUserId,
                symbol = symbol,
                displayName = displayName,
                conditionType = conditionType,
                targetValue = targetValue,
                note = note
            ).onSuccess {
                _uiMessages.tryEmit("Alert created for ${NseUniverse.toShortSymbol(symbol)}")
            }.onFailure {
                _uiMessages.tryEmit(it.message ?: "Failed to create alert")
            }
        }
    }

    fun updateAlertStatus(alert: StockAlert, newStatus: AlertStatus) {
        viewModelScope.launch {
            portfolioRepository.updateAlert(
                userId = currentUserId,
                alertId = alert.id,
                conditionType = alert.parsedConditionType(),
                targetValue = alert.targetValue,
                status = newStatus,
                note = alert.note
            ).onSuccess {
                _uiMessages.tryEmit("Alert ${newStatus.label.lowercase()}")
            }.onFailure {
                _uiMessages.tryEmit(it.message ?: "Failed to update alert")
            }
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            portfolioRepository.deleteAlert(currentUserId, alertId)
                .onSuccess { _uiMessages.tryEmit("Alert deleted") }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Failed to delete alert") }
        }
    }

    fun scanActiveAlertsNow(showSummaryMessage: Boolean = true) {
        viewModelScope.launch {
            if (_isScanningAlerts.value) return@launch
            val activeAlerts = (alertsState.value as? UiState.Success)?.data
                ?.filter { it.parsedStatus() == AlertStatus.ACTIVE }
                .orEmpty()
            if (activeAlerts.isEmpty()) {
                if (showSummaryMessage) {
                    _lastScanSummary.value = "No active alerts to scan"
                }
                return@launch
            }

            _isScanningAlerts.value = true
            try {
                val symbols = activeAlerts.map { it.symbol }.distinct()
                val quotes = marketRepository.fetchQuotesForSymbols(symbols)
                if (quotes.isNotEmpty()) {
                    _liveQuotesMap.value = _liveQuotesMap.value + quotes
                }

                var triggeredCount = 0
                for (alert in activeAlerts) {
                    val quote = quotes[alert.symbol] ?: continue
                    val condition = alert.parsedConditionType()
                    val matched = when (condition) {
                        AlertConditionType.PRICE_ABOVE -> quote.price >= alert.targetValue
                        AlertConditionType.PRICE_BELOW -> quote.price <= alert.targetValue
                        AlertConditionType.PCT_CHANGE_UP -> quote.changePercent >= alert.targetValue
                        AlertConditionType.PCT_CHANGE_DOWN -> quote.changePercent <= -kotlin.math.abs(alert.targetValue)
                        AlertConditionType.RSI_OVERBOUGHT -> {
                            val rsi = marketRepository.fetchLatestRsi14(alert.symbol)
                            rsi != null && rsi >= alert.targetValue
                        }
                        AlertConditionType.RSI_OVERSOLD -> {
                            val rsi = marketRepository.fetchLatestRsi14(alert.symbol)
                            rsi != null && rsi <= alert.targetValue
                        }
                    }

                    if (matched) {
                        triggeredCount++
                        portfolioRepository.markAlertTriggered(currentUserId, alert.id, quote.price)
                        val title = "${NseUniverse.toShortSymbol(alert.symbol)} Alert Triggered"
                        val body = "${condition.label} target hit at ${Formatters.formatPrice(quote.price, quote.isIndex)}"
                        AlertNotificationHelper.showStockAlertNotification(
                            context = appContext,
                            notificationId = alert.id.hashCode(),
                            title = title,
                            body = body
                        )
                    }
                }

                if (showSummaryMessage) {
                    _lastScanSummary.value = if (triggeredCount > 0) {
                        "$triggeredCount alert(s) triggered!"
                    } else {
                        "Checked ${activeAlerts.size} active alert(s) — no targets hit yet"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (showSummaryMessage) {
                    _lastScanSummary.value = e.message ?: "Alert check failed"
                }
            } finally {
                _isScanningAlerts.value = false
            }
        }
    }
}
