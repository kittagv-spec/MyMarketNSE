package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiStockForecast
import com.example.data.ai.AiTrendRepository
import com.example.data.model.ChartRange
import com.example.data.model.ChartStyle
import com.example.data.model.StockFundamentals
import com.example.data.model.StockQuote
import com.example.data.model.TechnicalAnalysisResult
import com.example.data.repository.NseMarketRepository
import com.example.ui.state.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class IndicatorConfig(
    val showEmaOverlays: Boolean = true,
    val showBollingerBands: Boolean = false,
    val showRsi: Boolean = true,
    val showMacd: Boolean = true,
    val showVolume: Boolean = true
)

data class ChartAnalysisData(
    val quote: StockQuote,
    val analysis: TechnicalAnalysisResult,
    val fundamentals: StockFundamentals?
)

class ChartAnalysisViewModel(
    initialSymbol: String,
    private val marketRepository: NseMarketRepository = NseMarketRepository(),
    private val aiTrendRepository: AiTrendRepository = AiTrendRepository()
) : ViewModel() {

    private val _symbol = MutableStateFlow(initialSymbol)
    val symbol: StateFlow<String> = _symbol.asStateFlow()

    private val _selectedRange = MutableStateFlow(ChartRange.THREE_MONTHS)
    val selectedRange: StateFlow<ChartRange> = _selectedRange.asStateFlow()

    private val _chartStyle = MutableStateFlow(ChartStyle.CANDLESTICK)
    val chartStyle: StateFlow<ChartStyle> = _chartStyle.asStateFlow()

    private val _indicators = MutableStateFlow(IndicatorConfig())
    val indicators: StateFlow<IndicatorConfig> = _indicators.asStateFlow()

    private val _chartState = MutableStateFlow<UiState<ChartAnalysisData>>(UiState.Loading)
    val chartState: StateFlow<UiState<ChartAnalysisData>> = _chartState.asStateFlow()

    private val _aiForecastState = MutableStateFlow<UiState<AiStockForecast>?>(null)
    val aiForecastState: StateFlow<UiState<AiStockForecast>?> = _aiForecastState.asStateFlow()

    init {
        loadChart(initialSymbol, ChartRange.THREE_MONTHS)
    }

    fun selectRange(range: ChartRange) {
        if (_selectedRange.value == range) return
        _selectedRange.value = range
        loadChart(_symbol.value, range)
    }

    fun selectChartStyle(style: ChartStyle) {
        _chartStyle.value = style
    }

    fun toggleEmaOverlays() {
        _indicators.value = _indicators.value.copy(showEmaOverlays = !_indicators.value.showEmaOverlays)
    }

    fun toggleBollingerBands() {
        _indicators.value = _indicators.value.copy(showBollingerBands = !_indicators.value.showBollingerBands)
    }

    fun toggleRsi() {
        _indicators.value = _indicators.value.copy(showRsi = !_indicators.value.showRsi)
    }

    fun toggleMacd() {
        _indicators.value = _indicators.value.copy(showMacd = !_indicators.value.showMacd)
    }

    fun refresh() {
        loadChart(_symbol.value, _selectedRange.value)
    }

    private fun loadChart(targetSymbol: String, range: ChartRange) {
        viewModelScope.launch {
            _chartState.value = UiState.Loading
            _aiForecastState.value = null
            try {
                coroutineScope {
                    val histDeferred = async {
                        marketRepository.fetchHistoricalAnalysis(targetSymbol, range)
                    }
                    val fundDeferred = async {
                        marketRepository.fetchFundamentals(targetSymbol)
                    }

                    val histResult = histDeferred.await()
                    val fundamentals = fundDeferred.await()

                    histResult.onSuccess { (quote, analysis) ->
                        val data = ChartAnalysisData(
                            quote = quote,
                            analysis = analysis,
                            fundamentals = fundamentals
                        )
                        _chartState.value = UiState.Success(data)
                        val forecast = withContext(Dispatchers.Default) {
                            aiTrendRepository.predictStockTrend(
                                quote = quote,
                                range = range,
                                analysis = analysis,
                                fundamentals = fundamentals
                            )
                        }
                        _aiForecastState.value = UiState.Success(forecast)
                    }.onFailure { err ->
                        _chartState.value = UiState.Error(
                            err.message ?: "Unable to fetch chart data for $targetSymbol."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _chartState.value = UiState.Error(
                    e.message ?: "Unable to fetch chart data for $targetSymbol."
                )
            }
        }
    }

    fun generateAiForecast() {
        val current = (_chartState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _aiForecastState.value = UiState.Loading
            try {
                val forecast = withContext(Dispatchers.Default) {
                    aiTrendRepository.predictStockTrend(
                        quote = current.quote,
                        range = _selectedRange.value,
                        analysis = current.analysis,
                        fundamentals = current.fundamentals
                    )
                }
                _aiForecastState.value = UiState.Success(forecast)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiForecastState.value = UiState.Error(
                    e.message ?: "Unable to compute trend forecast."
                )
            }
        }
    }
}
