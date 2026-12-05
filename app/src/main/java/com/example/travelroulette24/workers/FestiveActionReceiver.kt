package com.example.travelroulette24.workers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.travelroulette24.PreferenceHelper
import com.example.travelroulette24.PreferenceHelper.FestiveBridgeCadence
import com.example.travelroulette24.PreferenceHelper.FestiveSearchScope
import com.example.travelroulette24.utils.DealNotificationDispatcher

/**
 * Handles one-tap interactive action buttons from Festive Bridge notifications:
 * - Passive + Festive cadence choice (Keep 6h vs Accelerate 15m)
 * - Festive getaway search scope (Wishlist only vs Best km/money in Budget vs Unlimited)
 */
class FestiveActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        PreferenceHelper.init(appContext)
        val windowId = intent.getStringExtra(EXTRA_WINDOW_ID)

        when (action) {
            ACTION_FESTIVE_ACCELERATE -> {
                PreferenceHelper.setFestiveBridgeCadence(FestiveBridgeCadence.ACCELERATE_15M, windowId)
                DealAlertScheduler.syncSchedule(appContext)
                DealNotificationDispatcher.dismissFestiveCadencePrompt(appContext)
            }
            ACTION_FESTIVE_KEEP_6H -> {
                PreferenceHelper.setFestiveBridgeCadence(FestiveBridgeCadence.KEEP_6H, windowId)
                DealAlertScheduler.syncSchedule(appContext)
                DealNotificationDispatcher.dismissFestiveCadencePrompt(appContext)
            }
            ACTION_FESTIVE_SCOPE_WISHLIST -> {
                PreferenceHelper.setFestiveSearchScope(FestiveSearchScope.WISHLIST_ONLY, windowId)
                DealAlertScheduler.syncSchedule(appContext)
                DealNotificationDispatcher.dismissFestiveScopePrompt(appContext)
            }
            ACTION_FESTIVE_SCOPE_KM_BUDGET -> {
                PreferenceHelper.setFestiveSearchScope(FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET, windowId)
                DealAlertScheduler.syncSchedule(appContext)
                DealNotificationDispatcher.dismissFestiveScopePrompt(appContext)
            }
            ACTION_FESTIVE_SCOPE_KM_UNLIMITED -> {
                PreferenceHelper.setFestiveSearchScope(FestiveSearchScope.MAX_KM_PER_MONEY_UNLIMITED, windowId)
                DealAlertScheduler.syncSchedule(appContext)
                DealNotificationDispatcher.dismissFestiveScopePrompt(appContext)
            }
        }
    }

    companion object {
        const val EXTRA_WINDOW_ID = "extra_festive_window_id"
        const val ACTION_FESTIVE_ACCELERATE = "com.travelroulette24.action.FESTIVE_ACCELERATE"
        const val ACTION_FESTIVE_KEEP_6H = "com.travelroulette24.action.FESTIVE_KEEP_6H"
        const val ACTION_FESTIVE_SCOPE_WISHLIST = "com.travelroulette24.action.FESTIVE_SCOPE_WISHLIST"
        const val ACTION_FESTIVE_SCOPE_KM_BUDGET = "com.travelroulette24.action.FESTIVE_SCOPE_KM_BUDGET"
        const val ACTION_FESTIVE_SCOPE_KM_UNLIMITED = "com.travelroulette24.action.FESTIVE_SCOPE_KM_UNLIMITED"
    }
}
