package com.example.travelroulette24.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.travelroulette24.MainActivity
import com.example.travelroulette24.PreferenceHelper
import com.example.travelroulette24.PreferenceHelper.BackgroundMonitoringMode
import com.example.travelroulette24.PreferenceHelper.FurtiveSearchFocus
import com.example.travelroulette24.festive.HolidayCalendarService
import com.example.travelroulette24.location.LocalLocationHubResolver
import com.example.travelroulette24.utils.DealNotificationDispatcher
import com.example.travelroulette24.workers.DealAlertScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun ConnectedBackgroundMonitoringModeSelector(
    selectedMode: BackgroundMonitoringMode,
    onSelectMode: (BackgroundMonitoringMode) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    furtiveStartedAtMs: Long = 0L,
    furtiveFocus: FurtiveSearchFocus = FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET,
    onSelectFurtiveFocus: (FurtiveSearchFocus) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val festiveEnabled by PreferenceHelper.festiveModeEnabledFlow.collectAsState()
    val festiveCadence by PreferenceHelper.festiveBridgeCadenceFlow.collectAsState()
    val festiveScope by PreferenceHelper.festiveSearchScopeFlow.collectAsState()
    val countryCode by PreferenceHelper.festiveCountryCodeFlow.collectAsState()
    val countryName by PreferenceHelper.festiveCountryNameFlow.collectAsState()
    val activeBridge by PreferenceHelper.currentFestiveWindowFlow.collectAsState()
    val isolatedHint by PreferenceHelper.festiveIsolatedHintFlow.collectAsState()
    val personalDaysOff by PreferenceHelper.personalDaysOffFlow.collectAsState()

    val countryLabel = buildFestiveCountryLabel(countryCode, countryName)

    BackgroundMonitoringModeSelector(
        selectedMode = selectedMode,
        onSelectMode = onSelectMode,
        modifier = modifier,
        compact = compact,
        furtiveStartedAtMs = furtiveStartedAtMs,
        furtiveFocus = furtiveFocus,
        onSelectFurtiveFocus = onSelectFurtiveFocus,
        festiveEnabled = festiveEnabled,
        onToggleFestive = { enabled ->
            PreferenceHelper.setFestiveModeEnabled(enabled)
            if (enabled) {
                triggerFestiveSyncAsync(context, scope, forceRefresh = false)
            } else {
                DealNotificationDispatcher.dismissAllFestivePrompts(context)
            }
            DealAlertScheduler.syncSchedule(context)
        },
        festiveCadence = festiveCadence,
        onSelectFestiveCadence = { cadence ->
            PreferenceHelper.setFestiveBridgeCadence(cadence)
            DealNotificationDispatcher.dismissFestiveCadencePrompt(context)
            DealAlertScheduler.syncSchedule(context)
        },
        festiveScope = festiveScope,
        onSelectFestiveScope = { selectedScope ->
            PreferenceHelper.setFestiveSearchScope(selectedScope)
            DealNotificationDispatcher.dismissFestiveScopePrompt(context)
            DealAlertScheduler.syncSchedule(context)
        },
        festiveCountryLabel = countryLabel,
        activeBridge = activeBridge,
        isolatedHint = isolatedHint,
        personalDaysOff = personalDaysOff,
        onAddPersonalDayOff = { dateIso ->
            PreferenceHelper.addPersonalDayOff(dateIso)
            HolidayCalendarService.evaluateFromCache(context)
            DealAlertScheduler.syncSchedule(context)
        },
        onRemovePersonalDayOff = { dateIso ->
            PreferenceHelper.removePersonalDayOff(dateIso)
            HolidayCalendarService.evaluateFromCache(context)
            DealAlertScheduler.syncSchedule(context)
        },
        onRefreshFestiveCountry = {
            triggerFestiveSyncAsync(context, scope, forceRefresh = true)
        }
    )
}

@Composable
internal fun ConnectedCompactBackgroundModeRow(
    selectedMode: BackgroundMonitoringMode,
    onSelectMode: (BackgroundMonitoringMode) -> Unit,
    furtiveFocus: FurtiveSearchFocus = FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET,
    onSelectFurtiveFocus: (FurtiveSearchFocus) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val festiveEnabled by PreferenceHelper.festiveModeEnabledFlow.collectAsState()
    val countryCode by PreferenceHelper.festiveCountryCodeFlow.collectAsState()
    val countryName by PreferenceHelper.festiveCountryNameFlow.collectAsState()
    val activeBridge by PreferenceHelper.currentFestiveWindowFlow.collectAsState()

    CompactBackgroundModeRow(
        selectedMode = selectedMode,
        onSelectMode = onSelectMode,
        furtiveFocus = furtiveFocus,
        onSelectFurtiveFocus = onSelectFurtiveFocus,
        festiveEnabled = festiveEnabled,
        onToggleFestive = { enabled ->
            PreferenceHelper.setFestiveModeEnabled(enabled)
            if (enabled) {
                triggerFestiveSyncAsync(context, scope, forceRefresh = false)
            } else {
                DealNotificationDispatcher.dismissAllFestivePrompts(context)
            }
            DealAlertScheduler.syncSchedule(context)
        },
        festiveCountryLabel = buildFestiveCountryLabel(countryCode, countryName),
        activeBridge = activeBridge
    )
}

internal fun buildFestiveCountryLabel(countryCode: String, countryName: String): String {
    val code = countryCode.trim()
    val name = countryName.trim()
    return when {
        code.isNotBlank() && name.isNotBlank() && !name.equals(code, ignoreCase = true) -> "$name ($code)"
        name.isNotBlank() -> name
        code.isNotBlank() -> code
        else -> ""
    }
}

internal fun triggerFestiveSyncAsync(
    context: Context,
    scope: CoroutineScope,
    forceRefresh: Boolean
) {
    val appContext = context.applicationContext
    scope.launch {
        val currentLoc = MainActivity.deviceLocationFlow.value
        val (lat, lon) = if (currentLoc != null) {
            currentLoc.lat to currentLoc.lon
        } else {
            val saved = PreferenceHelper.getLastKnownOrigin()
                ?: LocalLocationHubResolver(appContext).resolveSystemDefaultOrigin()
            saved.second to saved.third
        }
        val snapshot = runCatching {
            HolidayCalendarService.syncForCoordinates(
                context = appContext,
                latitude = lat,
                longitude = lon,
                forceRefresh = forceRefresh
            )
        }.getOrNull()
        DealAlertScheduler.syncSchedule(appContext)
        val bridge = snapshot?.nextBridge
        if (bridge != null && PreferenceHelper.isFestiveModeEnabled()) {
            if (PreferenceHelper.shouldPromptFestiveCadence(bridge.id)) {
                DealNotificationDispatcher.notifyFestiveBridgeCadencePrompt(appContext, bridge)
                PreferenceHelper.markFestiveCadencePrompted(bridge.id)
            }
            if (PreferenceHelper.shouldPromptFestiveScope(bridge.id)) {
                DealNotificationDispatcher.notifyFestiveSearchScopePrompt(appContext, bridge)
                PreferenceHelper.markFestiveScopePrompted(bridge.id)
            }
        }
    }
}
