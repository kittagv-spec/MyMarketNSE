package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.ai.AiTrendRepository
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemePreference
import com.example.data.repository.NseFnoRepository
import com.example.data.repository.NseMarketRepository
import com.example.data.repository.UserPortfolioRepository
import com.example.ui.auth.AuthManager
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.ChartAnalysisScreen
import com.example.ui.screens.FnoScreen
import com.example.ui.screens.MarketTrendsScreen
import com.example.ui.screens.PortfolioScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.state.UiState
import com.example.ui.theme.LocalMarketColors
import com.example.ui.viewmodel.ChartAnalysisViewModel
import com.example.ui.viewmodel.MarketViewModel
import com.example.ui.viewmodel.PortfolioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

object NavRoutes {
    const val MARKET = "market"
    const val WATCHLIST = "watchlist"
    const val PORTFOLIO = "portfolio"
    const val ALERTS = "alerts"
    const val FNO = "fno"
    const val CHART_ARG_SYMBOL = "symbol"
    const val CHART_ROUTE = "chart/{$CHART_ARG_SYMBOL}"

    fun chartRoute(symbol: String): String = "chart/${Uri.encode(symbol)}"
}

enum class TopLevelTab(
    val route: String,
    val labelResId: Int,
    val icon: ImageVector,
    val testTag: String
) {
    MARKET(NavRoutes.MARKET, R.string.nav_market, Icons.Rounded.CandlestickChart, "nav_tab_market"),
    WATCHLIST(NavRoutes.WATCHLIST, R.string.nav_watchlist, Icons.Rounded.Bookmark, "nav_tab_watchlist"),
    PORTFOLIO(NavRoutes.PORTFOLIO, R.string.nav_portfolio, Icons.Rounded.PieChart, "nav_tab_portfolio"),
    ALERTS(NavRoutes.ALERTS, R.string.nav_alerts, Icons.Rounded.NotificationsActive, "nav_tab_alerts"),
    FNO(NavRoutes.FNO, R.string.nav_fno, Icons.Rounded.Bolt, "nav_tab_fno")
}

@Composable
fun AppNavigation(
    appPreferences: AppPreferences = AppPreferences(),
    isDarkTheme: Boolean = true,
    onSelectThemePreference: (ThemePreference) -> Unit = {},
    onToggleDarkLight: () -> Unit = {},
    onToggleFnoActivities: (Boolean) -> Unit = {}
) {
    val authFlow = remember { AuthManager.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    key(user.uid) {
        AuthenticatedMainShell(
            userId = user.uid,
            userDisplayName = user.displayName ?: user.email ?: "NSE Investor",
            appPreferences = appPreferences,
            isDarkTheme = isDarkTheme,
            onSelectThemePreference = onSelectThemePreference,
            onToggleDarkLight = onToggleDarkLight,
            onToggleFnoActivities = onToggleFnoActivities
        )
    }
}

@Composable
private fun AuthenticatedMainShell(
    userId: String,
    userDisplayName: String,
    appPreferences: AppPreferences,
    isDarkTheme: Boolean,
    onSelectThemePreference: (ThemePreference) -> Unit,
    onToggleDarkLight: () -> Unit,
    onToggleFnoActivities: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val lifecycleScope = LocalLifecycleOwner.current.lifecycleScope
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val marketRepository = remember { NseMarketRepository() }
    val aiTrendRepository = remember { AiTrendRepository() }
    val fnoRepository = remember { NseFnoRepository() }
    val portfolioRepository = remember(appContext) { UserPortfolioRepository(appContext) }

    val marketViewModel: MarketViewModel = viewModel(
        key = "market_vm_$userId",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MarketViewModel(marketRepository, aiTrendRepository, fnoRepository) as T
            }
        }
    )

    val portfolioViewModel: PortfolioViewModel = viewModel(
        key = "portfolio_vm_$userId",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PortfolioViewModel(
                    portfolioRepository = portfolioRepository,
                    marketRepository = marketRepository,
                    currentUserId = userId,
                    appContext = appContext
                ) as T
            }
        }
    )

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(portfolioViewModel) {
        portfolioViewModel.uiMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = TopLevelTab.entries.any { it.route == currentRoute }

    val marketState by marketViewModel.marketState.collectAsStateWithLifecycle()
    val aiPulseState by marketViewModel.aiPulseState.collectAsStateWithLifecycle()
    val fnoState by marketViewModel.fnoState.collectAsStateWithLifecycle()
    val fnoBenchmark by marketViewModel.fnoBenchmark.collectAsStateWithLifecycle()
    val selectedTab by marketViewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedSector by marketViewModel.selectedSector.collectAsStateWithLifecycle()
    val searchQuery by marketViewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by marketViewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by marketViewModel.isSearching.collectAsStateWithLifecycle()
    val isRefreshing by marketViewModel.isRefreshing.collectAsStateWithLifecycle()

    val watchlistState by portfolioViewModel.watchlistState.collectAsStateWithLifecycle()
    val alertsState by portfolioViewModel.alertsState.collectAsStateWithLifecycle()
    val holdingsState by portfolioViewModel.holdingsState.collectAsStateWithLifecycle()
    val liveQuotesMap by portfolioViewModel.liveQuotesMap.collectAsStateWithLifecycle()
    val portfolioSummary by portfolioViewModel.portfolioSummary.collectAsStateWithLifecycle()
    val isScanningAlerts by portfolioViewModel.isScanningAlerts.collectAsStateWithLifecycle()
    val lastScanSummary by portfolioViewModel.lastScanSummary.collectAsStateWithLifecycle()
    val holdingSearchQuery by portfolioViewModel.holdingSearchQuery.collectAsStateWithLifecycle()
    val holdingSearchResults by portfolioViewModel.holdingSearchResults.collectAsStateWithLifecycle()
    val isSearchingHoldings by portfolioViewModel.isSearchingHoldings.collectAsStateWithLifecycle()

    val watchlistSymbols = remember(watchlistState) {
        (watchlistState as? UiState.Success)?.data
            ?.map { it.symbol.uppercase() }
            ?.toSet()
            ?: emptySet()
    }

    val signOutAction: () -> Unit = {
        AuthManager.signOut(
            credentialManager = credentialManager,
            scope = lifecycleScope
        )
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val handleToggleFno: (Boolean) -> Unit = { enabled ->
        onToggleFnoActivities(enabled)
        if (!enabled && currentRoute == NavRoutes.FNO) {
            navigateTopLevel(NavRoutes.MARKET)
        }
    }

    val visibleTabs = remember(appPreferences.showFnoActivities) {
        if (appPreferences.showFnoActivities) TopLevelTab.entries
        else TopLevelTab.entries.filter { it != TopLevelTab.FNO }
    }

    fun openStockChart(symbol: String) {
        navController.navigate(NavRoutes.chartRoute(symbol))
    }

    val marketColors = LocalMarketColors.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    Column {
                        HorizontalDivider(color = marketColors.cardBorder, thickness = 1.dp)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            visibleTabs.forEach { tab ->
                                val label = stringResource(tab.labelResId)
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = label) },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        visibleTabs.forEach { tab ->
                            val label = stringResource(tab.labelResId)
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = label) },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                    VerticalDivider(color = marketColors.cardBorder, thickness = 1.dp)
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = NavRoutes.MARKET
                    ) {
                        composable(NavRoutes.MARKET) {
                            MarketTrendsScreen(
                                marketState = marketState,
                                aiPulseState = aiPulseState,
                                selectedTab = selectedTab,
                                selectedSector = selectedSector,
                                searchQuery = searchQuery,
                                searchResults = searchResults,
                                isSearching = isSearching,
                                isRefreshing = isRefreshing,
                                watchlistSymbols = watchlistSymbols,
                                userDisplayName = userDisplayName,
                                themePreference = appPreferences.themePreference,
                                isDarkTheme = isDarkTheme,
                                showFnoActivities = appPreferences.showFnoActivities,
                                onSelectThemePreference = onSelectThemePreference,
                                onToggleDarkLight = onToggleDarkLight,
                                onToggleFnoActivities = handleToggleFno,
                                onOpenFnoTab = {
                                    if (!appPreferences.showFnoActivities) {
                                        onToggleFnoActivities(true)
                                    }
                                    navigateTopLevel(NavRoutes.FNO)
                                },
                                onRefresh = { marketViewModel.refresh() },
                                onSelectTab = { marketViewModel.selectTab(it) },
                                onSelectSector = { marketViewModel.selectSector(it) },
                                onSearchQueryChanged = { marketViewModel.onSearchQueryChanged(it) },
                                onClearSearch = { marketViewModel.clearSearch() },
                                onAnalyzePulse = { marketViewModel.generateAiMarketPulse() },
                                onToggleWatchlist = { quote ->
                                    portfolioViewModel.toggleWatchlist(
                                        symbol = quote.symbol,
                                        displayName = quote.companyName,
                                        sector = quote.sector
                                    )
                                },
                                onOpenStockChart = ::openStockChart,
                                onSignOut = signOutAction
                            )
                        }

                        composable(NavRoutes.WATCHLIST) {
                            WatchlistScreen(
                                watchlistState = watchlistState,
                                liveQuotesMap = liveQuotesMap,
                                themePreference = appPreferences.themePreference,
                                isDarkTheme = isDarkTheme,
                                showFnoActivities = appPreferences.showFnoActivities,
                                onSelectThemePreference = onSelectThemePreference,
                                onToggleDarkLight = onToggleDarkLight,
                                onToggleFnoActivities = handleToggleFno,
                                onSignOut = signOutAction,
                                onRefreshQuotes = { portfolioViewModel.refreshPortfolioQuotes() },
                                onOpenStockChart = ::openStockChart,
                                onUpdateNotes = { docId, notes ->
                                    portfolioViewModel.updateWatchlistNotes(docId, notes)
                                },
                                onRemoveItem = { docId ->
                                    portfolioViewModel.removeWatchlistItem(docId)
                                },
                                onCreateAlert = { symbol, name, cond, target, note ->
                                    portfolioViewModel.createAlert(symbol, name, cond, target, note)
                                }
                            )
                        }

                        composable(NavRoutes.PORTFOLIO) {
                            PortfolioScreen(
                                holdingsState = holdingsState,
                                summary = portfolioSummary,
                                liveQuotesMap = liveQuotesMap,
                                holdingSearchQuery = holdingSearchQuery,
                                holdingSearchResults = holdingSearchResults,
                                isSearchingHoldings = isSearchingHoldings,
                                themePreference = appPreferences.themePreference,
                                isDarkTheme = isDarkTheme,
                                showFnoActivities = appPreferences.showFnoActivities,
                                onSelectThemePreference = onSelectThemePreference,
                                onToggleDarkLight = onToggleDarkLight,
                                onToggleFnoActivities = handleToggleFno,
                                onSignOut = signOutAction,
                                onHoldingSearchQueryChanged = { portfolioViewModel.onHoldingSearchQueryChanged(it) },
                                onSelectStockSymbol = { portfolioViewModel.fetchQuoteForSelectedStock(it) },
                                onClearHoldingSearch = { portfolioViewModel.clearHoldingSearch() },
                                onRefreshQuotes = { portfolioViewModel.refreshPortfolioQuotes() },
                                onSaveHolding = { symbol, name, sector, qty, avgPrice ->
                                    portfolioViewModel.saveHolding(symbol, name, sector, qty, avgPrice)
                                },
                                onDeleteHolding = { docId ->
                                    portfolioViewModel.deleteHolding(docId)
                                },
                                onOpenStockChart = ::openStockChart
                            )
                        }

                        composable(NavRoutes.ALERTS) {
                            AlertsScreen(
                                alertsState = alertsState,
                                liveQuotesMap = liveQuotesMap,
                                isScanning = isScanningAlerts,
                                lastScanSummary = lastScanSummary,
                                themePreference = appPreferences.themePreference,
                                isDarkTheme = isDarkTheme,
                                showFnoActivities = appPreferences.showFnoActivities,
                                onSelectThemePreference = onSelectThemePreference,
                                onToggleDarkLight = onToggleDarkLight,
                                onToggleFnoActivities = handleToggleFno,
                                onSignOut = signOutAction,
                                onScanNow = { portfolioViewModel.scanActiveAlertsNow(showSummaryMessage = true) },
                                onUpdateStatus = { alert, status ->
                                    portfolioViewModel.updateAlertStatus(alert, status)
                                },
                                onDeleteAlert = { alertId ->
                                    portfolioViewModel.deleteAlert(alertId)
                                },
                                onOpenStockChart = ::openStockChart
                            )
                        }

                        composable(NavRoutes.FNO) {
                            FnoScreen(
                                fnoState = fnoState,
                                selectedBenchmark = fnoBenchmark,
                                isRefreshing = isRefreshing,
                                themePreference = appPreferences.themePreference,
                                isDarkTheme = isDarkTheme,
                                showFnoActivities = appPreferences.showFnoActivities,
                                onSelectThemePreference = onSelectThemePreference,
                                onToggleDarkLight = onToggleDarkLight,
                                onToggleFnoActivities = handleToggleFno,
                                onSelectBenchmark = { marketViewModel.selectFnoBenchmark(it) },
                                onRefresh = { marketViewModel.refresh() },
                                onOpenStockChart = ::openStockChart,
                                onSignOut = signOutAction
                            )
                        }

                        composable(
                            route = NavRoutes.CHART_ROUTE,
                            arguments = listOf(navArgument(NavRoutes.CHART_ARG_SYMBOL) { type = NavType.StringType })
                        ) { entry ->
                            val encoded = entry.arguments?.getString(NavRoutes.CHART_ARG_SYMBOL).orEmpty()
                            val symbol = Uri.decode(encoded).ifBlank { "^NSEI" }

                            val chartViewModel: ChartAnalysisViewModel = viewModel(
                                key = "chart_vm_${userId}_$symbol",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                                        return ChartAnalysisViewModel(
                                            initialSymbol = symbol,
                                            marketRepository = marketRepository,
                                            aiTrendRepository = aiTrendRepository
                                        ) as T
                                    }
                                }
                            )

                            val chartState by chartViewModel.chartState.collectAsStateWithLifecycle()
                            val aiForecastState by chartViewModel.aiForecastState.collectAsStateWithLifecycle()
                            val selectedRange by chartViewModel.selectedRange.collectAsStateWithLifecycle()
                            val chartStyle by chartViewModel.chartStyle.collectAsStateWithLifecycle()
                            val indicators by chartViewModel.indicators.collectAsStateWithLifecycle()

                            ChartAnalysisScreen(
                                symbol = symbol,
                                chartState = chartState,
                                aiForecastState = aiForecastState,
                                selectedRange = selectedRange,
                                chartStyle = chartStyle,
                                indicators = indicators,
                                isWatchlisted = watchlistSymbols.contains(symbol.uppercase()),
                                onBack = { navController.popBackStack() },
                                onRefresh = { chartViewModel.refresh() },
                                onSelectRange = { chartViewModel.selectRange(it) },
                                onSelectChartStyle = { chartViewModel.selectChartStyle(it) },
                                onToggleEma = { chartViewModel.toggleEmaOverlays() },
                                onToggleBollinger = { chartViewModel.toggleBollingerBands() },
                                onToggleRsi = { chartViewModel.toggleRsi() },
                                onToggleMacd = { chartViewModel.toggleMacd() },
                                onGenerateForecast = { chartViewModel.generateAiForecast() },
                                onToggleWatchlist = { displayName, sector ->
                                    portfolioViewModel.toggleWatchlist(symbol, displayName, sector)
                                },
                                onCreateAlert = { sym, displayName, cond, target, note ->
                                    portfolioViewModel.createAlert(sym, displayName, cond, target, note)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
