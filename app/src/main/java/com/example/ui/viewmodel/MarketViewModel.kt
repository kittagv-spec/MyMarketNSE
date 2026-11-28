package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiMarketPulse
import com.example.data.ai.AiTrendRepository
import com.example.data.model.FnoActivitySnapshot
import com.example.data.model.MarketTrendsSnapshot
import com.example.data.model.SearchStockResult
import com.example.data.repository.NseFnoRepository
import com.example.data.repository.NseMarketRepository
import com.example.ui.state.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MarketFilterTab(val label: String) {
    ALL("All NSE"),
    GAINERS("Top Gainers"),
    LOSERS("Top Losers"),
    ACTIVE("Most Active")
}

class MarketViewModel(
    private val marketRepository: NseMarketRepository = NseMarketRepository(),
    private val aiTrendRepository: AiTrendRepository = AiTrendRepository(),
    private val fnoRepository: NseFnoRepository = NseFnoRepository()
) : ViewModel() {

    private val _marketState = MutableStateFlow<UiState<MarketTrendsSnapshot>>(UiState.Loading)
    val marketState: StateFlow<UiState<MarketTrendsSnapshot>> = _marketState.asStateFlow()

    private val _aiPulseState = MutableStateFlow<UiState<AiMarketPulse>?>(null)
    val aiPulseState: StateFlow<UiState<AiMarketPulse>?> = _aiPulseState.asStateFlow()

    private val _fnoState = MutableStateFlow<UiState<FnoActivitySnapshot>?>(null)
    val fnoState: StateFlow<UiState<FnoActivitySnapshot>?> = _fnoState.asStateFlow()

    private val _fnoBenchmark = MutableStateFlow("NIFTY")
    val fnoBenchmark: StateFlow<String> = _fnoBenchmark.asStateFlow()

    private val _selectedTab = MutableStateFlow(MarketFilterTab.ALL)
    val selectedTab: StateFlow<MarketFilterTab> = _selectedTab.asStateFlow()

    private val _selectedSector = MutableStateFlow<String?>(null)
    val selectedSector: StateFlow<String?> = _selectedSector.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchStockResult>>(emptyList())
    val searchResults: StateFlow<List<SearchStockResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var searchJob: Job? = null
    private var fnoJob: Job? = null

    init {
        loadMarketTrends(isInitial = true)
        startLivePolling()
    }

    private fun startLivePolling() {
        viewModelScope.launch {
            while (isActive) {
                delay(45_000L)
                loadMarketTrends(isInitial = false)
            }
        }
    }

    fun loadMarketTrends(isInitial: Boolean = false) {
        viewModelScope.launch {
            if (isInitial && _marketState.value !is UiState.Success) {
                _marketState.value = UiState.Loading
            } else {
                _isRefreshing.value = true
            }

            val result = marketRepository.fetchMarketTrends()
            result.onSuccess { snapshot ->
                _marketState.value = UiState.Success(snapshot)
                val pulse = withContext(Dispatchers.Default) {
                    aiTrendRepository.analyzeMarketPulse(snapshot)
                }
                _aiPulseState.value = UiState.Success(pulse)
                loadFnoActivity(snapshot, _fnoBenchmark.value)
            }.onFailure { error ->
                if (_marketState.value !is UiState.Success) {
                    _marketState.value = UiState.Error(
                        error.message ?: "Unable to load live NSE data."
                    )
                }
            }
            _isRefreshing.value = false
        }
    }

    fun selectFnoBenchmark(benchmark: String) {
        val normalized = if (benchmark.equals("BANKNIFTY", ignoreCase = true)) "BANKNIFTY" else "NIFTY"
        _fnoBenchmark.value = normalized
        val currentSnapshot = (_marketState.value as? UiState.Success)?.data ?: return
        loadFnoActivity(currentSnapshot, normalized)
    }

    private fun loadFnoActivity(snapshot: MarketTrendsSnapshot, benchmark: String) {
        fnoJob?.cancel()
        fnoJob = viewModelScope.launch {
            if (_fnoState.value == null) {
                _fnoState.value = UiState.Loading
            }
            try {
                val fnoSnapshot = fnoRepository.fetchFnoActivity(snapshot, benchmark)
                _fnoState.value = UiState.Success(fnoSnapshot)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _fnoState.value = UiState.Error(e.message ?: "Unable to compute F&O derivatives flow.")
            }
        }
    }

    fun refresh() {
        loadMarketTrends(isInitial = false)
    }

    fun selectTab(tab: MarketFilterTab) {
        _selectedTab.value = tab
    }

    fun selectSector(sector: String?) {
        _selectedSector.value = if (_selectedSector.value == sector) null else sector
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (query.trim().isEmpty()) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(280L)
            _isSearching.value = true
            val res = marketRepository.searchNseStocks(query)
            res.onSuccess { _searchResults.value = it }
            _isSearching.value = false
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        _isSearching.value = false
    }

    fun generateAiMarketPulse() {
        val currentSnapshot = (_marketState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _aiPulseState.value = UiState.Loading
            try {
                val pulse = withContext(Dispatchers.Default) {
                    aiTrendRepository.analyzeMarketPulse(currentSnapshot)
                }
                _aiPulseState.value = UiState.Success(pulse)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiPulseState.value = UiState.Error(
                    e.message ?: "Unable to compute NSE trend intelligence."
                )
            }
        }
    }
}
