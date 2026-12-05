package com.example.travelroulette24.workers

import android.content.Context
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.travelroulette24.PreferenceHelper
import com.example.travelroulette24.PreferenceHelper.BackgroundMonitoringMode
import com.example.travelroulette24.PreferenceHelper.FestiveSearchScope
import com.example.travelroulette24.PreferenceHelper.FurtiveSearchFocus
import com.example.travelroulette24.budget.BudgetGuardian
import com.example.travelroulette24.data.FavoritePriceHistoryDb
import com.example.travelroulette24.data.PriceAlertManager
import com.example.travelroulette24.data.TravelRepository
import com.example.travelroulette24.data.byok.ApiCredentialsManager
import com.example.travelroulette24.data.byok.ApiQuotaGovernor
import com.example.travelroulette24.data.byok.ByokTravelService
import com.example.travelroulette24.engine.TravelIntelligenceEngine
import com.example.travelroulette24.festive.HolidayCalendarService
import com.example.travelroulette24.location.LocalLocationHubResolver
import com.example.travelroulette24.utils.CurrencyHelper
import com.example.travelroulette24.utils.DealNotificationDispatcher
import kotlinx.serialization.json.Json
import java.time.Instant

/**
 * Periodic background worker combining:
 * - [BackgroundMonitoringMode.PASSIVE] (6h): scans ❤️ desired destinations while protecting battery.
 * - [BackgroundMonitoringMode.FURTIVE] (15m): scans urgently for km-per-money (in/outside budget) or ❤️ wishlist, with 12h reminder.
 * - Combinable Festive Layer (`festiveModeEnabled`): syncs local country holidays (detecting country switches),
 *   detects qualifying 3+ day bridges (including personal days off), asks the user via interactive notifications
 *   about bridge cadence (keep 6h vs accelerate 15m) and getaway scope (❤️ vs km/money), and hunts matching bridge offers.
 */
class BackgroundDealAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private class WorkerBudgetStorage(context: Context) : BudgetGuardian.BudgetStorage {
        private val prefs = context.getSharedPreferences("travel_budget_prefs", Context.MODE_PRIVATE)
        override fun load(): String? = prefs.getString("budget_json", null)
        override fun save(json: String) {
            prefs.edit { putString("budget_json", json) }
        }
    }

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        PreferenceHelper.init(ctx)

        val favorites = PreferenceHelper.getFavoriteDestinations()
        val monitoringMode = PreferenceHelper.getBackgroundMonitoringMode()
        val furtiveFocus = PreferenceHelper.getFurtiveSearchFocus()
        val festiveEnabled = PreferenceHelper.isFestiveModeEnabled()

        val requiresWishlist = when (monitoringMode) {
            BackgroundMonitoringMode.PASSIVE -> !festiveEnabled
            BackgroundMonitoringMode.FURTIVE ->
                furtiveFocus == FurtiveSearchFocus.WISHLIST_ONLY && !festiveEnabled
        }

        if (requiresWishlist && favorites.isEmpty()) {
            DealAlertScheduler.syncSchedule(ctx)
            return Result.success()
        }

        if (PreferenceHelper.shouldTriggerFurtive12hReminder()) {
            DealNotificationDispatcher.notifyFurtive12hReminder(ctx)
            PreferenceHelper.setFurtive12hReminderSent(true)
        }

        val priceAlertManager = PriceAlertManager.getInstance(ctx)
        val alertConfig = priceAlertManager.configFlow.value
        val credentialsManager = ApiCredentialsManager(ctx)
        val quotaGovernor = ApiQuotaGovernor(ctx)
        val byokService = ByokTravelService(credentialsManager, quotaGovernor)
        val priceHistoryDb = FavoritePriceHistoryDb(ctx)
        val locationResolver = LocalLocationHubResolver(ctx)
        val budgetController = BudgetGuardian.BudgetController(WorkerBudgetStorage(ctx))

        return try {
            val (_, lat, lon) = PreferenceHelper.getLastKnownOrigin()
                ?: locationResolver.resolveSystemDefaultOrigin()

            val festiveSnapshot = if (festiveEnabled) {
                runCatching { HolidayCalendarService.syncForCoordinates(ctx, lat, lon) }.getOrNull()
            } else {
                null
            }
            val activeBridge = festiveSnapshot?.nextBridge
            PreferenceHelper.setFestiveIsolatedHint(festiveSnapshot?.isolatedHint)

            if (festiveEnabled && activeBridge != null) {
                if (PreferenceHelper.shouldPromptFestiveCadence(activeBridge.id)) {
                    DealNotificationDispatcher.notifyFestiveBridgeCadencePrompt(ctx, activeBridge)
                    PreferenceHelper.markFestiveCadencePrompted(activeBridge.id)
                }
                if (PreferenceHelper.shouldPromptFestiveScope(activeBridge.id)) {
                    DealNotificationDispatcher.notifyFestiveSearchScopePrompt(ctx, activeBridge)
                    PreferenceHelper.markFestiveScopePrompted(activeBridge.id)
                }
            }

            if (credentialsManager.isRealMode && !credentialsManager.hasAnyLiveSource()) {
                return Result.success()
            }

            val repository = TravelRepository(
                localResolver = locationResolver,
                byokService = byokService,
                priceHistoryDb = priceHistoryDb
            )

            val budget = budgetController.getBudget()
            val festiveScope = PreferenceHelper.getFestiveSearchScope()

            val allowOutsideBudget = (monitoringMode == BackgroundMonitoringMode.FURTIVE &&
                furtiveFocus == FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED) ||
                (festiveEnabled && activeBridge != null && festiveScope == FestiveSearchScope.MAX_KM_PER_MONEY_UNLIMITED)

            val (stayMin, stayMax) = activeBridge?.staysHoursEstimate() ?: (24 to 72)
            val effectiveDepartureWindow = if (festiveEnabled && activeBridge != null) {
                maxOf(PreferenceHelper.getDepartureWindowHours(), 72)
            } else {
                PreferenceHelper.getDepartureWindowHours()
            }

            val inputJson = repository.buildEngineInputFromCoordinates(
                latitude = lat,
                longitude = lon,
                mode = PreferenceHelper.getTravelMode(),
                passengers = PreferenceHelper.getPassengers(),
                stayMinHours = stayMin,
                stayMaxHours = stayMax,
                departureWindowHours = effectiveDepartureWindow,
                budget = if (allowOutsideBudget) null else budget,
                allowedModes = PreferenceHelper.getSelectedTransportModes()
            )

            val outputJson = repository.generateTop20(inputJson, Instant.now())
            val output = WORKER_JSON
                .decodeFromString(TravelIntelligenceEngine.EngineOutput.serializer(), outputJson)

            val results = output.results
            val updatedHistory = if (results.isNotEmpty()) {
                priceHistoryDb.recordObservedOffers(results.map { it.destinationHub to it.price })
            } else {
                priceHistoryDb.getAllHistory()
            }
            val historicalLowByHub = updatedHistory.mapValues { it.value.lowestPrice }

            val wishlistDeals = if (favorites.isNotEmpty()) {
                DealNotificationDispatcher.findLatentWishlistDeals(
                    results = results,
                    favoriteDestinations = favorites,
                    budget = budget,
                    historicalLowByHub = historicalLowByHub,
                    tolerancePercent = PreferenceHelper.getFavoriteTolerancePercent()
                )
            } else {
                emptyList()
            }

            val desiredRadarDeals = if (favorites.isNotEmpty() && alertConfig.isEnabled) {
                DealNotificationDispatcher.filterDealsToDesiredDestinations(
                    deals = priceAlertManager.getMatchingDeals(
                        results = results,
                        config = alertConfig,
                        favoriteDestinations = favorites,
                        historicalLowByHub = historicalLowByHub
                    ),
                    favoriteDestinations = favorites
                )
            } else {
                emptyList()
            }

            val furtiveKmDeals = if (monitoringMode == BackgroundMonitoringMode.FURTIVE &&
                furtiveFocus != FurtiveSearchFocus.WISHLIST_ONLY
            ) {
                DealNotificationDispatcher.findFurtiveKmValueDeals(
                    results = results,
                    focus = furtiveFocus,
                    budget = budget,
                    fallbackMaxPriceEur = if (alertConfig.isEnabled) alertConfig.maxPriceEur.toDouble() else null
                )
            } else {
                emptyList()
            }

            val festiveKmFocus = when (festiveScope) {
                FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET -> FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET
                FestiveSearchScope.MAX_KM_PER_MONEY_UNLIMITED -> FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED
                FestiveSearchScope.WISHLIST_ONLY, FestiveSearchScope.UNDECIDED -> null
            }
            val festiveKmDeals = if (festiveEnabled && activeBridge != null && festiveKmFocus != null) {
                DealNotificationDispatcher.findFurtiveKmValueDeals(
                    results = results,
                    focus = festiveKmFocus,
                    budget = budget,
                    fallbackMaxPriceEur = if (alertConfig.isEnabled) alertConfig.maxPriceEur.toDouble() else null
                )
            } else {
                emptyList()
            }

            if (wishlistDeals.isNotEmpty() || desiredRadarDeals.isNotEmpty() ||
                furtiveKmDeals.isNotEmpty() || festiveKmDeals.isNotEmpty()
            ) {
                val currency = credentialsManager.currency
                val rate = if (credentialsManager.isRealMode && currency != CurrencyHelper.EUR) {
                    byokService.fetchCurrencyRate(currency)
                } else {
                    CurrencyHelper.fallbackRateFromEur(currency)
                }
                if (wishlistDeals.isNotEmpty() || desiredRadarDeals.isNotEmpty() || furtiveKmDeals.isNotEmpty()) {
                    DealNotificationDispatcher.notifyIfNeeded(
                        context = ctx,
                        wishlistDeals = wishlistDeals,
                        radarDeals = desiredRadarDeals,
                        currencyCode = currency,
                        currencyRate = rate,
                        furtiveKmDeals = furtiveKmDeals,
                        furtiveFocus = furtiveFocus
                    )
                }
                if (festiveKmDeals.isNotEmpty() && activeBridge != null) {
                    DealNotificationDispatcher.notifyFestiveDealIfNeeded(
                        context = ctx,
                        deals = festiveKmDeals,
                        window = activeBridge,
                        scope = festiveScope,
                        currencyCode = currency,
                        currencyRate = rate
                    )
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private val WORKER_JSON = Json { ignoreUnknownKeys = true }
    }
}
