package com.example.travelroulette24.festive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FestiveBridgeDetectorTest {

    @Test
    fun `isolated single midweek holiday does not qualify as a festive getaway`() {
        // 2026-05-06 is a Wednesday
        val today = LocalDate.of(2026, 5, 4)
        val holidays = listOf(
            PublicHoliday(dateIso = "2026-05-06", localName = "Feriado Local", name = "Local Holiday")
        )

        val bridges = FestiveBridgeDetector.findQualifyingBridges(
            today = today,
            countryCode = "ES",
            holidays = holidays,
            personalDaysOff = emptySet()
        )
        assertTrue(bridges.isEmpty())

        val hint = FestiveBridgeDetector.findNextIsolatedHolidayHint(
            today = today,
            holidays = holidays,
            personalDaysOff = emptySet()
        )
        assertNotNull(hint)
        assertEquals(LocalDate.of(2026, 5, 6), hint?.date)
        assertEquals(listOf(LocalDate.of(2026, 5, 4), LocalDate.of(2026, 5, 5)), hint?.suggestedBridgeDates)
    }

    @Test
    fun `thursday holiday becomes 4-day bridge when user adds friday personal day off`() {
        // 2026-05-07 is Thursday; 2026-05-08 is Friday; May 9-10 weekend
        val today = LocalDate.of(2026, 5, 1)
        val holidays = listOf(
            PublicHoliday(dateIso = "2026-05-07", localName = "Día Festivo", name = "Public Holiday")
        )

        val withoutPersonal = FestiveBridgeDetector.findQualifyingBridges(
            today = today,
            countryCode = "ES",
            holidays = holidays,
            personalDaysOff = emptySet()
        )
        assertTrue(withoutPersonal.isEmpty())

        val withFridayPersonal = FestiveBridgeDetector.findQualifyingBridges(
            today = today,
            countryCode = "ES",
            holidays = holidays,
            personalDaysOff = setOf(LocalDate.of(2026, 5, 8))
        )
        assertEquals(1, withFridayPersonal.size)
        val bridge = withFridayPersonal.first()
        assertEquals(LocalDate.of(2026, 5, 7), bridge.startDate)
        assertEquals(LocalDate.of(2026, 5, 10), bridge.endDate)
        assertEquals(4, bridge.totalDays)
        assertEquals(1, bridge.officialHolidayCount)
        assertEquals(1, bridge.personalDaysUsed)
    }

    @Test
    fun `friday or monday holiday connects with weekend into 3-day bridge automatically`() {
        // 2026-05-01 is Friday; 2026-05-25 is Monday
        val today = LocalDate.of(2026, 4, 29)
        val holidays = listOf(
            PublicHoliday(dateIso = "2026-05-01", localName = "Día del Trabajador", name = "Labour Day"),
            PublicHoliday(dateIso = "2026-05-25", localName = "Lunes Festivo", name = "Monday Holiday")
        )

        val bridges = FestiveBridgeDetector.findQualifyingBridges(
            today = today,
            countryCode = "ES",
            holidays = holidays,
            personalDaysOff = emptySet(),
            lookaheadDays = 35
        )
        assertEquals(2, bridges.size)
        assertEquals(LocalDate.of(2026, 5, 1), bridges[0].startDate)
        assertEquals(LocalDate.of(2026, 5, 3), bridges[0].endDate)
        assertEquals(3, bridges[0].totalDays)

        assertEquals(LocalDate.of(2026, 5, 23), bridges[1].startDate)
        assertEquals(LocalDate.of(2026, 5, 25), bridges[1].endDate)
        assertEquals(3, bridges[1].totalDays)
    }

    @Test
    fun `plain weekend without holidays or personal leave returns no festive bridge`() {
        val bridge = FestiveBridgeDetector.findNextQualifyingBridge(
            today = LocalDate.of(2026, 6, 1),
            countryCode = "FR",
            holidays = emptyList(),
            personalDaysOff = emptySet()
        )
        assertNull(bridge)
    }

    @Test
    fun `regional filter keeps nationwide holidays and matching adminArea while excluding other regions`() {
        val raw = listOf(
            PublicHoliday("2026-05-01", "Fiesta del Trabajo", "Labour Day", counties = emptyList()),
            PublicHoliday("2026-05-02", "Comunidad de Madrid", "Madrid Day", counties = listOf("ES-MD")),
            PublicHoliday("2026-09-11", "Diada Nacional", "Catalonia Day", counties = listOf("ES-CT"))
        )

        val madridHolidays = FestiveBridgeDetector.filterHolidaysForRegion(raw, "Comunidad de Madrid")
        assertEquals(2, madridHolidays.size)
        assertTrue(madridHolidays.any { it.dateIso == "2026-05-01" })
        assertTrue(madridHolidays.any { it.dateIso == "2026-05-02" })
        assertTrue(madridHolidays.none { it.dateIso == "2026-09-11" })
    }

    @Test
    fun `calendar parsers extract public holidays from NagerDate and OpenHolidays payloads`() {
        val nagerJson = """
            [
              {"date":"2026-12-08","localName":"Inmaculada Concepción","name":"Immaculate Conception","counties":null,"types":["Public"]},
              {"date":"2026-05-02","localName":"Día de Madrid","name":"Madrid Day","counties":["ES-MD"],"types":["Public"]}
            ]
        """.trimIndent()
        val parsedNager = HolidayCalendarService.parseNagerDateJson(nagerJson)
        assertEquals(2, parsedNager.size)
        assertEquals("Inmaculada Concepción", parsedNager[0].localName)
        assertEquals(listOf("ES-MD"), parsedNager[1].counties)

        val openJson = """
            [
              {"startDate":"2026-10-12","name":[{"language":"ES","text":"Fiesta Nacional de España"}],"subdivisions":[{"code":"ES-MD"}]}
            ]
        """.trimIndent()
        val parsedOpen = HolidayCalendarService.parseOpenHolidaysJson(openJson)
        assertEquals(1, parsedOpen.size)
        assertEquals("2026-10-12", parsedOpen[0].dateIso)
        assertEquals("Fiesta Nacional de España", parsedOpen[0].localName)
        assertEquals(listOf("ES-MD"), parsedOpen[0].counties)
    }
}
