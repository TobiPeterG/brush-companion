package io.github.tobipeterg.brushcompanion.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** One calendar week (Monday to Sunday) of sessions for the week-paged history list. */
data class SessionWeek(
    val start: LocalDate,
    val end: LocalDate,
    /** Sessions whose logical day falls into this week, newest first. */
    val sessions: List<Session>,
    /** True when a later (newer) week exists; the current week has no newer one. */
    val hasNewer: Boolean,
    /** True when at least one session lies in a week before this one. */
    val hasOlder: Boolean,
)

/** Monday of the week [date] belongs to (ISO weeks, Monday to Sunday). */
fun weekStart(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/**
 * The week [weeksBack] weeks before the week of [today], with only the
 * sessions whose logical day (see [logicalDate]) falls into it.
 *
 * Pure, so the paging is covered by unit tests and the UI only renders the
 * returned week instead of a fixed slice of the whole history.
 */
fun sessionWeek(
    sessions: List<Session>,
    today: LocalDate,
    weeksBack: Int = 0,
    zone: ZoneId = ZoneId.systemDefault(),
    dayStartHour: Int = 0,
): SessionWeek {
    val back = weeksBack.coerceAtLeast(0)
    val start = weekStart(today).minusWeeks(back.toLong())
    val end = start.plusDays(6)
    val inWeek = sessions
        .filter { logicalDate(it.startedAt, zone, dayStartHour) in start..end }
        .sortedByDescending { it.startedAt }
    val oldestWeek = sessions
        .minOfOrNull { logicalDate(it.startedAt, zone, dayStartHour) }
        ?.let { weekStart(it) }
    return SessionWeek(
        start = start,
        end = end,
        sessions = inWeek,
        hasNewer = back > 0,
        hasOlder = oldestWeek != null && oldestWeek < start,
    )
}
