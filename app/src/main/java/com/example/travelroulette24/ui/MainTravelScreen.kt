package com.example.travelroulette24.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.travelroulette24.MainActivity
import com.example.travelroulette24.PreferenceHelper
import com.example.travelroulette24.R
import com.example.travelroulette24.data.PriceAlertManager
import com.example.travelroulette24.data.SavedTripsManager
import com.example.travelroulette24.data.byok.ApiCredentialsManager
import com.example.travelroulette24.data.byok.ApiQuotaGovernor
import com.example.travelroulette24.data.byok.ByokTravelService
import com.example.travelroulette24.engine.TravelIntelligenceEngine
import com.example.travelroulette24.festive.HolidayCalendarService
import com.example.travelroulette24.location.LocalLocationHubResolver
import com.example.travelroulette24.utils.CurrencyHelper
import com.example.travelroulette24.utils.DealNotificationDispatcher
import com.example.travelroulette24.workers.DealAlertScheduler

@Composable
fun MainTravelScreen(
    viewModel: TravelViewModel,
    locationResolver: LocalLocationHubResolver,
    credentialsManager: ApiCredentialsManager,
    quotaGovernor: ApiQuotaGovernor? = null,
    byokTravelService: ByokTravelService? = null,
    savedTripsManager: SavedTripsManager,
    priceAlertManager: PriceAlertManager,
    onRequestLocationRefresh: () -> Unit = {}
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* handled */ }
    var hasLocationPermissionState by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermissionState = granted
        if (granted) onRequestLocationRefresh()
    }
    val deviceLocation by MainActivity.deviceLocationFlow.collectAsState()
    val isLocatingGps by MainActivity.isLocatingFlow.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val savedTrips by savedTripsManager.savedTripsFlow.collectAsState()
    val alertConfig by priceAlertManager.configFlow.collectAsState()
    val originFallback = stringResource(R.string.origin_fallback)

    val initialSystemOrigin = remember {
        deviceLocation ?: locationResolver.resolveSystemDefaultOrigin().let { (c, lat, lon) ->
            MainActivity.DeviceLocationState(
                city = c,
                hubs = locationResolver.findNearestHubs(lat, lon, maxRadiusKm = credentialsManager.searchRadiusKm.toDouble()),
                lat = lat,
                lon = lon,
                isRealGps = false
            )
        }
    }

    var city by remember { mutableStateOf(initialSystemOrigin.city) }
    var hubs by remember { mutableStateOf(initialSystemOrigin.hubs) }
    var currentCoords by remember { mutableStateOf(Pair(initialSystemOrigin.lat, initialSystemOrigin.lon)) }
    var selectedItemForHub by remember { mutableStateOf<TravelIntelligenceEngine.ResultItem?>(null) }
    var showSettingsScreen by remember { mutableStateOf(false) }
    var showSavedTripsDialog by remember { mutableStateOf(false) }
    var showPriceAlertDialog by remember { mutableStateOf(false) }
    var showFavoriteTripDialog by remember { mutableStateOf(false) }
    var onlyDealsFilter by remember { mutableStateOf(false) }
    var opportunitySearchQuery by remember { mutableStateOf("") }
    val budgetActive = uiState.budget?.enabled == true
    val budgetAmountEur = uiState.budget?.maxPerTrip ?: 100.0
    var stayRange by remember { mutableStateOf(24f..72f) }
    var showApiWizardMain by remember { mutableStateOf(false) }
    var isRouletteWheelSpinning by remember { mutableStateOf(false) }
    var spinEpoch by remember { mutableIntStateOf(0) }
    var highlightedDestinationItem by remember { mutableStateOf<TravelIntelligenceEngine.ResultItem?>(null) }
    var isRealModeState by remember { mutableStateOf(credentialsManager.isRealMode) }
    var showLuggageDialog by remember { mutableStateOf(false) }
    var showUserManualDialog by remember { mutableStateOf(false) }
    var showTutorialDialog by remember { mutableStateOf(!PreferenceHelper.isTutorialCompleted()) }
    var filtersExpanded by remember { mutableStateOf(false) }
    val favoriteDestinations by PreferenceHelper.favoriteDestinationsFlow.collectAsState()
    val monitoringMode by PreferenceHelper.backgroundMonitoringModeFlow.collectAsState()
    val furtiveStartedAtMs by PreferenceHelper.furtiveStartedAtMsFlow.collectAsState()
    val festiveModeEnabled by PreferenceHelper.festiveModeEnabledFlow.collectAsState()
    val festiveCountryCode by PreferenceHelper.festiveCountryCodeFlow.collectAsState()
    val festiveCountryName by PreferenceHelper.festiveCountryNameFlow.collectAsState()
    val activeFestiveBridge by PreferenceHelper.currentFestiveWindowFlow.collectAsState()
    val festiveIsolatedHint by PreferenceHelper.festiveIsolatedHintFlow.collectAsState()
    val festiveCadence by PreferenceHelper.festiveBridgeCadenceFlow.collectAsState()
    val festiveScope by PreferenceHelper.festiveSearchScopeFlow.collectAsState()
    val personalDaysOff by PreferenceHelper.personalDaysOffFlow.collectAsState()
    val showFurtive12hReminder = PreferenceHelper.hasFurtive12hElapsed(
        mode = monitoringMode,
        startedAtMs = furtiveStartedAtMs
    )

    LaunchedEffect(Unit) { savedTripsManager.pruneExpiredTrips() }

    LaunchedEffect(festiveModeEnabled, currentCoords.first, currentCoords.second) {
        if (!festiveModeEnabled) {
            DealNotificationDispatcher.dismissAllFestivePrompts(context)
            return@LaunchedEffect
        }
        val snapshot = runCatching {
            HolidayCalendarService.syncForCoordinates(
                context = context,
                latitude = currentCoords.first,
                longitude = currentCoords.second
            )
        }.getOrNull()
        DealAlertScheduler.syncSchedule(context)
        val bridge = snapshot?.nextBridge
        if (bridge != null) {
            if (PreferenceHelper.shouldPromptFestiveCadence(bridge.id)) {
                DealNotificationDispatcher.notifyFestiveBridgeCadencePrompt(context, bridge)
                PreferenceHelper.markFestiveCadencePrompted(bridge.id)
            }
            if (PreferenceHelper.shouldPromptFestiveScope(bridge.id)) {
                DealNotificationDispatcher.notifyFestiveSearchScopePrompt(context, bridge)
                PreferenceHelper.markFestiveScopePrompted(bridge.id)
            }
        }
    }

    LaunchedEffect(personalDaysOff, festiveModeEnabled) {
        if (festiveModeEnabled) {
            HolidayCalendarService.evaluateFromCache(context)
            DealAlertScheduler.syncSchedule(context)
        }
    }

    val currencyCode = uiState.currency
    val currencyRate = uiState.currencyRate
    val currencySymbol = CurrencyHelper.symbolFor(currencyCode)
    val budgetAmountDisplay = CurrencyHelper.convertAmount(budgetAmountEur, currencyRate)

    val matchingDeals = remember(uiState.displayResults, alertConfig, favoriteDestinations, uiState.historicalLowByHub) {
        priceAlertManager.getMatchingDeals(
            results = uiState.displayResults,
            config = alertConfig,
            favoriteDestinations = favoriteDestinations,
            historicalLowByHub = uiState.historicalLowByHub
        )
    }

    val wishlistDeals = remember(uiState.displayResults, favoriteDestinations, uiState.budget, uiState.historicalLowByHub) {
        DealNotificationDispatcher.findLatentWishlistDeals(
            results = uiState.displayResults,
            favoriteDestinations = favoriteDestinations,
            budget = uiState.budget,
            historicalLowByHub = uiState.historicalLowByHub,
            tolerancePercent = PreferenceHelper.getFavoriteTolerancePercent()
        )
    }

    val handleToggleDesiredHub: (String) -> Unit = { destHub ->
        val result = PreferenceHelper.toggleDesiredDestination(destHub)
        DealAlertScheduler.syncSchedule(context)
        if (result == PreferenceHelper.WishlistToggleResult.ADDED &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (result == PreferenceHelper.WishlistToggleResult.LIMIT_REACHED) {
            showFavoriteTripDialog = true
        }
    }

    LaunchedEffect(wishlistDeals, matchingDeals, favoriteDestinations, alertConfig.isEnabled, uiState.isLoading, isRouletteWheelSpinning, currencyCode, currencyRate) {
        if (!uiState.isLoading && !isRouletteWheelSpinning && favoriteDestinations.isNotEmpty()) {
            val desiredRadarDeals = if (alertConfig.isEnabled) {
                DealNotificationDispatcher.filterDealsToDesiredDestinations(
                    deals = matchingDeals,
                    favoriteDestinations = favoriteDestinations
                )
            } else {
                emptyList()
            }
            if (wishlistDeals.isNotEmpty() || desiredRadarDeals.isNotEmpty()) {
                DealNotificationDispatcher.notifyIfNeeded(
                    context = context,
                    wishlistDeals = wishlistDeals,
                    radarDeals = desiredRadarDeals,
                    currencyCode = currencyCode,
                    currencyRate = currencyRate
                )
            }
        }
    }

    LaunchedEffect(deviceLocation) {
        val loc = deviceLocation
        if (loc != null) {
            city = loc.city
            hubs = loc.hubs
            currentCoords = Pair(loc.lat, loc.lon)
            viewModel.loadTop20WithCoordinates(loc.lat, loc.lon)
        } else if (uiState.results.isEmpty() && !uiState.isLoading) {
            viewModel.loadTop20WithCoordinates(currentCoords.first, currentCoords.second)
        }
    }

    val activeWinnerForEffect = if (!isRouletteWheelSpinning && !uiState.isLoading) {
        highlightedDestinationItem ?: uiState.displayResults.firstOrNull()
    } else null
    LaunchedEffect(activeWinnerForEffect?.destinationHub, uiState.isRealMode) {
        viewModel.loadWinnerIntelligence(activeWinnerForEffect)
    }

    LaunchedEffect(uiState.displayResults) {
        val current = highlightedDestinationItem
        if (current != null && uiState.displayResults.none {
                it.destinationHub == current.destinationHub &&
                    it.originHub == current.originHub &&
                    it.mode == current.mode
            }
        ) {
            highlightedDestinationItem = null
        }
    }

    LaunchedEffect(uiState.isLoading, uiState.displayResults.size, uiState.error) {
        if (!uiState.isLoading && (uiState.displayResults.isEmpty() || uiState.error != null)) {
            isRouletteWheelSpinning = false
        }
    }

    if (showSettingsScreen) {
        SettingsScreen(
            credentialsManager = credentialsManager,
            quotaGovernor = quotaGovernor,
            byokTravelService = byokTravelService,
            onBack = {
                isRealModeState = credentialsManager.isRealMode
                viewModel.syncPreferencesFromCredentials()
                hubs = locationResolver.findNearestHubs(currentCoords.first, currentCoords.second, maxRadiusKm = credentialsManager.searchRadiusKm.toDouble())
                showSettingsScreen = false
                DealAlertScheduler.syncSchedule(context)
                viewModel.loadTop20WithCoordinates(currentCoords.first, currentCoords.second)
                val nowHasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                hasLocationPermissionState = nowHasPerm
                if (nowHasPerm) onRequestLocationRefresh()
            },
            onSaved = {
                isRealModeState = credentialsManager.isRealMode
                viewModel.syncPreferencesFromCredentials()
                hubs = locationResolver.findNearestHubs(currentCoords.first, currentCoords.second, maxRadiusKm = credentialsManager.searchRadiusKm.toDouble())
                highlightedDestinationItem = null
                DealAlertScheduler.syncSchedule(context)
                viewModel.loadTop20WithCoordinates(currentCoords.first, currentCoords.second)
            }
        )
        return
    }

    val handleChainTravel: (String) -> Unit = { destinationHub ->
        val destCoords = HubCoordinates.getCoordinates(destinationHub)
        val destCity = HubCoordinates.getCity(destinationHub)
        currentCoords = destCoords
        city = destCity
        hubs = locationResolver.findNearestHubs(destCoords.first, destCoords.second, maxRadiusKm = credentialsManager.searchRadiusKm.toDouble())
        viewModel.chainTravel(destCity, destCoords.first, destCoords.second, originFallback)
    }
    val handleSetRealMode: (Boolean) -> Unit = { real ->
        isRealModeState = real
        credentialsManager.isRealMode = real
        highlightedDestinationItem = null
        DealAlertScheduler.syncSchedule(context)
        viewModel.syncPreferencesFromCredentials()
        viewModel.loadTop20WithCoordinates(currentCoords.first, currentCoords.second)
    }
    val refreshWithCurrentFilters: (String, Int, Int, Boolean) -> Unit = { modeParam, paxParam, windowParam, forceFresh ->
        viewModel.loadTop20WithCoordinates(
            latitude = currentCoords.first,
            longitude = currentCoords.second,
            mode = modeParam,
            passengers = paxParam,
            stayMinHours = stayRange.start.toInt(),
            stayMaxHours = stayRange.endInclusive.toInt(),
            departureWindowHours = windowParam,
            forceFresh = forceFresh,
            weekendMode = viewModel.uiState.value.weekendMode
        )
    }
    val forceRefreshSearch: () -> Unit = {
        isRouletteWheelSpinning = false
        highlightedDestinationItem = null
        refreshWithCurrentFilters(uiState.mode, uiState.passengers, uiState.departureWindowHours, true)
    }
    val triggerSpinSearch: () -> Unit = {
        highlightedDestinationItem = null
        isRouletteWheelSpinning = true
        spinEpoch++
        refreshWithCurrentFilters(uiState.mode, uiState.passengers, uiState.departureWindowHours, true)
    }
    val currentWinner = highlightedDestinationItem ?: uiState.displayResults.firstOrNull()

    val controlsBlock: @Composable () -> Unit = {
        OriginHubsCard(
            displayCity = uiState.originCity ?: city,
            isRealGps = deviceLocation?.isRealGps,
            isLocatingGps = isLocatingGps,
            hasLocationPermission = hasLocationPermissionState,
            onRefreshLocationClick = {
                if (hasLocationPermissionState) {
                    onRequestLocationRefresh()
                } else {
                    gpsPermissionLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                }
            },
            hubs = hubs,
            excludedOriginHubs = uiState.excludedOriginHubs,
            onToggleOriginHub = { code, list ->
                if (viewModel.toggleAmbiguousOriginHub(code, list)) forceRefreshSearch()
            },
            chainHistory = uiState.chainHistory
        )
        RouletteConfigCard(
            filtersExpanded = filtersExpanded,
            onToggleExpanded = { filtersExpanded = !filtersExpanded },
            mode = uiState.mode,
            onSelectMode = { selectedMode ->
                viewModel.setMode(selectedMode)
                refreshWithCurrentFilters(selectedMode, uiState.passengers, uiState.departureWindowHours, true)
            },
            stayRange = stayRange,
            onStayRangeChange = { stayRange = it },
            onStayRangeFinished = {
                viewModel.setStayDuration(stayRange.start.toInt(), stayRange.endInclusive.toInt())
                refreshWithCurrentFilters(uiState.mode, uiState.passengers, uiState.departureWindowHours, true)
            },
            passengers = uiState.passengers,
            onSelectPassengers = { count ->
                viewModel.setPassengers(count)
                refreshWithCurrentFilters(uiState.mode, count, uiState.departureWindowHours, true)
            },
            departureWindowHours = uiState.departureWindowHours,
            onSelectDepartureWindow = { hours ->
                viewModel.setDepartureWindowHours(hours)
                refreshWithCurrentFilters(uiState.mode, uiState.passengers, hours, true)
            },
            selectedTransportModes = uiState.selectedTransportModes,
            budget = uiState.budget,
            currencyRate = currencyRate,
            currencySymbol = currencySymbol,
            onBudgetChange = { newBudget -> viewModel.setBudget(newBudget) },
            minDistanceVetoEnabled = uiState.minDistanceVetoEnabled,
            minDistanceKm = uiState.minDistanceKm,
            hasHistoricalCoverageForMinKm = uiState.hasHistoricalCoverageForMinKm,
            onMinDistanceVetoChange = { enabled, km -> viewModel.setMinDistanceVeto(enabled, km) },
            weekendMode = uiState.weekendMode,
            isWeekendModeAvailable = uiState.isWeekendModeAvailable,
            onToggleWeekendMode = { enabled ->
                if (viewModel.setWeekendMode(enabled) || !enabled) {
                    refreshWithCurrentFilters(
                        viewModel.uiState.value.mode,
                        uiState.passengers,
                        uiState.departureWindowHours,
                        true
                    )
                }
            }
        )
        QuickStrategyBar(
            selectedSortOption = uiState.sortOption,
            onSelectSortOption = { viewModel.setSortOption(it) },
            budgetActive = budgetActive,
            budgetAmountDisplay = budgetAmountDisplay,
            currencySymbol = currencySymbol
        )
        RouletteWheelActionSection(
            items = uiState.displayResults,
            isLoading = uiState.isLoading,
            isSpinningState = isRouletteWheelSpinning,
            spinEpoch = spinEpoch,
            activeTransportIcon = uiState.activeTransportIcon,
            currencyCode = currencyCode,
            currencyRate = currencyRate,
            onSpinFinished = { selectedWinner ->
                isRouletteWheelSpinning = false
                highlightedDestinationItem = selectedWinner
            },
            onSpinClick = triggerSpinSearch
        )
    }

    val winnerBlock: @Composable (TravelIntelligenceEngine.ResultItem) -> Unit = { winner ->
        val winnerHistLow = uiState.historicalLowByHub[winner.destinationHub.uppercase()]
            ?: uiState.historicalLowByHub[HubCoordinates.getCity(winner.destinationHub).uppercase()]
        WinningRecommendationCard(
            item = winner,
            budget = uiState.budget,
            currencyCode = currencyCode,
            currencyRate = currencyRate,
            isRealMode = uiState.isRealMode,
            liveWeather = uiState.winningLiveWeather,
            attractions = uiState.winningAttractions,
            aiItinerary = uiState.winningItinerary,
            isLoadingItinerary = uiState.isLoadingItinerary,
            hasGeminiKey = credentialsManager.hasGemini(),
            destinationPhoto = uiState.winningPhoto,
            liveFlightRadar = uiState.winningFlightRadar,
            historicalLowEur = winnerHistLow,
            isBestValue = (uiState.bestValueItem == winner),
            onGenerateItinerary = { viewModel.generateAiItinerary(winner) },
            isSaved = savedTripsManager.isSaved(winner),
            onToggleSave = { savedTripsManager.toggleSave(winner) },
            isDesired = PreferenceHelper.isDestinationDesired(winner.destinationHub, favoriteDestinations),
            onToggleDesired = { handleToggleDesiredHub(winner.destinationHub) },
            onBook = { deepLink -> context.startActivity(Intent(Intent.ACTION_VIEW, deepLink.toUri())) },
            onChainTravel = handleChainTravel,
            onInviteFriends = { selectedItemForHub = it },
            onSpinAgain = triggerSpinSearch,
            onOpenLuggageChecklist = { showLuggageDialog = true },
            modifier = Modifier.padding(bottom = 4.dp)
        )
    }

    Scaffold(
        topBar = {
            MainTopBar(
                activeTransportIcon = uiState.activeTransportIcon,
                selectedTransportModes = uiState.selectedTransportModes,
                onToggleTransportMode = { mode ->
                    viewModel.toggleTransportMode(mode)
                    refreshWithCurrentFilters(uiState.mode, uiState.passengers, uiState.departureWindowHours, true)
                },
                isRealMode = isRealModeState,
                onToggleRealMode = { handleSetRealMode(!isRealModeState) },
                wishlistMatchCount = wishlistDeals.size,
                wishlistTotalCount = favoriteDestinations.size,
                onOpenWishlist = { showFavoriteTripDialog = true },
                savedTripsCount = savedTrips.size,
                onOpenSavedTrips = {
                    savedTripsManager.pruneExpiredTrips()
                    showSavedTripsDialog = true
                },
                isRadarEnabled = alertConfig.isEnabled,
                radarMatchCount = matchingDeals.size,
                onOpenPriceAlert = { showPriceAlertDialog = true },
                onOpenLuggage = { showLuggageDialog = true },
                onOpenApiWizard = { showApiWizardMain = true },
                onOpenTutorial = { showTutorialDialog = true },
                onOpenManual = { showUserManualDialog = true },
                onOpenSettings = { showSettingsScreen = true }
            )
        }
    ) { innerPadding ->
        MainTravelAdaptiveBody(
            innerPadding = innerPadding,
            uiState = uiState,
            currentWinner = currentWinner,
            isRouletteWheelSpinning = isRouletteWheelSpinning,
            alertConfig = alertConfig,
            priceAlertManager = priceAlertManager,
            savedTripsManager = savedTripsManager,
            favoriteDestinations = favoriteDestinations,
            wishlistDeals = wishlistDeals,
            matchingDeals = matchingDeals,
            currencyCode = currencyCode,
            currencyRate = currencyRate,
            currencySymbol = currencySymbol,
            onlyDealsFilter = onlyDealsFilter,
            onToggleOnlyDeals = { onlyDealsFilter = !onlyDealsFilter },
            opportunitySearchQuery = opportunitySearchQuery,
            onOpportunitySearchQueryChange = { opportunitySearchQuery = it },
            onRefreshFares = forceRefreshSearch,
            onEnableAllTransports = {
                viewModel.setTransportModes(TravelViewModel.ALL_TRANSPORT_MODES)
                forceRefreshSearch()
            },
            onOpenWishlist = { showFavoriteTripDialog = true },
            onOpenWizard = { showApiWizardMain = true },
            onSwitchToDemo = { handleSetRealMode(false) },
            onRetry = { viewModel.loadTop20WithCoordinates(currentCoords.first, currentCoords.second) },
            onToggleDesiredHub = handleToggleDesiredHub,
            onChainTravel = handleChainTravel,
            onInviteFriends = { selectedItemForHub = it },
            onInspectOnWinner = { resultItem ->
                highlightedDestinationItem = resultItem
                viewModel.loadWinnerIntelligence(resultItem)
            },
            showFurtive12hReminder = showFurtive12hReminder,
            onSwitchToPassiveMode = {
                PreferenceHelper.setBackgroundMonitoringMode(PreferenceHelper.BackgroundMonitoringMode.PASSIVE)
                DealAlertScheduler.syncSchedule(context)
                DealNotificationDispatcher.dismissFurtive12hReminder(context)
            },
            onSnoozeFurtive12h = {
                PreferenceHelper.snoozeFurtive12hReminder()
                DealNotificationDispatcher.dismissFurtive12hReminder(context)
            },
            festiveModeEnabled = festiveModeEnabled,
            festiveCountryLabel = buildFestiveCountryLabel(festiveCountryCode, festiveCountryName),
            monitoringMode = monitoringMode,
            activeFestiveBridge = activeFestiveBridge,
            festiveIsolatedHint = festiveIsolatedHint,
            festiveCadence = festiveCadence,
            festiveScope = festiveScope,
            onSelectFestiveCadence = { cadence ->
                PreferenceHelper.setFestiveBridgeCadence(cadence)
                DealNotificationDispatcher.dismissFestiveCadencePrompt(context)
                DealAlertScheduler.syncSchedule(context)
            },
            onSelectFestiveScope = { scope ->
                PreferenceHelper.setFestiveSearchScope(scope)
                DealNotificationDispatcher.dismissFestiveScopePrompt(context)
                DealAlertScheduler.syncSchedule(context)
            },
            onAddFestiveSuggestedDay = { dateIso ->
                PreferenceHelper.addPersonalDayOff(dateIso)
                HolidayCalendarService.evaluateFromCache(context)
                DealAlertScheduler.syncSchedule(context)
            },
            controlsBlock = controlsBlock,
            winnerBlock = winnerBlock
        )
    }

    MainDialogsHost(
        showSavedTripsDialog = showSavedTripsDialog,
        onDismissSavedTrips = { showSavedTripsDialog = false },
        savedTrips = savedTrips,
        savedTripsManager = savedTripsManager,
        showPriceAlertDialog = showPriceAlertDialog,
        onDismissPriceAlert = { showPriceAlertDialog = false },
        alertConfig = alertConfig,
        priceAlertManager = priceAlertManager,
        onRequestNotificationPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        selectedItemForHub = selectedItemForHub,
        onDismissTripHub = { selectedItemForHub = null },
        originCity = uiState.originCity ?: city,
        hubs = hubs,
        isRealMode = uiState.isRealMode,
        credentialsManager = credentialsManager,
        currencyCode = currencyCode,
        currencyRate = currencyRate,
        showApiWizardMain = showApiWizardMain,
        onDismissApiWizard = { showApiWizardMain = false },
        onApiWizardCompleted = {
            showApiWizardMain = false
            isRealModeState = credentialsManager.isRealMode
            highlightedDestinationItem = null
            DealAlertScheduler.syncSchedule(context)
            viewModel.syncPreferencesFromCredentials()
            viewModel.loadTop20WithCoordinates(currentCoords.first, currentCoords.second)
        },
        showLuggageDialog = showLuggageDialog,
        onDismissLuggage = { showLuggageDialog = false },
        luggageDestinationCity = highlightedDestinationItem?.destinationHub?.let { HubCoordinates.getCity(it) }
            ?: uiState.displayResults.firstOrNull()?.let { HubCoordinates.getCity(it.destinationHub) },
        winningLiveWeather = uiState.winningLiveWeather,
        showUserManualDialog = showUserManualDialog,
        onDismissUserManual = { showUserManualDialog = false },
        onOpenWizardFromManual = { showApiWizardMain = true },
        showTutorialDialog = showTutorialDialog,
        onDismissTutorial = {
            showTutorialDialog = false
            PreferenceHelper.setTutorialCompleted(true)
        },
        onOpenTutorial = { showTutorialDialog = true },
        showFavoriteTripDialog = showFavoriteTripDialog,
        onDismissFavoriteTrip = { showFavoriteTripDialog = false },
        onOpenFavoriteTrip = { showFavoriteTripDialog = true },
        favoriteDestinations = favoriteDestinations,
        allResults = uiState.displayResults,
        historicalLowByHub = uiState.historicalLowByHub,
        onRefreshFavoriteSearch = { refreshWithCurrentFilters(uiState.mode, uiState.passengers, uiState.departureWindowHours, true) },
        onBookFavoriteOffer = { deepLink -> context.startActivity(Intent(Intent.ACTION_VIEW, deepLink.toUri())) }
    )
}
