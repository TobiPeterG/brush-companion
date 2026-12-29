package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.data.computeAnalytics
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

class AnalyticsTest {
    private val zone = ZoneId.of("Europe/Berlin")

    private fun session(day: LocalDate, hour: Int, duration: Int, mode: String? = null, intensity: String? = null, pressure: Double? = null) =
        Session(
            key = "k-${day}@$hour",
            sessionId = day.dayOfYear * 24 + hour,
            startedAt = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli(),
            duration = duration,
            routineLength = 120,
            mode = mode,
            intensity = intensity,
            pressureSeconds = pressure,
        )

    @Test
    fun emptyInputGivesZeroAnalytics() {
        val today = LocalDate.of(2026, 3, 10)
        val a = computeAnalytics(emptyList(), today, 30, zone)
        assertEquals(30, a.days.size)
        assertEquals(0, a.sessions)
        assertEquals(0, a.maxStreak)
        assertEquals(0f, a.avgSessionsPerDay, 0.0001f)
        // The window covers the completed days: it ends yesterday.
        assertEquals(today.minusDays(1), a.to)
        assertEquals(today.minusDays(30), a.from)
    }

    @Test
    fun todayIsLeftOutOfEveryAggregate() {
        val today = LocalDate.of(2026, 3, 10)
        val sessions = listOf(
            session(today.minusDays(1), 7, 120),
            session(today.minusDays(1), 22, 100),
            session(today, 7, 60),
        )
        val a = computeAnalytics(sessions, today, 7, zone)
        // Today's session is still running (or the day is not over): it must
        // not count, so the half session does not drag the average down.
        assertEquals(2, a.sessions)
        assertEquals(220, a.totalSeconds)
        assertEquals(110, a.avgDuration)
        assertEquals(1, a.daysWithBrushing)
        assertEquals(today.minusDays(1), a.days.last().date)
        // The streak still counts today when a session already happened.
        assertEquals(2, a.currentStreak)
    }

    @Test
    fun countsStreaksDaysAndAverages() {
        val today = LocalDate.of(2026, 3, 10)
        val sessions = listOf(
            session(today.minusDays(1), 7, 120, "clean", "high", 3.0),
            session(today.minusDays(1), 22, 100),
            session(today.minusDays(2), 7, 130),
            session(today.minusDays(4), 7, 60),
            session(today.minusDays(4), 22, 60),
            // outside a 30-day window when today is 2026-03-10? (more than 30 days back)
            session(today.minusDays(45), 7, 120),
        )
        val a = computeAnalytics(sessions, today, 30, zone)
        assertEquals(5, a.sessions) // the 45-day-old session is outside the window
        assertEquals(470, a.totalSeconds)
        assertEquals(470 / 5, a.avgDuration)
        assertEquals(3, a.daysWithBrushing)
        // no session today: streak counts back from yesterday
        assertEquals(2, a.currentStreak)
        assertEquals(2, a.maxStreak)
        assertEquals(listOf("clean" to 1), a.modeCounts)
        assertEquals(listOf("high" to 1), a.intensityCounts)
        assertEquals(1, a.pressureSessions)
        assertEquals(3, a.tooHardSeconds)
        assertEquals(1, a.tooHardSessions)
        assertEquals(60, a.shortestSession)
        assertEquals(130, a.longestSession)
        assertEquals(30, a.days.size)
    }

    @Test
    fun weekdayBucketsUseTheNumberOfThatWeekdayInTheWindow() {
        val today = LocalDate.of(2026, 3, 10) // Tuesday
        val sessions = listOf(
            session(today.minusDays(1), 7, 120), // Monday
            session(today.minusDays(7), 7, 120), // Tuesday
            session(today.minusDays(6), 7, 120), // Wednesday
        )
        val a = computeAnalytics(sessions, today, 14, zone)
        val monday = a.avgSessionsPerWeekday[DayOfWeek.MONDAY.ordinal]
        val tuesday = a.avgSessionsPerWeekday[DayOfWeek.TUESDAY.ordinal]
        val wednesday = a.avgSessionsPerWeekday[DayOfWeek.WEDNESDAY.ordinal]
        // The observed range starts at the first session (today-7) and ends
        // yesterday (today-1): 7 days, each weekday once. Weeks before the
        // first session do not count: there was no data to average over.
        assertEquals(1.0f, monday, 0.001f)
        assertEquals(1.0f, tuesday, 0.001f)
        assertEquals(1.0f, wednesday, 0.001f)
    }

    @Test
    fun weekdayAveragesCoverEveryWeekday() {
        val today = LocalDate.of(2026, 3, 10)
        val sessions = listOf(
            session(today, 7, 120),
            session(today, 7, 120),
            session(today, 22, 120),
        )
        val a = computeAnalytics(sessions, today, 7, zone)
        // Only today has sessions and today is not part of the aggregates.
        assertEquals(0, a.sessions)
        assertEquals(0f, a.avgSessionsPerWeekday[DayOfWeek.TUESDAY.ordinal], 0.001f)
        assertEquals(0f, a.avgSessionsPerWeekday[DayOfWeek.MONDAY.ordinal], 0.001f)
    }

    @Test
    fun averagesIgnoreTimeBeforeFirstSession() {
        // Two days of sessions inside a 90-day window: averages must divide by
        // the days since the first session, not by the empty 90-day period.
        val today = LocalDate.of(2026, 3, 10)
        val first = today.minusDays(1)
        val sessions = listOf(
            session(today, 7, 120),
            session(first, 7, 120),
            session(first, 22, 120),
            // older than the window: must not influence the window (the handle
            // cannot backfill arbitrary history either)
            session(today.minusDays(120), 7, 120),
        )
        val a = computeAnalytics(sessions, today, 90, zone)
        assertEquals(first, a.observedFrom)
        // The observed range ends yesterday (today-1 = first): 1 completed day.
        assertEquals(1, a.observedDays)
        assertEquals(2, a.sessions)
        assertEquals(2f, a.avgSessionsPerDay, 0.0001f)
        // Monday (today-1) is the only day in the range, with two sessions.
        assertEquals(2f, a.avgSessionsPerWeekday[DayOfWeek.MONDAY.ordinal], 0.001f)
        assertEquals(0f, a.avgSessionsPerWeekday[DayOfWeek.TUESDAY.ordinal], 0.001f)
        assertEquals(0f, a.avgSessionsPerWeekday[DayOfWeek.WEDNESDAY.ordinal], 0.001f)
    }

    @Test
    fun longPeriodStartsAtFirstSession() {
        val today = LocalDate.of(2026, 3, 10)
        val first = today.minusDays(9)
        val sessions = listOf(
            session(first, 7, 120),
            session(first, 22, 120),
            session(today, 7, 120),
        )
        val a = computeAnalytics(sessions, today, 365, zone)
        assertEquals(first, a.observedFrom)
        // first (today-9) through yesterday (today-1): 9 days.
        assertEquals(9, a.observedDays)
        assertEquals(2f / 9f, a.avgSessionsPerDay, 0.0001f)
        // first is a Sunday, so Sunday has 2 sessions in the 9 observed days:
        // 2/2 = 1, not 2/52 as the 365-day window would have produced.
        assertEquals(1.0f, a.avgSessionsPerWeekday[DayOfWeek.SUNDAY.ordinal], 0.001f)
        assertEquals(0f, a.avgSessionsPerWeekday[DayOfWeek.TUESDAY.ordinal], 0.001f)
    }

    @Test
    fun periodShorterThanTheStoredHistoryKeepsPeriodStart() {
        val today = LocalDate.of(2026, 3, 10)
        val sessions = listOf(session(today.minusDays(400), 7, 120))
        val a = computeAnalytics(sessions, today, 7, zone)
        assertEquals(today.minusDays(7), a.observedFrom)
        assertEquals(7, a.observedDays)
    }

    @Test
    fun ignoredSessionsAreLeftOutOfAnalytics() {
        val today = LocalDate.of(2026, 3, 10)
        val kept = session(today.minusDays(1), 7, 120, "clean", "high")
        val ignored = session(today.minusDays(2), 22, 90, "white_plus", "low").copy(ignored = true)
        val a = computeAnalytics(listOf(kept, ignored), today, 7, zone)
        assertEquals(1, a.sessions)
        assertEquals(120, a.totalSeconds)
        assertEquals(1, a.daysWithBrushing)
        assertEquals(1, a.maxStreak)
        assertEquals(listOf("clean" to 1), a.modeCounts)
        assertEquals(listOf("high" to 1), a.intensityCounts)
        // The ignored session's day does not start the observed range.
        assertEquals(today.minusDays(1), a.observedFrom)
        // Sunday (the ignored session's day) has no sessions left.
        assertEquals(0f, a.avgSessionsPerWeekday[DayOfWeek.SUNDAY.ordinal], 0.001f)
    }

    @Test
    fun noSessionsFallsBackToTheWholePeriod() {
        val today = LocalDate.of(2026, 3, 10)
        val a = computeAnalytics(emptyList(), today, 30, zone)
        assertEquals(today.minusDays(30), a.observedFrom)
        assertEquals(30, a.observedDays)
        assertEquals(0f, a.avgSessionsPerDay, 0.0001f)
    }
}
