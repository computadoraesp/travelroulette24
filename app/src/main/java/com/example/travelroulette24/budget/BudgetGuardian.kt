package com.example.travelroulette24.budget

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Travel Budget Guardian for TravelRoulette24.
 *
 * Protects the user's budget across all travel modes:
 * - Budget is set per trip (one-way leg) and/or per round trip.
 * - Filters travel options so only budget-compliant ones are shown.
 * - Supports "Budget Roulette": only budget-compliant options enter the wheel.
 * - Works per leg for multi-leg (travel-chained) journeys.
 * - No registration: persisted locally on device via [BudgetStorage].
 */
object BudgetGuardian {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    data class Budget(
        val maxPerTrip: Double? = null,      // one-way / single leg limit
        val maxPerRoundTrip: Double? = null, // round-trip limit
        val maxChainStep: Double? = null,    // per step limit in a chain
        val enabled: Boolean = false
    )

    /** Lightweight local persistence abstraction (e.g. SharedPreferences/DataStore-backed). */
    interface BudgetStorage {
        fun load(): String?
        fun save(json: String)
    }

    /**
     * Device-local budget controller. The budget never leaves the device —
     * no registration, no server.
     */
    class BudgetController(private val storage: BudgetStorage) {
        fun getBudget(): Budget? = storage.load()?.takeIf { it.isNotBlank() }?.let {
            try { json.decodeFromString<Budget>(it) } catch (_: Exception) { null }
        }

        fun setBudget(budget: Budget) = storage.save(json.encodeToString(budget))

        fun clearBudget() = storage.save("")
    }

    // ---------------- Filtering ----------------

    /**
     * Returns true when the option price fits the active budget limits.
     * Calculated even if the budget is not 'enabled', as it drives the 
     * 'isBudgetFriendly' flag in the engine.
     */
    fun fitsBudget(budget: Budget?, price: Double, isRoundTrip: Boolean): Boolean {
        return budget == null || if (isRoundTrip) {
            budget.maxPerRoundTrip?.let { price <= it } ?: budget.maxPerTrip?.let { price <= it } ?: true
        } else {
            val limit = budget.maxPerTrip ?: budget.maxChainStep
            limit?.let { price <= it } ?: true
        }
    }

    /**
     * Filters options (e.g. engine results) down to only those within budget.
     * Only filters if budget. Enabled is true.
     */
    fun <T> filterWithinBudget(
        budget: Budget?,
        options: List<T>,
        isRoundTrip: (T) -> Boolean,
        price: (T) -> Double
    ): List<T> {
        if (budget?.enabled != true) return options
        return options.filter { fitsBudget(budget, price(it), isRoundTrip(it)) }
    }
}