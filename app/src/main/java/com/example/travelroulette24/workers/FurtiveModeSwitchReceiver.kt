package com.example.travelroulette24.workers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.travelroulette24.PreferenceHelper
import com.example.travelroulette24.utils.DealNotificationDispatcher

/**
 * Handles the quick action on the 12-hour Furtive Mode reminder notification,
 * allowing the user to switch back to battery-friendly Passive Mode (6h) in one tap.
 */
class FurtiveModeSwitchReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_SWITCH_TO_PASSIVE) return
        val appContext = context.applicationContext
        PreferenceHelper.init(appContext)
        PreferenceHelper.setBackgroundMonitoringMode(PreferenceHelper.BackgroundMonitoringMode.PASSIVE)
        DealAlertScheduler.syncSchedule(appContext)
        DealNotificationDispatcher.dismissFurtive12hReminder(appContext)
    }

    companion object {
        const val ACTION_SWITCH_TO_PASSIVE = "com.travelroulette24.action.SWITCH_TO_PASSIVE"
    }
}
