package com.example.travelroulette24.data

import android.content.Context
import android.content.SharedPreferences
import com.example.travelroulette24.budget.BudgetGuardian
import com.example.travelroulette24.data.byok.ApiCredentialsManager
import com.example.travelroulette24.data.byok.ApiQuotaGovernor
import com.example.travelroulette24.data.byok.ByokTravelService
import com.example.travelroulette24.engine.TravelIntelligenceEngine
import com.example.travelroulette24.location.LocalLocationHubResolver
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever
import java.time.Instant

class TravelRepositoryTest {

    private val now = Instant.parse("2026-09-20T12:00:00Z")
    private val json = Json { ignoreUnknownKeys = true }

    private fun sampleFlights(): JsonArray = json.parseToJsonElement(
        """
        [
          {"originHub":"CDG","destinationHub":"BCN","price":18.0,
           "departureTime":"2026-09-20T14:00:00Z","returnTime":null,
           "checkInOnline":true,"deepLink":"https://book.example/1","mode":"flight"}
        ]
        """.trimIndent()
    ).jsonArray

    private fun sampleTrains(): JsonArray = json.parseToJsonElement(
        """
        [
          {"originHub":"GDL","destinationHub":"LYS","price":95.0,
           "departureTime":"2026-09-20T15:00:00Z","returnTime":null,
           "checkInOnline":false,"deepLink":"https://book.example/2","mode":"train"}
        ]
        """.trimIndent()
    ).jsonArray

    private fun createInMemoryByokService(): Pair<ByokTravelService, ApiQuotaGovernor> {
        val context = Mockito.mock(Context::class.java)
        val prefs = Mockito.mock(SharedPreferences::class.java)
        val editor = Mockito.mock(SharedPreferences.Editor::class.java)
        val store = mutableMapOf<String, Any>()

        whenever(context.getSharedPreferences(any(), any())).thenReturn(prefs)
        whenever(prefs.edit()).thenReturn(editor)
        whenever(editor.putBoolean(any(), any())).thenAnswer { inv ->
            store[inv.getArgument(0)] = inv.getArgument<Boolean>(1)
            editor
        }
        whenever(editor.putString(any(), any())).thenAnswer { inv ->
            store[inv.getArgument(0)] = inv.getArgument<String>(1)
            editor
        }
        whenever(editor.putInt(any(), any())).thenAnswer { inv ->
            store[inv.getArgument(0)] = inv.getArgument<Int>(1)
            editor
        }
        whenever(prefs.getBoolean(any(), any())).thenAnswer { inv ->
            store[inv.getArgument(0)] as? Boolean ?: inv.getArgument(1)
        }
        whenever(prefs.getString(any(), any())).thenAnswer { inv ->
            store[inv.getArgument(0)] as? String ?: inv.getArgument(1)
        }
        whenever(prefs.getInt(any(), any())).thenAnswer { inv ->
            store[inv.getArgument(0)] as? Int ?: inv.getArgument(1)
        }

        val credentials = ApiCredentialsManager(context).apply {
            openHafasEnabled = false
        }
        val quotaGovernor = ApiQuotaGovernor(context)
        return ByokTravelService(credentials, quotaGovernor) to quotaGovernor
    }

    @Test
    fun `buildEngineInputFromCoordinates assembles full pipeline via local on-device resolver`() = runTest {
        val mockContext = Mockito.mock(Context::class.java)
        val resolver = LocalLocationHubResolver(mockContext)
        val repo = TravelRepository(localResolver = resolver, isRealModeProvider = { false })

        val input = repo.buildEngineInputFromCoordinates(
            latitude = 48.8566,
            longitude = 2.3522,
            mode = "one_way",
            passengers = 1,
            stayMinHours = 24,
            stayMaxHours = 72,
            departureWindowHours = 24
        )

        val obj = Json.parseToJsonElement(input).jsonObject
        assertEquals("Paris", obj["city"]!!.toString().trim('"'))
        assertTrue(obj.containsKey("transportationHubs"))
        assertTrue(obj.containsKey("historicalPriceData"))
        assertTrue(obj.containsKey("realTimeOptions"))
    }

    @Test
    fun `demo mode generates simulated offers without calling live BYOK service`() = runTest {
        val (byokService, quotaGovernor) = createInMemoryByokService()
        // Seed live BYOK cache with sentinel offers; demo mode must ignore them
        quotaGovernor.putCachedOffers("flights_Bercy-CDG-GDL_one_way_24_72_24", sampleFlights())
        quotaGovernor.putCachedOffers("trains_Bercy-CDG-GDL_one_way_24_72", sampleTrains())

        val repo = TravelRepository(
            byokService = byokService,
            isRealModeProvider = { false }
        )

        val input = repo.buildEngineInputFromCoordinates(
            latitude = 40.4168,
            longitude = -3.7038,
            mode = "one_way",
            passengers = 1,
            stayMinHours = 24,
            stayMaxHours = 72,
            departureWindowHours = 24
        )

        assertEquals(TravelRepository.DataSourceOrigin.DEMO_SIMULATION, repo.lastOrigin)
        val obj = Json.parseToJsonElement(input).jsonObject
        val realTime = obj["realTimeOptions"] as JsonArray
        assertTrue("Demo mode should produce simulated offers", realTime.isNotEmpty())
        assertFalse(
            "Demo mode must not return live BYOK offers",
            realTime.any { it.jsonObject["deepLink"]?.toString()?.contains("book.example") == true }
        )
    }

    @Test
    fun `real mode with no live offers returns empty options and never falls back to demo`() = runTest {
        val repo = TravelRepository(
            byokService = null,
            isRealModeProvider = { true }
        )

        val input = repo.buildEngineInputFromCoordinates(
            latitude = 40.4168,
            longitude = -3.7038,
            mode = "one_way",
            passengers = 1,
            stayMinHours = 24,
            stayMaxHours = 72,
            departureWindowHours = 24
        )

        assertEquals(TravelRepository.DataSourceOrigin.REAL_NO_DATA, repo.lastOrigin)
        val obj = Json.parseToJsonElement(input).jsonObject
        val realTime = obj["realTimeOptions"] as JsonArray
        assertTrue("Real mode must stay strictly empty when live sources have no offers", realTime.isEmpty())
    }

    @Test
    fun `real mode with live BYOK offers sets REAL_LIVE origin and runs engine`() = runTest {
        val (byokService, quotaGovernor) = createInMemoryByokService()
        quotaGovernor.putCachedOffers("flights_Bercy-CDG-GDL_one_way_24_72_24", sampleFlights())
        quotaGovernor.putCachedOffers("trains_Bercy-CDG-GDL_one_way_24_72", sampleTrains())

        val repo = TravelRepository(
            byokService = byokService,
            isRealModeProvider = { true }
        )
        val input = repo.buildEngineInputFromCoordinates(48.8566, 2.3522, "one_way", 1, 24, 72, 24)
        assertEquals(TravelRepository.DataSourceOrigin.REAL_LIVE, repo.lastOrigin)

        val output = repo.generateTop20(input, now)
        val parsed = json.decodeFromString(TravelIntelligenceEngine.EngineOutput.serializer(), output)
        assertEquals("Paris", parsed.originCity)
        assertEquals(2, parsed.results.size)
    }

    @Test
    fun `real mode uses local sqlite priceHistoryDb and BudgetGuardian checks group totalPrice`() = runTest {
        val (byokService, quotaGovernor) = createInMemoryByokService()
        quotaGovernor.putCachedOffers("flights_Bercy-CDG-GDL_one_way_24_72_24", sampleFlights())
        quotaGovernor.putCachedOffers("trains_Bercy-CDG-GDL_one_way_24_72", sampleTrains())

        val mockDb = Mockito.mock(FavoritePriceHistoryDb::class.java)
        whenever(mockDb.getAllHistory()).thenReturn(
            mapOf(
                "BCN" to FavoritePriceHistoryDb.HistoricalPriceRecord(
                    destinationHub = "BCN",
                    lowestPrice = 20.0,
                    lastPrice = 32.0,
                    observations = 3,
                    updatedAt = 1000L
                )
            )
        )

        val repo = TravelRepository(
            byokService = byokService,
            priceHistoryDb = mockDb,
            isRealModeProvider = { true }
        )
        val input = repo.buildEngineInputFromCoordinates(48.8566, 2.3522, "one_way", 2, 24, 72, 24)
        val output = repo.generateTop20(input, now)
        val parsed = json.decodeFromString(TravelIntelligenceEngine.EngineOutput.serializer(), output)

        val bcn = parsed.results.first { it.destinationHub == "BCN" }
        assertTrue("Local SQLite record low (20 EUR) should flag 18 EUR offer as historical opportunity", bcn.isOpportunity)
        assertEquals(36.0, bcn.totalPrice, 0.01)

        // 18 * 2 = 36 > budget 30 -> excluded even though single seat (18) <= 30
        val tightBudget = BudgetGuardian.filterWithinBudget(
            BudgetGuardian.Budget(maxPerTrip = 30.0, enabled = true),
            parsed.results,
            isRoundTrip = { it.returnTime != null },
            price = { it.totalPrice }
        )
        assertTrue(tightBudget.isEmpty())

        val okBudget = BudgetGuardian.filterWithinBudget(
            BudgetGuardian.Budget(maxPerTrip = 40.0, enabled = true),
            parsed.results,
            isRoundTrip = { it.returnTime != null },
            price = { it.totalPrice }
        )
        assertEquals(listOf("BCN"), okBudget.map { it.destinationHub })
    }
}