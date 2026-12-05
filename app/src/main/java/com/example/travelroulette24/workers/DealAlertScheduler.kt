package com.example.travelroulette24.workers

import android.content.Context
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.travelroulette24.PreferenceHelper
import com.example.travelroulette24.PreferenceHelper.BackgroundMonitoringMode
import com.example.travelroulette24.PreferenceHelper.FestiveBridgeCadence
import com.example.travelroulette24.PreferenceHelper.FestiveSearchScope
import com.example.travelroulette24.PreferenceHelper.FurtiveSearchFocus
import com.example.travelroulette24.data.byok.ApiCredentialsManager
import java.util.concurrent.TimeUnit

/**
 * Schedules or cancels the periodic WorkManager check:
 * - [BackgroundMonitoringMode.PASSIVE] (6h): runs when ❤️ desired destinations exist, or when combinable Festive Mode is enabled.
 *   If Festive Mode + Passive sees a qualifying holiday bridge and user chose [FestiveBridgeCadence.ACCELERATE_15M], temporarily boosts to 15m.
 * - [BackgroundMonitoringMode.FURTIVE] (15m): runs even without a wishlist when hunting best km/money (or when Festive Mode is enabled),
 *   or requires ❤️ desired destinations when set strictly to [FurtiveSearchFocus.WISHLIST_ONLY] without Festive Mode.
 */
object DealAlertScheduler {

    private const val UNIQUE_WORK_NAME = "travel_roulette_background_deal_radar"
    private const val SCHEDULER_PREFS = "travel_roulette_scheduler_meta"
    private const val KEY_LAST_SIGNATURE = "last_work_signature"

    internal data class SchedulePlan(
        val shouldRun: Boolean,
        val intervalMinutes: Long,
        val initialDelayMinutes: Long,
        val requiresBatteryNotLow: Boolean
    )

    internal fun buildSchedulePlan(
        favoriteDestinations: List<String>,
        mode: BackgroundMonitoringMode,
        furtiveFocus: FurtiveSearchFocus = FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET,
        festiveModeEnabled: Boolean = false,
        hasActiveFestiveBridge: Boolean = false,
        festiveCadence: FestiveBridgeCadence = FestiveBridgeCadence.UNDECIDED,
        festiveScope: FestiveSearchScope = FestiveSearchScope.UNDECIDED
    ): SchedulePlan {
        val festiveAllowsNoWishlist = festiveModeEnabled && (
            !hasActiveFestiveBridge ||
                festiveScope != FestiveSearchScope.WISHLIST_ONLY
            )

        val requiresWishlist = when (mode) {
            BackgroundMonitoringMode.PASSIVE -> !festiveModeEnabled
            BackgroundMonitoringMode.FURTIVE ->
                furtiveFocus == FurtiveSearchFocus.WISHLIST_ONLY && !festiveAllowsNoWishlist
        }

        if (requiresWishlist && favoriteDestinations.isEmpty()) {
            return SchedulePlan(
                shouldRun = false,
                intervalMinutes = 0L,
                initialDelayMinutes = 0L,
                requiresBatteryNotLow = true
            )
        }

        return when (mode) {
            BackgroundMonitoringMode.FURTIVE -> SchedulePlan(
                shouldRun = true,
                intervalMinutes = BackgroundMonitoringMode.FURTIVE.intervalMinutes,
                initialDelayMinutes = 0L,
                requiresBatteryNotLow = false
            )
            BackgroundMonitoringMode.PASSIVE -> {
                val accelerateForBridge = festiveModeEnabled &&
                    hasActiveFestiveBridge &&
                    festiveCadence == FestiveBridgeCadence.ACCELERATE_15M

                if (accelerateForBridge) {
                    SchedulePlan(
                        shouldRun = true,
                        intervalMinutes = BackgroundMonitoringMode.FURTIVE.intervalMinutes,
                        initialDelayMinutes = 0L,
                        requiresBatteryNotLow = false
                    )
                } else {
                    SchedulePlan(
                        shouldRun = true,
                        intervalMinutes = BackgroundMonitoringMode.PASSIVE.intervalMinutes,
                        initialDelayMinutes = BackgroundMonitoringMode.PASSIVE.intervalMinutes,
                        requiresBatteryNotLow = true
                    )
                }
            }
        }
    }

    fun syncSchedule(context: Context) {
        val appContext = context.applicationContext
        val workManager = runCatching { WorkManager.getInstance(appContext) }.getOrNull() ?: return
        val prefs = appContext.getSharedPreferences(SCHEDULER_PREFS, Context.MODE_PRIVATE)

        val favorites = PreferenceHelper.getFavoriteDestinations()
        val mode = PreferenceHelper.getBackgroundMonitoringMode()
        val furtiveFocus = PreferenceHelper.getFurtiveSearchFocus()
        val festiveEnabled = PreferenceHelper.isFestiveModeEnabled()
        val hasBridge = PreferenceHelper.currentFestiveWindowFlow.value != null ||
            PreferenceHelper.getFestiveActiveWindowId().isNotBlank()
        val festiveCadence = PreferenceHelper.getFestiveBridgeCadence()
        val festiveScope = PreferenceHelper.getFestiveSearchScope()

        val plan = buildSchedulePlan(
            favoriteDestinations = favorites,
            mode = mode,
            furtiveFocus = furtiveFocus,
            festiveModeEnabled = festiveEnabled,
            hasActiveFestiveBridge = hasBridge,
            festiveCadence = festiveCadence,
            festiveScope = festiveScope
        )

        if (!plan.shouldRun) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            prefs.edit { remove(KEY_LAST_SIGNATURE) }
            return
        }

        val isRealMode = runCatching {
            ApiCredentialsManager(appContext).isRealMode
        }.getOrDefault(false)

        val newSignature = "${plan.intervalMinutes}|$isRealMode|${plan.requiresBatteryNotLow}|$festiveEnabled"
        val previousSignature = prefs.getString(KEY_LAST_SIGNATURE, null)
        val policy = if (previousSignature == newSignature) {
            ExistingPeriodicWorkPolicy.KEEP
        } else {
            ExistingPeriodicWorkPolicy.UPDATE
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (isRealMode) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED)
            .setRequiresBatteryNotLow(plan.requiresBatteryNotLow)
            .build()

        val builder = PeriodicWorkRequestBuilder<BackgroundDealAlertWorker>(
            plan.intervalMinutes,
            TimeUnit.MINUTES
        ).setConstraints(constraints)

        if (plan.initialDelayMinutes > 0L) {
            builder.setInitialDelay(plan.initialDelayMinutes, TimeUnit.MINUTES)
        }

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            policy,
            builder.build()
        )
        prefs.edit { putString(KEY_LAST_SIGNATURE, newSignature) }
    }
}
