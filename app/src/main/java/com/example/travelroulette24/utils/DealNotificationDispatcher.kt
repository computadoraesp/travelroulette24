package com.example.travelroulette24.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.travelroulette24.MainActivity
import com.example.travelroulette24.PreferenceHelper
import com.example.travelroulette24.PreferenceHelper.FestiveSearchScope
import com.example.travelroulette24.PreferenceHelper.FurtiveSearchFocus
import com.example.travelroulette24.R
import com.example.travelroulette24.budget.BudgetGuardian
import com.example.travelroulette24.data.FavoritePriceHistoryDb
import com.example.travelroulette24.engine.TravelIntelligenceEngine
import com.example.travelroulette24.festive.FestiveBridgeWindow
import com.example.travelroulette24.ui.HubCoordinates
import com.example.travelroulette24.workers.FestiveActionReceiver
import com.example.travelroulette24.workers.FurtiveModeSwitchReceiver
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Evaluates ❤️ Wishlist offers, desired-destination Deal Radar matches,
 * and Furtive Mode urgent km-per-money offers (inside or outside budget),
 * plus the 12-hour Furtive Mode battery reminder.
 */
object DealNotificationDispatcher {

    private const val CHANNEL_ID = "travel_roulette_wishlist_alerts"
    private const val NOTIFICATION_ID_WISHLIST = 2401
    private const val NOTIFICATION_ID_RADAR = 2402
    private const val NOTIFICATION_ID_FURTIVE_REMINDER = 2403
    private const val NOTIFICATION_ID_FURTIVE_KM = 2404
    private const val NOTIFICATION_ID_FESTIVE_CADENCE = 2405
    private const val NOTIFICATION_ID_FESTIVE_SCOPE = 2406
    private const val NOTIFICATION_ID_FESTIVE_DEAL = 2407

    @Volatile
    private var lastNotifiedSignature: String? = null

    @Volatile
    private var lastFestiveDealSignature: String? = null

    fun matchesWishlistDestination(
        destinationHub: String,
        favoriteDestinations: List<String>
    ): Boolean = PreferenceHelper.isDestinationDesired(destinationHub, favoriteDestinations)

    fun filterDealsToDesiredDestinations(
        deals: List<TravelIntelligenceEngine.ResultItem>,
        favoriteDestinations: List<String>
    ): List<TravelIntelligenceEngine.ResultItem> {
        if (favoriteDestinations.isEmpty() || deals.isEmpty()) return emptyList()
        return deals.filter { matchesWishlistDestination(it.destinationHub, favoriteDestinations) }
    }

    /**
     * Returns live offers that match the user's latent ❤️ Wishlist destinations
     * whenever an offer fits the active budget, beats/matches historical low acceptance,
     * or is marked as a historical opportunity when no budget cap rejects it.
     */
    fun findLatentWishlistDeals(
        results: List<TravelIntelligenceEngine.ResultItem>,
        favoriteDestinations: List<String>,
        budget: BudgetGuardian.Budget? = null,
        historicalLowByHub: Map<String, Double> = emptyMap(),
        tolerancePercent: Int = 15
    ): List<TravelIntelligenceEngine.ResultItem> {
        if (favoriteDestinations.isEmpty() || results.isEmpty()) return emptyList()
        val hasBudgetCap = budget?.enabled == true && budget.maxPerTrip != null
        val maxPerTrip = budget?.maxPerTrip ?: Double.MAX_VALUE

        return results.filter { item ->
            if (!matchesWishlistDestination(item.destinationHub, favoriteDestinations)) return@filter false

            val destKey = item.destinationHub.uppercase()
            val cityKey = HubCoordinates.getCity(item.destinationHub).uppercase()
            val histLow = historicalLowByHub[destKey] ?: historicalLowByHub[cityKey]

            val withinHistory = histLow != null && histLow > 0.0 &&
                FavoritePriceHistoryDb.evaluateAcceptance(
                    currentPrice = item.price,
                    lowestHistoricalPrice = histLow,
                    tolerancePercent = tolerancePercent
                ).isWithinAcceptanceRange

            if (hasBudgetCap) {
                item.totalPrice <= maxPerTrip || withinHistory
            } else {
                item.isOpportunity || withinHistory || histLow == null
            }
        }
    }

    /**
     * Selects top offers ranked by km per unit of money for Furtive Mode
     * (either strictly within budget or without budget restriction).
     */
    fun findFurtiveKmValueDeals(
        results: List<TravelIntelligenceEngine.ResultItem>,
        focus: FurtiveSearchFocus,
        budget: BudgetGuardian.Budget? = null,
        fallbackMaxPriceEur: Double? = null,
        maxOffers: Int = 3
    ): List<TravelIntelligenceEngine.ResultItem> {
        if (results.isEmpty() || focus == FurtiveSearchFocus.WISHLIST_ONLY) return emptyList()

        val candidates = when (focus) {
            FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET -> {
                results.filter { item ->
                    val isRoundTrip = item.returnTime != null
                    when {
                        budget?.enabled == true ->
                            BudgetGuardian.fitsBudget(budget, item.totalPrice, isRoundTrip)
                        fallbackMaxPriceEur != null && fallbackMaxPriceEur > 0.0 ->
                            item.totalPrice <= fallbackMaxPriceEur
                        else -> item.isBudgetFriendly
                    }
                }
            }
            FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED -> results
            FurtiveSearchFocus.WISHLIST_ONLY -> emptyList()
        }

        if (candidates.isEmpty()) return emptyList()

        return candidates
            .sortedByDescending { item ->
                val distKm = HubCoordinates.calculateDistanceKm(item.originHub, item.destinationHub)
                TravelIntelligenceEngine.computeTravelValueIndex(distKm, item.price)
            }
            .take(maxOffers.coerceAtLeast(1))
    }

    /**
     * Triggers tactile vibration + system notification once per distinct deal signature.
     */
    fun notifyIfNeeded(
        context: Context,
        wishlistDeals: List<TravelIntelligenceEngine.ResultItem>,
        radarDeals: List<TravelIntelligenceEngine.ResultItem>,
        currencyCode: String,
        currencyRate: Double,
        furtiveKmDeals: List<TravelIntelligenceEngine.ResultItem> = emptyList(),
        furtiveFocus: FurtiveSearchFocus = FurtiveSearchFocus.WISHLIST_ONLY
    ) {
        if (wishlistDeals.isEmpty() && radarDeals.isEmpty() && furtiveKmDeals.isEmpty()) return

        val primaryDeal = wishlistDeals.minByOrNull { it.price }
            ?: radarDeals.minByOrNull { it.price }
            ?: furtiveKmDeals.firstOrNull()
            ?: return

        val signature = buildString {
            append("w:")
            append(wishlistDeals.joinToString(",") { "${it.destinationHub}:${it.price}" })
            append("|r:")
            append(radarDeals.take(3).joinToString(",") { "${it.destinationHub}:${it.price}" })
            append("|f:")
            append(furtiveFocus.name)
            append(":")
            append(furtiveKmDeals.take(3).joinToString(",") { "${it.destinationHub}:${it.price}" })
        }

        val savedSignature = PreferenceHelper.getLastNotifiedDealSignature() ?: lastNotifiedSignature
        if (signature == savedSignature) return
        lastNotifiedSignature = signature
        PreferenceHelper.setLastNotifiedDealSignature(signature)

        vibrateAlert(context)

        val destCity = HubCoordinates.getCity(primaryDeal.destinationHub)
        val formattedPrice = CurrencyHelper.formatPrice(primaryDeal.price, currencyCode, currencyRate)

        val (title, body, notificationId) = when {
            wishlistDeals.isNotEmpty() -> Triple(
                context.getString(R.string.wishlist_notification_title, destCity),
                context.getString(R.string.wishlist_notification_body, wishlistDeals.size, destCity, formattedPrice),
                NOTIFICATION_ID_WISHLIST
            )
            radarDeals.isNotEmpty() -> Triple(
                context.getString(R.string.deal_notification_title),
                context.getString(R.string.deal_notification_body, radarDeals.size, destCity, formattedPrice),
                NOTIFICATION_ID_RADAR
            )
            else -> {
                val distKm = HubCoordinates.calculateDistanceKm(primaryDeal.originHub, primaryDeal.destinationHub)
                val kmPerCurrency = CurrencyHelper.kmPerDisplayCurrency(
                    TravelIntelligenceEngine.computeTravelValueIndex(distKm, primaryDeal.price),
                    currencyRate
                )
                val scopeLabel = if (furtiveFocus == FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET) {
                    context.getString(R.string.furtive_notif_scope_budget)
                } else {
                    context.getString(R.string.furtive_notif_scope_unlimited)
                }
                Triple(
                    context.getString(R.string.furtive_km_notification_title, destCity, kmPerCurrency, CurrencyHelper.symbolFor(currencyCode).trim()),
                    context.getString(R.string.furtive_km_notification_body, destCity, formattedPrice, distKm, scopeLabel),
                    NOTIFICATION_ID_FURTIVE_KM
                )
            }
        }

        postNotification(context, notificationId, title, body)
    }

    /**
     * Notifies the user after 12 continuous hours in Furtive Mode so they can switch
     * back to battery-friendly Passive Mode (6h) if they forgot.
     */
    fun notifyFurtive12hReminder(context: Context) {
        try {
            if (!hasNotificationPermission(context)) return
            val manager = ensureAlertChannel(context) ?: return

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_FURTIVE_REMINDER,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val switchIntent = Intent(context, FurtiveModeSwitchReceiver::class.java).apply {
                action = FurtiveModeSwitchReceiver.ACTION_SWITCH_TO_PASSIVE
            }
            val switchPendingIntent = PendingIntent.getBroadcast(
                context,
                NOTIFICATION_ID_FURTIVE_REMINDER + 10,
                switchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = context.getString(R.string.furtive_12h_notification_title)
            val body = context.getString(R.string.furtive_12h_notification_body)
            val actionLabel = context.getString(R.string.furtive_12h_action_switch_passive)

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)
                .addAction(0, actionLabel, switchPendingIntent)
                .build()

            manager.notify(NOTIFICATION_ID_FURTIVE_REMINDER, notification)
        } catch (_: Exception) {
            // Gracefully ignore notification errors
        }
    }

    fun dismissFurtive12hReminder(context: Context) {
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.cancel(NOTIFICATION_ID_FURTIVE_REMINDER)
        } catch (_: Exception) {
            // Gracefully ignore
        }
    }

    /**
     * Emits an interactive notification when Passive + Festive sees a qualifying bridge,
     * letting the user pick directly from notification actions whether to accelerate to 15 min or stay at 6 h.
     */
    fun notifyFestiveBridgeCadencePrompt(
        context: Context,
        window: FestiveBridgeWindow
    ) {
        try {
            if (!hasNotificationPermission(context)) return
            val manager = ensureAlertChannel(context) ?: return

            val holidayNames = formatHolidayNames(context, window)
            val dateRange = formatDateRange(window)

            val title = context.getString(R.string.festive_cadence_notif_title, holidayNames)
            val body = context.getString(R.string.festive_cadence_notif_body, dateRange, window.totalDays)

            val acceleratePendingIntent = buildFestiveActionPendingIntent(
                context = context,
                action = FestiveActionReceiver.ACTION_FESTIVE_ACCELERATE,
                windowId = window.id,
                requestCode = 24051
            )
            val keepPendingIntent = buildFestiveActionPendingIntent(
                context = context,
                action = FestiveActionReceiver.ACTION_FESTIVE_KEEP_6H,
                windowId = window.id,
                requestCode = 24052
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(buildOpenAppPendingIntent(context, NOTIFICATION_ID_FESTIVE_CADENCE))
                .addAction(0, context.getString(R.string.festive_cadence_action_accelerate), acceleratePendingIntent)
                .addAction(0, context.getString(R.string.festive_cadence_action_keep_6h), keepPendingIntent)
                .build()

            manager.notify(NOTIFICATION_ID_FESTIVE_CADENCE, notification)
        } catch (_: Exception) {
            // Gracefully ignore notification errors
        }
    }

    /**
     * Emits an interactive notification asking what offers to hunt during the qualifying festive bridge:
     * ❤️ Wishlist only, 📏 Best km/money in Budget, or 🚀 Best km/money without budget cap.
     */
    fun notifyFestiveSearchScopePrompt(
        context: Context,
        window: FestiveBridgeWindow
    ) {
        try {
            if (!hasNotificationPermission(context)) return
            val manager = ensureAlertChannel(context) ?: return

            val holidayNames = formatHolidayNames(context, window)
            val dateRange = formatDateRange(window)

            val title = context.getString(R.string.festive_scope_notif_title, holidayNames)
            val body = context.getString(R.string.festive_scope_notif_body, dateRange, window.totalDays)

            val wishlistPi = buildFestiveActionPendingIntent(
                context = context,
                action = FestiveActionReceiver.ACTION_FESTIVE_SCOPE_WISHLIST,
                windowId = window.id,
                requestCode = 24053
            )
            val kmBudgetPi = buildFestiveActionPendingIntent(
                context = context,
                action = FestiveActionReceiver.ACTION_FESTIVE_SCOPE_KM_BUDGET,
                windowId = window.id,
                requestCode = 24054
            )
            val kmUnlimitedPi = buildFestiveActionPendingIntent(
                context = context,
                action = FestiveActionReceiver.ACTION_FESTIVE_SCOPE_KM_UNLIMITED,
                windowId = window.id,
                requestCode = 24055
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(buildOpenAppPendingIntent(context, NOTIFICATION_ID_FESTIVE_SCOPE))
                .addAction(0, context.getString(R.string.festive_scope_action_wishlist), wishlistPi)
                .addAction(0, context.getString(R.string.festive_scope_action_km_budget), kmBudgetPi)
                .addAction(0, context.getString(R.string.festive_scope_action_km_unlimited), kmUnlimitedPi)
                .build()

            manager.notify(NOTIFICATION_ID_FESTIVE_SCOPE, notification)
        } catch (_: Exception) {
            // Gracefully ignore notification errors
        }
    }

    fun dismissFestiveCadencePrompt(context: Context) {
        runCatching {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.cancel(NOTIFICATION_ID_FESTIVE_CADENCE)
        }
    }

    fun dismissFestiveScopePrompt(context: Context) {
        runCatching {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.cancel(NOTIFICATION_ID_FESTIVE_SCOPE)
        }
    }

    fun dismissAllFestivePrompts(context: Context) {
        dismissFestiveCadencePrompt(context)
        dismissFestiveScopePrompt(context)
    }

    fun notifyFestiveDealIfNeeded(
        context: Context,
        deals: List<TravelIntelligenceEngine.ResultItem>,
        window: FestiveBridgeWindow,
        scope: FestiveSearchScope,
        currencyCode: String,
        currencyRate: Double
    ) {
        if (deals.isEmpty()) return
        val topDeal = deals.first()
        val sig = "fest:${window.id}:${scope.name}:${deals.take(3).joinToString(",") { "${it.destinationHub}:${it.price}" }}"
        if (sig == lastFestiveDealSignature) return
        lastFestiveDealSignature = sig

        vibrateAlert(context)

        val holidayNames = formatHolidayNames(context, window)
        val dateRange = formatDateRange(window)
        val destCity = HubCoordinates.getCity(topDeal.destinationHub)
        val formattedPrice = CurrencyHelper.formatPrice(topDeal.price, currencyCode, currencyRate)
        val distKm = HubCoordinates.calculateDistanceKm(topDeal.originHub, topDeal.destinationHub)
        val kmPerCurrency = CurrencyHelper.kmPerDisplayCurrency(
            TravelIntelligenceEngine.computeTravelValueIndex(distKm, topDeal.price),
            currencyRate
        )
        val symbol = CurrencyHelper.symbolFor(currencyCode).trim()
        val scopeLabel = if (scope == FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET) {
            context.getString(R.string.furtive_notif_scope_budget)
        } else {
            context.getString(R.string.furtive_notif_scope_unlimited)
        }

        val title = context.getString(R.string.festive_deal_notif_title, holidayNames, destCity)
        val body = context.getString(
            R.string.festive_deal_notif_body,
            dateRange,
            destCity,
            formattedPrice,
            kmPerCurrency,
            symbol,
            scopeLabel
        )
        postNotification(context, NOTIFICATION_ID_FESTIVE_DEAL, title, body)
    }

    private fun buildOpenAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildFestiveActionPendingIntent(
        context: Context,
        action: String,
        windowId: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, FestiveActionReceiver::class.java).apply {
            this.action = action
            putExtra(FestiveActionReceiver.EXTRA_WINDOW_ID, windowId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun formatHolidayNames(context: Context, window: FestiveBridgeWindow): String =
        window.holidayNames.take(2).joinToString(" + ")
            .ifBlank { context.getString(R.string.festive_default_personal_break) }

    fun formatDateRange(window: FestiveBridgeWindow): String {
        val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        return "${window.startDate.format(fmt)} - ${window.endDate.format(fmt)}"
    }

    @Suppress("DEPRECATION")
    private fun vibrateAlert(context: Context) {
        try {
            val timings = longArrayOf(0L, 120L, 80L, 180L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                val vibrator = manager?.defaultVibrator
                if (vibrator?.hasVibrator() == true) {
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
                }
            } else {
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (vibrator?.hasVibrator() == true) {
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
                }
            }
        } catch (_: Exception) {
            // Gracefully ignore devices/emulators without vibrator support
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureAlertChannel(context: Context): NotificationManager? {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return null
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_wishlist_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_wishlist_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 120L, 80L, 180L)
        }
        manager.createNotificationChannel(channel)
        return manager
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        try {
            if (!hasNotificationPermission(context)) return
            val manager = ensureAlertChannel(context) ?: return

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            manager.notify(notificationId, notification)
        } catch (_: Exception) {
            // Gracefully ignore notification errors
        }
    }
}
