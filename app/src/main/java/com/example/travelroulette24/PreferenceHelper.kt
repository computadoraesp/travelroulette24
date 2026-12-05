package com.example.travelroulette24

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.travelroulette24.festive.FestiveBridgeWindow
import com.example.travelroulette24.festive.IsolatedHolidayHint
import com.example.travelroulette24.ui.HubCoordinates
import com.example.travelroulette24.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.util.UUID

object PreferenceHelper {
    private const val PREFS_NAME = "travel_roulette_prefs"
    private const val KEY_ORGANIZER_ID = "organizer_id"
    private const val KEY_SELECTED_TRANSPORT_MODES = "selected_transport_modes"
    private const val KEY_SORT_OPTION = "sort_option"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_ORIGIN_CITY = "last_origin_city"
    private const val KEY_ORIGIN_LAT = "last_origin_lat"
    private const val KEY_ORIGIN_LON = "last_origin_lon"
    private const val KEY_BG_MONITORING_MODE = "background_monitoring_mode"
    private const val KEY_FURTIVE_SEARCH_FOCUS = "furtive_search_focus"
    private const val KEY_FURTIVE_STARTED_AT_MS = "furtive_started_at_ms"
    private const val KEY_FURTIVE_12H_REMINDER_SENT = "furtive_12h_reminder_sent"
    private const val KEY_LAST_NOTIFIED_DEAL_SIGNATURE = "last_notified_deal_signature"
    private const val KEY_FESTIVE_MODE_ENABLED = "festive_mode_enabled"
    private const val KEY_FESTIVE_COUNTRY_CODE = "festive_country_code"
    private const val KEY_FESTIVE_COUNTRY_NAME = "festive_country_name"
    private const val KEY_FESTIVE_ADMIN_AREA = "festive_admin_area"
    private const val KEY_PERSONAL_DAYS_OFF_CSV = "personal_days_off_csv"
    private const val KEY_FESTIVE_BRIDGE_CADENCE = "festive_bridge_cadence"
    private const val KEY_FESTIVE_SEARCH_SCOPE = "festive_search_scope"
    private const val KEY_FESTIVE_ACTIVE_WINDOW_ID = "festive_active_window_id"
    private const val KEY_FESTIVE_CADENCE_PROMPTED_WINDOW_ID = "festive_cadence_prompted_window_id"
    private const val KEY_FESTIVE_SCOPE_PROMPTED_WINDOW_ID = "festive_scope_prompted_window_id"

    const val FURTIVE_REMINDER_THRESHOLD_MS = 12L * 60L * 60L * 1000L

    enum class BackgroundMonitoringMode(val intervalMinutes: Long) {
        PASSIVE(360L),
        FURTIVE(15L)
    }

    enum class FurtiveSearchFocus {
        MAX_KM_PER_MONEY_IN_BUDGET,
        MAX_KM_PER_MONEY_UNLIMITED,
        WISHLIST_ONLY
    }

    enum class FestiveBridgeCadence {
        UNDECIDED,
        KEEP_6H,
        ACCELERATE_15M
    }

    enum class FestiveSearchScope {
        UNDECIDED,
        WISHLIST_ONLY,
        MAX_KM_PER_MONEY_IN_BUDGET,
        MAX_KM_PER_MONEY_UNLIMITED
    }

    private lateinit var prefs: SharedPreferences

    private val _themeModeFlow = MutableStateFlow(AppThemeMode.SYSTEM)
    val themeModeFlow: StateFlow<AppThemeMode> = _themeModeFlow.asStateFlow()

    private val _favoriteDestinationsFlow = MutableStateFlow<List<String>>(emptyList())
    val favoriteDestinationsFlow: StateFlow<List<String>> = _favoriteDestinationsFlow.asStateFlow()

    private val _backgroundMonitoringModeFlow = MutableStateFlow(BackgroundMonitoringMode.PASSIVE)
    val backgroundMonitoringModeFlow: StateFlow<BackgroundMonitoringMode> = _backgroundMonitoringModeFlow.asStateFlow()

    private val _furtiveSearchFocusFlow = MutableStateFlow(FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET)
    val furtiveSearchFocusFlow: StateFlow<FurtiveSearchFocus> = _furtiveSearchFocusFlow.asStateFlow()

    private val _furtiveStartedAtMsFlow = MutableStateFlow(0L)
    val furtiveStartedAtMsFlow: StateFlow<Long> = _furtiveStartedAtMsFlow.asStateFlow()

    private val _festiveModeEnabledFlow = MutableStateFlow(false)
    val festiveModeEnabledFlow: StateFlow<Boolean> = _festiveModeEnabledFlow.asStateFlow()

    private val _festiveCountryCodeFlow = MutableStateFlow("")
    val festiveCountryCodeFlow: StateFlow<String> = _festiveCountryCodeFlow.asStateFlow()

    private val _festiveCountryNameFlow = MutableStateFlow("")
    val festiveCountryNameFlow: StateFlow<String> = _festiveCountryNameFlow.asStateFlow()

    private val _festiveAdminAreaFlow = MutableStateFlow("")
    val festiveAdminAreaFlow: StateFlow<String> = _festiveAdminAreaFlow.asStateFlow()

    private val _personalDaysOffFlow = MutableStateFlow<Set<String>>(emptySet())
    val personalDaysOffFlow: StateFlow<Set<String>> = _personalDaysOffFlow.asStateFlow()

    private val _festiveBridgeCadenceFlow = MutableStateFlow(FestiveBridgeCadence.UNDECIDED)
    val festiveBridgeCadenceFlow: StateFlow<FestiveBridgeCadence> = _festiveBridgeCadenceFlow.asStateFlow()

    private val _festiveSearchScopeFlow = MutableStateFlow(FestiveSearchScope.UNDECIDED)
    val festiveSearchScopeFlow: StateFlow<FestiveSearchScope> = _festiveSearchScopeFlow.asStateFlow()

    private val _currentFestiveWindowFlow = MutableStateFlow<FestiveBridgeWindow?>(null)
    val currentFestiveWindowFlow: StateFlow<FestiveBridgeWindow?> = _currentFestiveWindowFlow.asStateFlow()

    private val _festiveIsolatedHintFlow = MutableStateFlow<IsolatedHolidayHint?>(null)
    val festiveIsolatedHintFlow: StateFlow<IsolatedHolidayHint?> = _festiveIsolatedHintFlow.asStateFlow()

    enum class WishlistToggleResult {
        ADDED,
        REMOVED,
        LIMIT_REACHED
    }

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // Ensure an organizer ID exists
        if (!prefs.contains(KEY_ORGANIZER_ID)) {
            prefs.edit { putString(KEY_ORGANIZER_ID, UUID.randomUUID().toString()) }
        }
        _themeModeFlow.value = getThemeMode()
        _favoriteDestinationsFlow.value = getFavoriteDestinations()
        _backgroundMonitoringModeFlow.value = getBackgroundMonitoringMode()
        _furtiveSearchFocusFlow.value = getFurtiveSearchFocus()
        _furtiveStartedAtMsFlow.value = getFurtiveStartedAtMs()
        _festiveModeEnabledFlow.value = isFestiveModeEnabled()
        _festiveCountryCodeFlow.value = getFestiveCountryCode()
        _festiveCountryNameFlow.value = getFestiveCountryName()
        _festiveAdminAreaFlow.value = getFestiveAdminArea()
        _personalDaysOffFlow.value = getPersonalDaysOff()
        _festiveBridgeCadenceFlow.value = getFestiveBridgeCadence()
        _festiveSearchScopeFlow.value = getFestiveSearchScope()
    }

    fun getThemeMode(): AppThemeMode {
        if (!::prefs.isInitialized) return AppThemeMode.SYSTEM
        val saved = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
        return runCatching { AppThemeMode.valueOf(saved ?: AppThemeMode.SYSTEM.name) }
            .getOrDefault(AppThemeMode.SYSTEM)
    }

    fun setThemeMode(mode: AppThemeMode) {
        _themeModeFlow.value = mode
        if (::prefs.isInitialized) {
            prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        }
    }

    fun getSelectedTransportModes(): Set<String> {
        val defaultModes = setOf("flight", "train", "ferry")
        if (!::prefs.isInitialized) return defaultModes
        val raw = prefs.getString(KEY_SELECTED_TRANSPORT_MODES, "flight,train,ferry").orEmpty()
        val parsed = raw.split(",")
            .map { it.trim().lowercase() }
            .map { if (it == "boat") "ferry" else it }
            .filter { it in defaultModes }
            .toSet()
        return parsed.ifEmpty { defaultModes }
    }

    fun setSelectedTransportModes(modes: Set<String>) {
        val validModes = setOf("flight", "train", "ferry")
        val normalized = modes
            .map { it.trim().lowercase() }
            .map { if (it == "boat") "ferry" else it }
            .filter { it in validModes }
            .toSet()
            .ifEmpty { validModes }
        if (::prefs.isInitialized) {
            prefs.edit { putString(KEY_SELECTED_TRANSPORT_MODES, normalized.joinToString(",")) }
        }
    }

    fun getOrganizerId(): String =
        if (::prefs.isInitialized) prefs.getString(KEY_ORGANIZER_ID, "") ?: "" else ""

    fun getSortOptionName(defaultName: String = "BEST_VALUE"): String =
        if (::prefs.isInitialized) prefs.getString(KEY_SORT_OPTION, defaultName) ?: defaultName else defaultName

    fun setSortOptionName(name: String) {
        if (::prefs.isInitialized) prefs.edit { putString(KEY_SORT_OPTION, name) }
    }

    fun saveLastKnownOrigin(city: String, lat: Double, lon: Double) {
        if (!::prefs.isInitialized || city.isBlank()) return
        prefs.edit {
            putString(KEY_ORIGIN_CITY, city)
            putString(KEY_ORIGIN_LAT, lat.toString())
            putString(KEY_ORIGIN_LON, lon.toString())
        }
    }

    fun getLastKnownOrigin(): Triple<String, Double, Double>? {
        if (!::prefs.isInitialized) return null
        val city = prefs.getString(KEY_ORIGIN_CITY, null) ?: return null
        val lat = prefs.getString(KEY_ORIGIN_LAT, null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString(KEY_ORIGIN_LON, null)?.toDoubleOrNull() ?: return null
        return Triple(city, lat, lon)
    }

    fun getFavoriteDestinations(): List<String> {
        if (!::prefs.isInitialized) return emptyList()
        val raw = prefs.getString("favorite_destinations_csv", "").orEmpty()
        return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(3)
    }

    fun setFavoriteDestinations(hubs: List<String>) {
        val normalized = hubs.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().take(3)
        _favoriteDestinationsFlow.value = normalized
        if (!::prefs.isInitialized) return
        prefs.edit { putString("favorite_destinations_csv", normalized.joinToString(",")) }
    }

    fun isDestinationDesired(destinationHub: String, favorites: List<String> = _favoriteDestinationsFlow.value): Boolean {
        val hubCity = HubCoordinates.getCity(destinationHub)
        return favorites.any { fav ->
            fav.equals(destinationHub, ignoreCase = true) ||
                HubCoordinates.getCity(fav).equals(hubCity, ignoreCase = true) ||
                hubCity.equals(fav, ignoreCase = true)
        }
    }

    fun toggleDesiredDestination(destinationHub: String): WishlistToggleResult {
        val current = _favoriteDestinationsFlow.value.ifEmpty { getFavoriteDestinations() }
        val hubCity = HubCoordinates.getCity(destinationHub)
        val existing = current.firstOrNull { fav ->
            fav.equals(destinationHub, ignoreCase = true) ||
                HubCoordinates.getCity(fav).equals(hubCity, ignoreCase = true) ||
                hubCity.equals(fav, ignoreCase = true)
        }
        return if (existing != null) {
            setFavoriteDestinations(current - existing)
            WishlistToggleResult.REMOVED
        } else if (current.size < 3) {
            setFavoriteDestinations(current + destinationHub.trim().uppercase())
            WishlistToggleResult.ADDED
        } else {
            WishlistToggleResult.LIMIT_REACHED
        }
    }

    fun getFavoriteTolerancePercent(): Int =
        if (::prefs.isInitialized) prefs.getInt("favorite_tolerance_pct", 15).coerceIn(5, 40) else 15

    fun setFavoriteTolerancePercent(percent: Int) {
        if (!::prefs.isInitialized) return
        prefs.edit { putInt("favorite_tolerance_pct", percent.coerceIn(5, 40)) }
    }

    fun getPassengers(): Int =
        if (::prefs.isInitialized) prefs.getInt("travel_passengers", 1).coerceIn(1, 10) else 1

    fun setPassengers(count: Int) {
        if (!::prefs.isInitialized) return
        prefs.edit { putInt("travel_passengers", count.coerceIn(1, 10)) }
    }

    fun getTravelMode(): String =
        if (::prefs.isInitialized) prefs.getString("travel_mode", "one_way") ?: "one_way" else "one_way"

    fun setTravelMode(mode: String) {
        if (!::prefs.isInitialized) return
        prefs.edit { putString("travel_mode", mode) }
    }

    private const val KEY_EXCLUDED_ORIGIN_HUBS = "excluded_origin_hubs_csv"
    private const val KEY_MIN_DISTANCE_VETO_ENABLED = "min_distance_veto_enabled"
    private const val KEY_MIN_DISTANCE_KM = "min_distance_km"
    private const val KEY_WEEKEND_MODE_ENABLED = "weekend_after_work_mode_enabled"
    private const val KEY_TUTORIAL_COMPLETED = "interactive_tutorial_completed"

    fun getDepartureWindowHours(): Int {
        if (!::prefs.isInitialized) return 24
        val saved = prefs.getInt("departure_window_hours", 24)
        return if (saved in setOf(24, 48, 72)) saved else 24
    }

    fun setDepartureWindowHours(hours: Int) {
        if (!::prefs.isInitialized) return
        val normalized = if (hours in setOf(24, 48, 72)) hours else 24
        prefs.edit { putInt("departure_window_hours", normalized) }
    }

    fun getExcludedOriginHubs(): Set<String> {
        if (!::prefs.isInitialized) return emptySet()
        val raw = prefs.getString(KEY_EXCLUDED_ORIGIN_HUBS, "").orEmpty()
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    fun setExcludedOriginHubs(hubs: Set<String>) {
        if (!::prefs.isInitialized) return
        val normalized = hubs.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        prefs.edit { putString(KEY_EXCLUDED_ORIGIN_HUBS, normalized.joinToString(",")) }
    }

    fun isMinDistanceVetoEnabled(): Boolean =
        ::prefs.isInitialized && prefs.getBoolean(KEY_MIN_DISTANCE_VETO_ENABLED, false)

    fun setMinDistanceVetoEnabled(enabled: Boolean) {
        if (!::prefs.isInitialized) return
        prefs.edit { putBoolean(KEY_MIN_DISTANCE_VETO_ENABLED, enabled) }
    }

    fun getMinDistanceKm(): Int =
        if (::prefs.isInitialized) prefs.getInt(KEY_MIN_DISTANCE_KM, 300).coerceIn(100, 5000) else 300

    fun setMinDistanceKm(km: Int) {
        if (!::prefs.isInitialized) return
        prefs.edit { putInt(KEY_MIN_DISTANCE_KM, km.coerceIn(100, 5000)) }
    }

    fun isWeekendModeEnabled(): Boolean =
        ::prefs.isInitialized && prefs.getBoolean(KEY_WEEKEND_MODE_ENABLED, false)

    fun setWeekendModeEnabled(enabled: Boolean) {
        if (!::prefs.isInitialized) return
        prefs.edit { putBoolean(KEY_WEEKEND_MODE_ENABLED, enabled) }
    }

    fun isTutorialCompleted(): Boolean =
        if (::prefs.isInitialized) prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false) else false

    fun setTutorialCompleted(completed: Boolean) {
        if (!::prefs.isInitialized) return
        prefs.edit { putBoolean(KEY_TUTORIAL_COMPLETED, completed) }
    }

    fun getBackgroundMonitoringMode(): BackgroundMonitoringMode {
        if (!::prefs.isInitialized) return BackgroundMonitoringMode.PASSIVE
        val saved = prefs.getString(KEY_BG_MONITORING_MODE, BackgroundMonitoringMode.PASSIVE.name)
        return runCatching {
            BackgroundMonitoringMode.valueOf(saved ?: BackgroundMonitoringMode.PASSIVE.name)
        }.getOrDefault(BackgroundMonitoringMode.PASSIVE)
    }

    fun setBackgroundMonitoringMode(
        mode: BackgroundMonitoringMode,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val previous = _backgroundMonitoringModeFlow.value
        val previousStart = _furtiveStartedAtMsFlow.value
        val nextStartMs = when (mode) {
            BackgroundMonitoringMode.FURTIVE -> {
                if (previous == BackgroundMonitoringMode.FURTIVE && previousStart > 0L) {
                    previousStart
                } else {
                    nowMs
                }
            }
            BackgroundMonitoringMode.PASSIVE -> 0L
        }
        val resetReminder = mode != BackgroundMonitoringMode.FURTIVE ||
            previous != BackgroundMonitoringMode.FURTIVE ||
            previousStart <= 0L

        _backgroundMonitoringModeFlow.value = mode
        _furtiveStartedAtMsFlow.value = nextStartMs

        if (!::prefs.isInitialized) return
        prefs.edit {
            putString(KEY_BG_MONITORING_MODE, mode.name)
            putLong(KEY_FURTIVE_STARTED_AT_MS, nextStartMs)
            if (resetReminder) {
                putBoolean(KEY_FURTIVE_12H_REMINDER_SENT, false)
            }
        }
    }

    fun getFurtiveStartedAtMs(): Long =
        if (::prefs.isInitialized) prefs.getLong(KEY_FURTIVE_STARTED_AT_MS, 0L) else 0L

    fun isFurtive12hReminderSent(): Boolean =
        if (::prefs.isInitialized) prefs.getBoolean(KEY_FURTIVE_12H_REMINDER_SENT, false) else false

    fun setFurtive12hReminderSent(sent: Boolean) {
        if (!::prefs.isInitialized) return
        prefs.edit { putBoolean(KEY_FURTIVE_12H_REMINDER_SENT, sent) }
    }

    fun snoozeFurtive12hReminder(nowMs: Long = System.currentTimeMillis()) {
        if (_backgroundMonitoringModeFlow.value != BackgroundMonitoringMode.FURTIVE) return
        _furtiveStartedAtMsFlow.value = nowMs
        if (!::prefs.isInitialized) return
        prefs.edit {
            putLong(KEY_FURTIVE_STARTED_AT_MS, nowMs)
            putBoolean(KEY_FURTIVE_12H_REMINDER_SENT, false)
        }
    }

    fun hasFurtive12hElapsed(
        mode: BackgroundMonitoringMode,
        startedAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = mode == BackgroundMonitoringMode.FURTIVE &&
        startedAtMs > 0L &&
        (nowMs - startedAtMs) >= FURTIVE_REMINDER_THRESHOLD_MS

    fun shouldTriggerFurtive12hReminder(nowMs: Long = System.currentTimeMillis()): Boolean =
        hasFurtive12hElapsed(getBackgroundMonitoringMode(), getFurtiveStartedAtMs(), nowMs) &&
            !isFurtive12hReminderSent()

    fun getLastNotifiedDealSignature(): String? =
        if (::prefs.isInitialized) prefs.getString(KEY_LAST_NOTIFIED_DEAL_SIGNATURE, null) else null

    fun setLastNotifiedDealSignature(signature: String?) {
        if (!::prefs.isInitialized) return
        prefs.edit {
            if (signature == null) remove(KEY_LAST_NOTIFIED_DEAL_SIGNATURE)
            else putString(KEY_LAST_NOTIFIED_DEAL_SIGNATURE, signature)
        }
    }

    fun getFurtiveSearchFocus(): FurtiveSearchFocus {
        if (!::prefs.isInitialized) return FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET
        val saved = prefs.getString(
            KEY_FURTIVE_SEARCH_FOCUS,
            FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET.name
        )
        return runCatching {
            FurtiveSearchFocus.valueOf(saved ?: FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET.name)
        }.getOrDefault(FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET)
    }

    fun setFurtiveSearchFocus(focus: FurtiveSearchFocus) {
        _furtiveSearchFocusFlow.value = focus
        if (!::prefs.isInitialized) return
        prefs.edit { putString(KEY_FURTIVE_SEARCH_FOCUS, focus.name) }
    }

    fun isFestiveModeEnabled(): Boolean =
        ::prefs.isInitialized && prefs.getBoolean(KEY_FESTIVE_MODE_ENABLED, false)

    fun setFestiveModeEnabled(enabled: Boolean) {
        _festiveModeEnabledFlow.value = enabled
        if (!::prefs.isInitialized) return
        prefs.edit { putBoolean(KEY_FESTIVE_MODE_ENABLED, enabled) }
    }

    fun getFestiveCountryCode(): String =
        if (::prefs.isInitialized) prefs.getString(KEY_FESTIVE_COUNTRY_CODE, "").orEmpty() else ""

    fun getFestiveCountryName(): String =
        if (::prefs.isInitialized) prefs.getString(KEY_FESTIVE_COUNTRY_NAME, "").orEmpty() else ""

    fun getFestiveAdminArea(): String =
        if (::prefs.isInitialized) prefs.getString(KEY_FESTIVE_ADMIN_AREA, "").orEmpty() else ""

    fun setFestiveLocationInfo(countryCode: String, countryName: String, adminArea: String) {
        val code = countryCode.trim().uppercase()
        val name = countryName.trim()
        val region = adminArea.trim()
        _festiveCountryCodeFlow.value = code
        _festiveCountryNameFlow.value = name
        _festiveAdminAreaFlow.value = region
        if (!::prefs.isInitialized) return
        prefs.edit {
            putString(KEY_FESTIVE_COUNTRY_CODE, code)
            putString(KEY_FESTIVE_COUNTRY_NAME, name)
            putString(KEY_FESTIVE_ADMIN_AREA, region)
        }
    }

    fun getPersonalDaysOff(): Set<String> {
        if (!::prefs.isInitialized) return emptySet()
        val raw = prefs.getString(KEY_PERSONAL_DAYS_OFF_CSV, "").orEmpty()
        return raw.split(",")
            .map { it.trim() }
            .filter { runCatching { LocalDate.parse(it) }.isSuccess }
            .toSortedSet()
    }

    fun getPersonalDaysOffDates(): Set<LocalDate> =
        getPersonalDaysOff().mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()

    fun addPersonalDayOff(dateIso: String) {
        val parsed = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull() ?: return
        val updated = (getPersonalDaysOff() + parsed.toString()).toSortedSet()
        _personalDaysOffFlow.value = updated
        if (!::prefs.isInitialized) return
        prefs.edit { putString(KEY_PERSONAL_DAYS_OFF_CSV, updated.joinToString(",")) }
    }

    fun removePersonalDayOff(dateIso: String) {
        val updated = (getPersonalDaysOff() - dateIso.trim()).toSortedSet()
        _personalDaysOffFlow.value = updated
        if (!::prefs.isInitialized) return
        prefs.edit { putString(KEY_PERSONAL_DAYS_OFF_CSV, updated.joinToString(",")) }
    }

    fun getFestiveBridgeCadence(): FestiveBridgeCadence {
        if (!::prefs.isInitialized) return FestiveBridgeCadence.UNDECIDED
        val saved = prefs.getString(KEY_FESTIVE_BRIDGE_CADENCE, FestiveBridgeCadence.UNDECIDED.name)
        return runCatching {
            FestiveBridgeCadence.valueOf(saved ?: FestiveBridgeCadence.UNDECIDED.name)
        }.getOrDefault(FestiveBridgeCadence.UNDECIDED)
    }

    fun setFestiveBridgeCadence(cadence: FestiveBridgeCadence, windowId: String? = getFestiveActiveWindowId()) {
        _festiveBridgeCadenceFlow.value = cadence
        if (!::prefs.isInitialized) return
        prefs.edit {
            putString(KEY_FESTIVE_BRIDGE_CADENCE, cadence.name)
            if (!windowId.isNullOrBlank()) {
                putString(KEY_FESTIVE_CADENCE_PROMPTED_WINDOW_ID, windowId)
            }
        }
    }

    fun getFestiveSearchScope(): FestiveSearchScope {
        if (!::prefs.isInitialized) return FestiveSearchScope.UNDECIDED
        val saved = prefs.getString(KEY_FESTIVE_SEARCH_SCOPE, FestiveSearchScope.UNDECIDED.name)
        return runCatching {
            FestiveSearchScope.valueOf(saved ?: FestiveSearchScope.UNDECIDED.name)
        }.getOrDefault(FestiveSearchScope.UNDECIDED)
    }

    fun setFestiveSearchScope(scope: FestiveSearchScope, windowId: String? = getFestiveActiveWindowId()) {
        _festiveSearchScopeFlow.value = scope
        if (!::prefs.isInitialized) return
        prefs.edit {
            putString(KEY_FESTIVE_SEARCH_SCOPE, scope.name)
            if (!windowId.isNullOrBlank()) {
                putString(KEY_FESTIVE_SCOPE_PROMPTED_WINDOW_ID, windowId)
            }
        }
    }

    fun getFestiveActiveWindowId(): String =
        if (::prefs.isInitialized) prefs.getString(KEY_FESTIVE_ACTIVE_WINDOW_ID, "").orEmpty() else ""

    fun setCurrentFestiveWindow(window: FestiveBridgeWindow?) {
        _currentFestiveWindowFlow.value = window
        if (!::prefs.isInitialized) return
        val prevId = getFestiveActiveWindowId()
        val nextId = window?.id.orEmpty()
        if (window != null && prevId.isNotBlank() && prevId != nextId) {
            // New festive bridge detected -> allow the user to decide cadence & scope via notification
            _festiveBridgeCadenceFlow.value = FestiveBridgeCadence.UNDECIDED
            _festiveSearchScopeFlow.value = FestiveSearchScope.UNDECIDED
            prefs.edit {
                putString(KEY_FESTIVE_ACTIVE_WINDOW_ID, nextId)
                putString(KEY_FESTIVE_BRIDGE_CADENCE, FestiveBridgeCadence.UNDECIDED.name)
                putString(KEY_FESTIVE_SEARCH_SCOPE, FestiveSearchScope.UNDECIDED.name)
            }
        } else if (window != null && prevId.isBlank()) {
            prefs.edit { putString(KEY_FESTIVE_ACTIVE_WINDOW_ID, nextId) }
        } else if (window == null && prevId.isNotBlank()) {
            prefs.edit { putString(KEY_FESTIVE_ACTIVE_WINDOW_ID, "") }
        }
    }

    fun setFestiveIsolatedHint(hint: IsolatedHolidayHint?) {
        _festiveIsolatedHintFlow.value = hint
    }

    fun shouldPromptFestiveCadence(windowId: String): Boolean {
        if (!::prefs.isInitialized || !isFestiveModeEnabled()) return false
        if (getBackgroundMonitoringMode() != BackgroundMonitoringMode.PASSIVE) return false
        if (getFestiveBridgeCadence() != FestiveBridgeCadence.UNDECIDED) return false
        val prompted = prefs.getString(KEY_FESTIVE_CADENCE_PROMPTED_WINDOW_ID, "").orEmpty()
        return prompted != windowId
    }

    fun markFestiveCadencePrompted(windowId: String) {
        if (!::prefs.isInitialized) return
        prefs.edit { putString(KEY_FESTIVE_CADENCE_PROMPTED_WINDOW_ID, windowId) }
    }

    fun shouldPromptFestiveScope(windowId: String): Boolean {
        if (!::prefs.isInitialized || !isFestiveModeEnabled()) return false
        if (getFestiveSearchScope() != FestiveSearchScope.UNDECIDED) return false
        val prompted = prefs.getString(KEY_FESTIVE_SCOPE_PROMPTED_WINDOW_ID, "").orEmpty()
        return prompted != windowId
    }

    fun markFestiveScopePrompted(windowId: String) {
        if (!::prefs.isInitialized) return
        prefs.edit { putString(KEY_FESTIVE_SCOPE_PROMPTED_WINDOW_ID, windowId) }
    }
}
