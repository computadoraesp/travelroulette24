package com.example.travelroulette24.engine

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Business-rule helper for the "Next Weekend (After-Work)" mode:
 * - Unlocked starting Thursday (so Friday late-afternoon departure respects the 24-hour spontaneous horizon).
 * - Outbound departure: Friday 17:00 – 23:59 local time (after work).
 * - Return arrival/flight: Sunday 18:00 – Monday 07:30 local time (Sunday night or Monday pre-work).
 */
object WeekendModeHelper {

    private val FRIDAY_AFTER_WORK_START: LocalTime = LocalTime.of(17, 0)
    private val FRIDAY_CUTOFF: LocalTime = LocalTime.of(22, 30)
    private val SUNDAY_NIGHT_START: LocalTime = LocalTime.of(18, 0)
    private val MONDAY_PRE_WORK_END: LocalTime = LocalTime.of(7, 30)

    data class WeekendWindow(
        val outboundStart: Instant,
        val outboundEnd: Instant,
        val returnStart: Instant,
        val returnEnd: Instant
    )

    fun parseZoneOrDefault(zoneIdStr: String?): ZoneId {
        if (zoneIdStr.isNullOrBlank()) return ZoneId.systemDefault()
        return try {
            ZoneId.of(zoneIdStr)
        } catch (_: Exception) {
            ZoneId.systemDefault()
        }
    }

    /**
     * Weekend mode is available strictly starting Thursday all day and Friday until 22:30 local time,
     * keeping outbound departures aligned with the 24h–48h spontaneous travel business model.
     */
    fun isWeekendModeAvailable(
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val zdt = ZonedDateTime.ofInstant(now, zoneId)
        return when (zdt.dayOfWeek) {
            DayOfWeek.THURSDAY -> true
            DayOfWeek.FRIDAY -> zdt.toLocalTime().isBefore(FRIDAY_CUTOFF)
            else -> false
        }
    }

    /**
     * Computes exact outbound (Friday after work) and return (Sunday night or Monday early morning) bounds.
     * Returns null when weekend mode is outside the Thursday–Friday unlock window.
     */
    fun resolveWeekendWindow(
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WeekendWindow? {
        if (!isWeekendModeAvailable(now, zoneId)) return null
        val zdt = ZonedDateTime.ofInstant(now, zoneId)
        val targetFriday = if (zdt.dayOfWeek == DayOfWeek.THURSDAY) {
            zdt.toLocalDate().plusDays(1)
        } else {
            zdt.toLocalDate()
        }

        val fridayStart = ZonedDateTime.of(targetFriday, FRIDAY_AFTER_WORK_START, zoneId).toInstant()
        val outboundStart = if (now.isAfter(fridayStart)) now else fridayStart
        val outboundEnd = ZonedDateTime.of(targetFriday, LocalTime.of(23, 59, 59), zoneId).toInstant()

        val targetSunday = targetFriday.plusDays(2)
        val targetMonday = targetFriday.plusDays(3)
        val returnStart = ZonedDateTime.of(targetSunday, SUNDAY_NIGHT_START, zoneId).toInstant()
        val returnEnd = ZonedDateTime.of(targetMonday, MONDAY_PRE_WORK_END, zoneId).toInstant()

        return WeekendWindow(
            outboundStart = outboundStart,
            outboundEnd = outboundEnd,
            returnStart = returnStart,
            returnEnd = returnEnd
        )
    }

    fun matchesWeekendWindow(
        departure: Instant,
        returnTime: Instant?,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val window = resolveWeekendWindow(now, zoneId) ?: return false
        if (returnTime == null) return false
        val validOutbound = !departure.isBefore(window.outboundStart) && !departure.isAfter(window.outboundEnd)
        val validReturn = !returnTime.isBefore(window.returnStart) && !returnTime.isAfter(window.returnEnd)
        return validOutbound && validReturn
    }

    fun effectiveSearchWindowHours(
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        val window = resolveWeekendWindow(now, zoneId) ?: return 24
        val hours = Duration.between(now, window.outboundEnd).toHours().toInt()
        return hours.coerceIn(24, 48)
    }
}
