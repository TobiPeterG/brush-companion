package io.github.tobipeterg.brushcompanion.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The "brushing day" does not have to start at midnight: brushing at 00:30
 * still counts for the day before when the day starts at [dayStartHour]
 * (e.g. 4 => the day runs from 04:00 to 03:59 next morning).
 *
 * All functions are pure and take the configured start hour, so the maths is
 * covered by unit tests and every caller (stats, analytics, the midnight
 * rollover) uses the same rule.
 */

/** Logical day of the given instant, shifted by [dayStartHour] hours. */
fun logicalDate(instantMs: Long, zone: ZoneId, dayStartHour: Int): LocalDate =
    Instant.ofEpochMilli(instantMs).atZone(zone)
        .minusHours(dayStartHour.coerceIn(0, 23).toLong())
        .toLocalDate()

/** Logical day of [now]. */
fun logicalDate(now: ZonedDateTime, dayStartHour: Int): LocalDate =
    now.minusHours(dayStartHour.coerceIn(0, 23).toLong()).toLocalDate()

/** Milliseconds from [now] until the next logical day starts. */
fun millisUntilNextDayStart(now: ZonedDateTime, dayStartHour: Int): Long {
    val hour = dayStartHour.coerceIn(0, 23)
    val zone = now.zone
    var next = now.toLocalDate().atStartOfDay(zone).plusHours(hour.toLong())
    if (!next.isAfter(now)) {
        next = next.toLocalDate().plusDays(1).atStartOfDay(zone).plusHours(hour.toLong())
    }
    return Duration.between(now, next).toMillis().coerceAtLeast(60_000L)
}
