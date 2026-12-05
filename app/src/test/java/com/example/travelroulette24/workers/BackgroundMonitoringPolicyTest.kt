package com.example.travelroulette24.workers

import com.example.travelroulette24.PreferenceHelper
import com.example.travelroulette24.PreferenceHelper.BackgroundMonitoringMode
import com.example.travelroulette24.PreferenceHelper.FurtiveSearchFocus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundMonitoringPolicyTest {

    @Test
    fun `scheduler disables passive and wishlist-only furtive when user has no desired destinations`() {
        val passivePlan = DealAlertScheduler.buildSchedulePlan(
            emptyList(),
            BackgroundMonitoringMode.PASSIVE,
            FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET
        )
        val furtiveWishlistPlan = DealAlertScheduler.buildSchedulePlan(
            emptyList(),
            BackgroundMonitoringMode.FURTIVE,
            FurtiveSearchFocus.WISHLIST_ONLY
        )

        assertFalse(passivePlan.shouldRun)
        assertFalse(furtiveWishlistPlan.shouldRun)
    }

    @Test
    fun `scheduler runs furtive 15m without wishlist for km-per-money focus inside or outside budget`() {
        val inBudgetPlan = DealAlertScheduler.buildSchedulePlan(
            emptyList(),
            BackgroundMonitoringMode.FURTIVE,
            FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET
        )
        val unlimitedPlan = DealAlertScheduler.buildSchedulePlan(
            emptyList(),
            BackgroundMonitoringMode.FURTIVE,
            FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED
        )

        assertTrue(inBudgetPlan.shouldRun)
        assertEquals(15L, inBudgetPlan.intervalMinutes)
        assertFalse(inBudgetPlan.requiresBatteryNotLow)

        assertTrue(unlimitedPlan.shouldRun)
        assertEquals(15L, unlimitedPlan.intervalMinutes)
        assertFalse(unlimitedPlan.requiresBatteryNotLow)
    }

    @Test
    fun `scheduler uses 6h battery-saving plan in passive mode when desired destinations exist`() {
        val plan = DealAlertScheduler.buildSchedulePlan(listOf("LIS"), BackgroundMonitoringMode.PASSIVE)

        assertTrue(plan.shouldRun)
        assertEquals(360L, plan.intervalMinutes)
        assertEquals(360L, plan.initialDelayMinutes)
        assertTrue(plan.requiresBatteryNotLow)
    }

    @Test
    fun `scheduler uses 15m intensive plan in furtive mode when desired destinations exist`() {
        val plan = DealAlertScheduler.buildSchedulePlan(listOf("LIS", "FCO"), BackgroundMonitoringMode.FURTIVE)

        assertTrue(plan.shouldRun)
        assertEquals(15L, plan.intervalMinutes)
        assertEquals(0L, plan.initialDelayMinutes)
        assertFalse(plan.requiresBatteryNotLow)
    }

    @Test
    fun `passive plus festive keeps 6h by default or accelerates to 15m when user approved bridge acceleration`() {
        val noWishlistPassiveFestive = DealAlertScheduler.buildSchedulePlan(
            favoriteDestinations = emptyList(),
            mode = BackgroundMonitoringMode.PASSIVE,
            festiveModeEnabled = true,
            hasActiveFestiveBridge = true,
            festiveCadence = PreferenceHelper.FestiveBridgeCadence.UNDECIDED,
            festiveScope = PreferenceHelper.FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET
        )
        assertTrue(noWishlistPassiveFestive.shouldRun)
        assertEquals(360L, noWishlistPassiveFestive.intervalMinutes)
        assertTrue(noWishlistPassiveFestive.requiresBatteryNotLow)

        val acceleratedPlan = DealAlertScheduler.buildSchedulePlan(
            favoriteDestinations = listOf("MAD"),
            mode = BackgroundMonitoringMode.PASSIVE,
            festiveModeEnabled = true,
            hasActiveFestiveBridge = true,
            festiveCadence = PreferenceHelper.FestiveBridgeCadence.ACCELERATE_15M,
            festiveScope = PreferenceHelper.FestiveSearchScope.WISHLIST_ONLY
        )
        assertTrue(acceleratedPlan.shouldRun)
        assertEquals(15L, acceleratedPlan.intervalMinutes)
        assertEquals(0L, acceleratedPlan.initialDelayMinutes)
        assertFalse(acceleratedPlan.requiresBatteryNotLow)

        val keep6hPlan = DealAlertScheduler.buildSchedulePlan(
            favoriteDestinations = listOf("MAD"),
            mode = BackgroundMonitoringMode.PASSIVE,
            festiveModeEnabled = true,
            hasActiveFestiveBridge = true,
            festiveCadence = PreferenceHelper.FestiveBridgeCadence.KEEP_6H,
            festiveScope = PreferenceHelper.FestiveSearchScope.MAX_KM_PER_MONEY_UNLIMITED
        )
        assertTrue(keep6hPlan.shouldRun)
        assertEquals(360L, keep6hPlan.intervalMinutes)
        assertTrue(keep6hPlan.requiresBatteryNotLow)
    }

    @Test
    fun `furtive wishlist-only combined with festive km-money scope runs without wishlist`() {
        val plan = DealAlertScheduler.buildSchedulePlan(
            favoriteDestinations = emptyList(),
            mode = BackgroundMonitoringMode.FURTIVE,
            furtiveFocus = FurtiveSearchFocus.WISHLIST_ONLY,
            festiveModeEnabled = true,
            hasActiveFestiveBridge = true,
            festiveScope = PreferenceHelper.FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET
        )
        assertTrue(plan.shouldRun)
        assertEquals(15L, plan.intervalMinutes)
        assertFalse(plan.requiresBatteryNotLow)
    }

    @Test
    fun `furtive 12h reminder triggers only after 12 continuous hours in furtive mode`() {
        val startedAt = 1_000_000L
        val elevenHoursLater = startedAt + (11L * 60L * 60L * 1000L)
        val twelveHoursLater = startedAt + PreferenceHelper.FURTIVE_REMINDER_THRESHOLD_MS

        assertFalse(
            PreferenceHelper.hasFurtive12hElapsed(
                mode = BackgroundMonitoringMode.FURTIVE,
                startedAtMs = startedAt,
                nowMs = elevenHoursLater
            )
        )
        assertTrue(
            PreferenceHelper.hasFurtive12hElapsed(
                mode = BackgroundMonitoringMode.FURTIVE,
                startedAtMs = startedAt,
                nowMs = twelveHoursLater
            )
        )
        assertFalse(
            PreferenceHelper.hasFurtive12hElapsed(
                mode = BackgroundMonitoringMode.PASSIVE,
                startedAtMs = startedAt,
                nowMs = twelveHoursLater
            )
        )
    }
}
