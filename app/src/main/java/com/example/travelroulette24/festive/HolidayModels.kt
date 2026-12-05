package com.example.travelroulette24.festive

import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class PublicHoliday(
    val dateIso: String,
    val localName: String,
    val name: String,
    val counties: List<String> = emptyList(),
    val types: List<String> = emptyList()
)

@Serializable
data class CachedCountryHolidays(
    val countryCode: String,
    val year: Int,
    val fetchedAtMs: Long,
    val source: String,
    val holidays: List<PublicHoliday>
)

data class DeviceCountryInfo(
    val countryCode: String,
    val countryName: String,
    val adminArea: String?
)

data class FestiveBridgeWindow(
    val id: String,
    val countryCode: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val holidayNames: List<String>,
    val totalDays: Int,
    val officialHolidayCount: Int,
    val personalDaysUsed: Int
) {
    fun staysHoursEstimate(): Pair<Int, Int> {
        val minHours = ((totalDays - 1).coerceAtLeast(1) * 24).coerceIn(24, 96)
        val maxHours = (totalDays.coerceAtLeast(2) * 24).coerceIn(48, 168)
        return minHours to maxHours
    }
}

data class IsolatedHolidayHint(
    val date: LocalDate,
    val name: String,
    val suggestedBridgeDates: List<LocalDate>
)

data class FestiveCalendarSnapshot(
    val countryInfo: DeviceCountryInfo,
    val countryChanged: Boolean,
    val holidays: List<PublicHoliday>,
    val nextBridge: FestiveBridgeWindow?,
    val isolatedHint: IsolatedHolidayHint?,
    val loadedFromNetwork: Boolean
)
