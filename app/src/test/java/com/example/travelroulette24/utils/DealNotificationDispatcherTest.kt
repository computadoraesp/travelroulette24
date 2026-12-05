package com.example.travelroulette24.utils

import com.example.travelroulette24.PreferenceHelper.FurtiveSearchFocus
import com.example.travelroulette24.budget.BudgetGuardian
import com.example.travelroulette24.engine.TravelIntelligenceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DealNotificationDispatcherTest {

    private fun offer(
        dest: String,
        price: Double,
        isOpportunity: Boolean = false
    ) = TravelIntelligenceEngine.ResultItem(
        mode = "flight",
        originHub = "MAD",
        destinationHub = dest,
        price = price,
        departureTime = "2026-06-16T10:00:00Z",
        returnTime = null,
        checkInOnline = true,
        isOpportunity = isOpportunity,
        isBudgetFriendly = price <= 80.0,
        deepLink = "https://example.com"
    )

    @Test
    fun `findLatentWishlistDeals triggers when wishlist destination fits active budget`() {
        val lisCheap = offer("LIS", price = 45.0)
        val bcnExpensive = offer("BCN", price = 140.0)
        val cdgNotWishlist = offer("CDG", price = 25.0, isOpportunity = true)

        val budget = BudgetGuardian.Budget(
            maxPerTrip = 80.0,
            maxPerRoundTrip = 144.0,
            maxChainStep = 80.0,
            enabled = true
        )

        val matches = DealNotificationDispatcher.findLatentWishlistDeals(
            results = listOf(lisCheap, bcnExpensive, cdgNotWishlist),
            favoriteDestinations = listOf("LIS", "BCN"),
            budget = budget
        )

        assertEquals(listOf(lisCheap), matches)
    }

    @Test
    fun `findLatentWishlistDeals triggers when offer beats historical acceptance even above budget`() {
        val romaHistDeal = offer("FCO", price = 95.0, isOpportunity = false)
        val budget = BudgetGuardian.Budget(
            maxPerTrip = 70.0,
            maxPerRoundTrip = 126.0,
            maxChainStep = 70.0,
            enabled = true
        )

        val matches = DealNotificationDispatcher.findLatentWishlistDeals(
            results = listOf(romaHistDeal),
            favoriteDestinations = listOf("FCO"),
            budget = budget,
            historicalLowByHub = mapOf("FCO" to 90.0),
            tolerancePercent = 15 // maxAcceptable = 103.50
        )

        assertTrue(matches.contains(romaHistDeal))
    }

    @Test
    fun `findLatentWishlistDeals without budget triggers on historical opportunity and ignores overpriced non-deals`() {
        val fcoOpportunity = offer("FCO", price = 120.0, isOpportunity = true)
        val bcnOverpriced = offer("BCN", price = 220.0, isOpportunity = false)

        val matches = DealNotificationDispatcher.findLatentWishlistDeals(
            results = listOf(fcoOpportunity, bcnOverpriced),
            favoriteDestinations = listOf("FCO", "BCN"),
            budget = null,
            historicalLowByHub = mapOf("FCO" to 80.0, "BCN" to 70.0),
            tolerancePercent = 15
        )

        assertEquals(listOf(fcoOpportunity), matches)
    }

    @Test
    fun `filterDealsToDesiredDestinations keeps only offers matching desired destinations`() {
        val fcoDeal = offer("FCO", price = 45.0, isOpportunity = true)
        val cdgDeal = offer("CDG", price = 19.0, isOpportunity = true)

        val filtered = DealNotificationDispatcher.filterDealsToDesiredDestinations(
            deals = listOf(fcoDeal, cdgDeal),
            favoriteDestinations = listOf("FCO")
        )

        assertEquals(listOf(fcoDeal), filtered)
        assertTrue(
            DealNotificationDispatcher.filterDealsToDesiredDestinations(
                deals = listOf(fcoDeal, cdgDeal),
                favoriteDestinations = emptyList()
            ).isEmpty()
        )
    }

    @Test
    fun `findFurtiveKmValueDeals in budget excludes over-budget deals and ranks by highest km per euro`() {
        // MAD->IST ~2740 km @ 65€ (~42.1 km/€) vs MAD->LIS ~503 km @ 30€ (~16.7 km/€) vs MAD->DXB ~5650 km @ 120€ (over 80€ budget)
        val lisCheap = offer("LIS", price = 30.0)
        val istBestInBudget = offer("IST", price = 65.0)
        val dxbOutsideBudget = offer("DXB", price = 120.0)

        val budget = BudgetGuardian.Budget(
            maxPerTrip = 80.0,
            maxPerRoundTrip = 144.0,
            maxChainStep = 80.0,
            enabled = true
        )

        val ranked = DealNotificationDispatcher.findFurtiveKmValueDeals(
            results = listOf(lisCheap, istBestInBudget, dxbOutsideBudget),
            focus = FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET,
            budget = budget
        )

        assertEquals(listOf(istBestInBudget, lisCheap), ranked)
    }

    @Test
    fun `findFurtiveKmValueDeals unlimited ignores budget cap and picks global best km per euro`() {
        val lisCheap = offer("LIS", price = 30.0) // ~16.7 km/€
        val dxbOutsideBudget = offer("DXB", price = 120.0) // ~47.1 km/€

        val budget = BudgetGuardian.Budget(
            maxPerTrip = 80.0,
            maxPerRoundTrip = 144.0,
            maxChainStep = 80.0,
            enabled = true
        )

        val ranked = DealNotificationDispatcher.findFurtiveKmValueDeals(
            results = listOf(lisCheap, dxbOutsideBudget),
            focus = FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED,
            budget = budget
        )

        assertEquals(dxbOutsideBudget, ranked.first())
    }

    @Test
    fun `findFurtiveKmValueDeals returns empty when focus is wishlist only`() {
        val istDeal = offer("IST", price = 55.0)
        val ranked = DealNotificationDispatcher.findFurtiveKmValueDeals(
            results = listOf(istDeal),
            focus = FurtiveSearchFocus.WISHLIST_ONLY,
            budget = null
        )

        assertTrue(ranked.isEmpty())
    }
}
