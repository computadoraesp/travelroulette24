package com.example.travelroulette24.festive

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/**
 * Pure JVM evaluator that detects qualifying multi-day festive getaways ("puentes").
 *
 * Rules:
 * - An isolated single holiday (e.g. a lone Wednesday) does NOT qualify by itself.
 * - A festive getaway qualifies if and only if a holiday or personal day off connects with
 *   a weekend (e.g. Friday/Monday), adjacent holidays, or the user's [personalDaysOff] to form
 *   a contiguous non-working run of at least 3 days.
 */
object FestiveBridgeDetector {

    fun filterHolidaysForRegion(
        holidays: List<PublicHoliday>,
        adminArea: String?
    ): List<PublicHoliday> {
        if (holidays.isEmpty()) return emptyList()
        val normalizedAdmin = normalizeToken(adminArea.orEmpty())
        val deduped = linkedMapOf<String, PublicHoliday>()

        holidays.forEach { holiday ->
            val parsedDate = runCatching { LocalDate.parse(holiday.dateIso) }.getOrNull() ?: return@forEach
            val isNationwide = holiday.counties.isEmpty()
            val matchesRegion = if (isNationwide) {
                true
            } else if (normalizedAdmin.isBlank()) {
                false
            } else {
                holiday.counties.any { countyCode ->
                    val regionSuffix = countyCode.substringAfter("-", countyCode)
                    val normalizedSuffix = normalizeToken(regionSuffix)
                    val normalizedCounty = normalizeToken(countyCode)
                    normalizedAdmin.contains(normalizedSuffix) ||
                        normalizedSuffix.contains(normalizedAdmin) ||
                        normalizedAdmin.contains(normalizedCounty) ||
                        matchesKnownRegionAlias(normalizedAdmin, countyCode.uppercase(Locale.US))
                }
            }
            if (isNationwide || matchesRegion) {
                val key = parsedDate.toString()
                // Prefer nationwide or first local holiday name for that date
                if (!deduped.containsKey(key) || isNationwide) {
                    deduped[key] = holiday
                }
            }
        }
        return deduped.values.sortedBy { it.dateIso }
    }

    fun findQualifyingBridges(
        today: LocalDate,
        countryCode: String,
        holidays: List<PublicHoliday>,
        personalDaysOff: Set<LocalDate>,
        lookaheadDays: Int = 21
    ): List<FestiveBridgeWindow> {
        val holidayByDate = holidays.mapNotNull { h ->
            runCatching { LocalDate.parse(h.dateIso) to h }.getOrNull()
        }.toMap()

        val scanStart = today.minusDays(3)
        val scanEnd = today.plusDays(lookaheadDays.coerceAtLeast(7).toLong() + 7L)

        val windows = mutableListOf<FestiveBridgeWindow>()
        var cursor = scanStart
        var runDates = mutableListOf<LocalDate>()

        fun flushRun() {
            if (runDates.isEmpty()) return
            val start = runDates.first()
            val end = runDates.last()
            val officialDates = runDates.filter { holidayByDate.containsKey(it) }
            val personalDates = runDates.filter { personalDaysOff.contains(it) && !holidayByDate.containsKey(it) }
            val totalDays = runDates.size

            // Must be >= 3 days, not already ended before today, start within lookahead window,
            // and actually include an official holiday or personal day off (not a plain Sat-Sun weekend).
            val hasHolidayOrPersonal = officialDates.isNotEmpty() || personalDates.isNotEmpty()
            val activeOrUpcoming = !end.isBefore(today) && !start.isAfter(today.plusDays(lookaheadDays.toLong()))

            if (totalDays >= 3 && hasHolidayOrPersonal && activeOrUpcoming) {
                val names = officialDates
                    .mapNotNull { d -> holidayByDate[d]?.localName?.takeIf { it.isNotBlank() } ?: holidayByDate[d]?.name }
                    .distinct()
                val upperCountry = countryCode.ifBlank { "LOCAL" }.uppercase(Locale.US)
                windows.add(
                    FestiveBridgeWindow(
                        id = "${upperCountry}_${start}_${end}",
                        countryCode = upperCountry,
                        startDate = start,
                        endDate = end,
                        holidayNames = names,
                        totalDays = totalDays,
                        officialHolidayCount = officialDates.size,
                        personalDaysUsed = personalDates.size
                    )
                )
            }
            runDates = mutableListOf()
        }

        while (!cursor.isAfter(scanEnd)) {
            val isWeekend = cursor.dayOfWeek == DayOfWeek.SATURDAY || cursor.dayOfWeek == DayOfWeek.SUNDAY
            val isOfficial = holidayByDate.containsKey(cursor)
            val isPersonal = personalDaysOff.contains(cursor)

            if (isWeekend || isOfficial || isPersonal) {
                runDates.add(cursor)
            } else {
                flushRun()
            }
            cursor = cursor.plusDays(1)
        }
        flushRun()

        return windows.sortedBy { it.startDate }
    }

    fun findNextQualifyingBridge(
        today: LocalDate,
        countryCode: String,
        holidays: List<PublicHoliday>,
        personalDaysOff: Set<LocalDate>,
        lookaheadDays: Int = 21
    ): FestiveBridgeWindow? = findQualifyingBridges(
        today = today,
        countryCode = countryCode,
        holidays = holidays,
        personalDaysOff = personalDaysOff,
        lookaheadDays = lookaheadDays
    ).firstOrNull()

    /**
     * Finds the nearest upcoming isolated holiday (e.g. Tuesday or Thursday) that could form
     * a bridge if the user adds 1 or 2 personal days off.
     */
    fun findNextIsolatedHolidayHint(
        today: LocalDate,
        holidays: List<PublicHoliday>,
        personalDaysOff: Set<LocalDate>,
        lookaheadDays: Int = 30
    ): IsolatedHolidayHint? {
        val bridges = findQualifyingBridges(
            today = today,
            countryCode = "TMP",
            holidays = holidays,
            personalDaysOff = personalDaysOff,
            lookaheadDays = lookaheadDays
        )
        val horizon = today.plusDays(lookaheadDays.toLong())

        return holidays
            .mapNotNull { h -> runCatching { LocalDate.parse(h.dateIso) to h }.getOrNull() }
            .filter { (date, _) ->
                !date.isBefore(today) &&
                    !date.isAfter(horizon) &&
                    date.dayOfWeek != DayOfWeek.SATURDAY &&
                    date.dayOfWeek != DayOfWeek.SUNDAY &&
                    bridges.none { !date.isBefore(it.startDate) && !date.isAfter(it.endDate) }
            }
            .sortedBy { it.first }
            .firstOrNull()
            ?.let { (date, h) ->
                val suggested = when (date.dayOfWeek) {
                    DayOfWeek.TUESDAY -> listOf(date.minusDays(1)) // Monday bridges Sat-Sun-Mon-Tue
                    DayOfWeek.THURSDAY -> listOf(date.plusDays(1)) // Friday bridges Thu-Fri-Sat-Sun
                    DayOfWeek.WEDNESDAY -> listOf(date.minusDays(2), date.minusDays(1))
                    else -> emptyList()
                }.filter { !personalDaysOff.contains(it) }
                IsolatedHolidayHint(
                    date = date,
                    name = h.localName.ifBlank { h.name },
                    suggestedBridgeDates = suggested
                )
            }
    }

    private fun normalizeToken(raw: String): String {
        val decomposed = Normalizer.normalize(raw.lowercase(Locale.US), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9]"), "")
    }

    private fun matchesKnownRegionAlias(normalizedAdmin: String, countyCode: String): Boolean {
        return when (countyCode) {
            "ES-MD" -> normalizedAdmin.contains("madrid")
            "ES-CT" -> normalizedAdmin.contains("catalu")
            "ES-AN" -> normalizedAdmin.contains("andaluc")
            "ES-VC" -> normalizedAdmin.contains("valenc")
            "ES-PV" -> normalizedAdmin.contains("vasco") || normalizedAdmin.contains("euskadi")
            "ES-GA" -> normalizedAdmin.contains("galic")
            "ES-CN" -> normalizedAdmin.contains("canar")
            "ES-IB" -> normalizedAdmin.contains("balear")
            "DE-BY" -> normalizedAdmin.contains("bayern") || normalizedAdmin.contains("bavaria")
            "DE-BE" -> normalizedAdmin.contains("berlin")
            "DE-NW" -> normalizedAdmin.contains("nordrhein") || normalizedAdmin.contains("rhine")
            else -> false
        }
    }
}
