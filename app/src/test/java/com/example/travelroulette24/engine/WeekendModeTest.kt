package com.example.travelroulette24.engine

import com.example.travelroulette24.data.DemoTravelDataSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class WeekendModeTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun availabilityGate_allowsOnlyThursdayAndFridayBeforeCutoff() {
        val zone = ZoneOffset.UTC
        // 2026-11-23 = Monday, 24 = Tuesday, 25 = Wednesday, 26 = Thursday, 27 = Friday, 28 = Saturday, 29 = Sunday
        assertFalse(WeekendModeHelper.isWeekendModeAvailable(Instant.parse("2026-11-23T12:00:00Z"), zone))
        assertFalse(WeekendModeHelper.isWeekendModeAvailable(Instant.parse("2026-11-24T15:00:00Z"), zone))
        assertFalse(WeekendModeHelper.isWeekendModeAvailable(Instant.parse("2026-11-25T23:59:00Z"), zone))

        assertTrue(WeekendModeHelper.isWeekendModeAvailable(Instant.parse("2026-11-26T00:01:00Z"), zone))
        assertTrue(WeekendModeHelper.isWeekendModeAvailable(Instant.parse("2026-11-26T23:59:00Z"), zone))
        assertTrue(WeekendModeHelper.isWeekendModeAvailable(Instant.parse("2026-11-27T18:00:00Z"), zone))
        assertFalse(WeekendModeHelper.isWeekendModeAvailable(Instant.parse("2026-11-27T22:35:00Z"), zone))

        assertFalse(WeekendModeHelper.isWeekendModeAvailable(Instant.parse("2026-11-28T10:00:00Z"), zone))
        assertFalse(WeekendModeHelper.isWeekendModeAvailable(Instant.parse("2026-11-29T18:00:00Z"), zone))
    }

    @Test
    fun engine_filtersStrictlyFridayAfterWorkOutboundAndSundayNightOrMondayDawnReturn() {
        // Thursday morning
        val thursdayNow = Instant.parse("2026-11-26T09:00:00Z")

        val options = listOf(
            // Valid 1: Friday 18:30 -> Sunday 21:30
            TravelIntelligenceEngine.RealTimeOption(
                originHub = "MAD", destinationHub = "LIS", price = 59.0,
                departureTime = "2026-11-27T18:30:00Z", returnTime = "2026-11-29T21:30:00Z",
                checkInOnline = true, deepLink = "https://example.com/1", mode = "flight"
            ),
            // Valid 2: Friday 20:15 -> Monday 06:15 (back in time for work)
            TravelIntelligenceEngine.RealTimeOption(
                originHub = "MAD", destinationHub = "OPO", price = 49.0,
                departureTime = "2026-11-27T20:15:00Z", returnTime = "2026-11-30T06:15:00Z",
                checkInOnline = true, deepLink = "https://example.com/2", mode = "flight"
            ),
            // Invalid: Friday morning (during work)
            TravelIntelligenceEngine.RealTimeOption(
                originHub = "MAD", destinationHub = "BCN", price = 25.0,
                departureTime = "2026-11-27T10:00:00Z", returnTime = "2026-11-29T21:00:00Z",
                checkInOnline = true, deepLink = "https://example.com/3", mode = "flight"
            ),
            // Invalid: Sunday afternoon return (too early)
            TravelIntelligenceEngine.RealTimeOption(
                originHub = "MAD", destinationHub = "FCO", price = 35.0,
                departureTime = "2026-11-27T19:00:00Z", returnTime = "2026-11-29T14:00:00Z",
                checkInOnline = true, deepLink = "https://example.com/4", mode = "flight"
            ),
            // Invalid: Monday 09:30 return (too late for work)
            TravelIntelligenceEngine.RealTimeOption(
                originHub = "MAD", destinationHub = "AMS", price = 39.0,
                departureTime = "2026-11-27T19:00:00Z", returnTime = "2026-11-30T09:30:00Z",
                checkInOnline = true, deepLink = "https://example.com/5", mode = "flight"
            )
        )

        val input = TravelIntelligenceEngine.EngineInput(
            city = "Madrid",
            transportationHubs = TravelIntelligenceEngine.TransportationHubs(airports = listOf("MAD")),
            mode = "round_trip",
            passengers = 1,
            stayDurationHours = TravelIntelligenceEngine.StayDurationHours(24, 72),
            departureWindowHours = 48,
            realTimeOptions = options,
            weekendMode = true,
            timeZoneId = "UTC"
        )

        val outJson = TravelIntelligenceEngine.generate(
            json.encodeToString(TravelIntelligenceEngine.EngineInput.serializer(), input),
            nowUtc = thursdayNow
        )
        val out = json.decodeFromString(TravelIntelligenceEngine.EngineOutput.serializer(), outJson)
        assertEquals(listOf("OPO", "LIS"), out.results.map { it.destinationHub })

        // Same input evaluated on Tuesday must return empty results due to Thursday gate
        val tuesdayOutJson = TravelIntelligenceEngine.generate(
            json.encodeToString(TravelIntelligenceEngine.EngineInput.serializer(), input),
            nowUtc = Instant.parse("2026-11-24T09:00:00Z")
        )
        val tuesdayOut = json.decodeFromString(TravelIntelligenceEngine.EngineOutput.serializer(), tuesdayOutJson)
        assertTrue(tuesdayOut.results.isEmpty())
    }

    @Test
    fun demoTravelDataSource_generatesValidWeekendSchedulesWhenEnabledOnThursday() {
        val thursdayNow = Instant.parse("2026-11-26T11:00:00Z")
        val demo = DemoTravelDataSource.generateDemoOptions(
            originHubs = listOf("MAD", "Atocha"),
            mode = "round_trip",
            stayMinHours = 24,
            stayMaxHours = 72,
            departureWindowHours = 48,
            now = thursdayNow,
            weekendMode = true,
            zoneId = ZoneOffset.UTC
        ).jsonArray

        assertTrue(demo.isNotEmpty())
        assertTrue(
            demo.all { el ->
                val obj = el.jsonObject
                val dep = Instant.parse(obj["departureTime"]!!.jsonPrimitive.content)
                val ret = Instant.parse(obj["returnTime"]!!.jsonPrimitive.content)
                WeekendModeHelper.matchesWeekendWindow(dep, ret, thursdayNow, ZoneOffset.UTC)
            }
        )
    }
}
