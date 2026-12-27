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
        val a = computeAnalytics(emptyList(), LocalDate.of(2026, 3, 10), 30, zone)
        assertEquals(30, a.days.size)
        assertEquals(0, a.sessions)
        assertEquals(0, a.maxStreak)
        assertEquals(0f, a.avgSessionsPerDay, 0.0001f)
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
            session(today, 7, 120),              // Tuesday
            session(today.minusDays(7), 7, 120), // Tuesday
            session(today.minusDays(6), 7, 120), // Wednesday
        )
        val a = computeAnalytics(sessions, today, 14, zone)
        val tuesday = a.avgSessionsPerWeekday[DayOfWeek.TUESDAY.ordinal]
        val wednesday = a.avgSessionsPerWeekday[DayOfWeek.WEDNESDAY.ordinal]
        // The observed range starts at the first session (today-7), so it has
        // 8 days: Tue 2/2 = 1, Wed 1/1 = 1. Weeks before the first session do
        // not count: there was no data to average over.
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
        // Tuesday 2026-03-10 is the only day with sessions.
        assertEquals(3f, a.avgSessionsPerWeekday[DayOfWeek.TUESDAY.ordinal], 0.001f)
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
        assertEquals(2, a.observedDays)
        assertEquals(3, a.sessions)
        assertEquals(3f / 2f, a.avgSessionsPerDay, 0.0001f)
        // Monday and Tuesday each appear once in the two observed days.
        assertEquals(2f, a.avgSessionsPerWeekday[DayOfWeek.MONDAY.ordinal], 0.001f)
        assertEquals(1f, a.avgSessionsPerWeekday[DayOfWeek.TUESDAY.ordinal], 0.001f)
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
        assertEquals(10, a.observedDays)
        assertEquals(3f / 10f, a.avgSessionsPerDay, 0.0001f)
        // Tuesday appears twice in the 10 observed days and has one session:
        // 1/2, not 1/52 as the 365-day window would have produced.
        assertEquals(0.5f, a.avgSessionsPerWeekday[DayOfWeek.TUESDAY.ordinal], 0.001f)
        // Sunday (Mar 1 and Mar 8) has two sessions on the first Sunday.
        assertEquals(1.0f, a.avgSessionsPerWeekday[DayOfWeek.SUNDAY.ordinal], 0.001f)
    }

    @Test
    fun periodShorterThanTheStoredHistoryKeepsPeriodStart() {
        val today = LocalDate.of(2026, 3, 10)
        val sessions = listOf(session(today.minusDays(400), 7, 120))
        val a = computeAnalytics(sessions, today, 7, zone)
        assertEquals(today.minusDays(6), a.observedFrom)
        assertEquals(7, a.observedDays)
    }

    @Test
    fun ignoredSessionsAreLeftOutOfAnalytics() {
        val today = LocalDate.of(2026, 3, 10)
        val kept = session(today, 7, 120, "clean", "high")
        val ignored = session(today.minusDays(1), 22, 90, "white_plus", "low").copy(ignored = true)
        val a = computeAnalytics(listOf(kept, ignored), today, 7, zone)
        assertEquals(1, a.sessions)
        assertEquals(120, a.totalSeconds)
        assertEquals(1, a.daysWithBrushing)
        assertEquals(1, a.maxStreak)
        assertEquals(listOf("clean" to 1), a.modeCounts)
        assertEquals(listOf("high" to 1), a.intensityCounts)
        // Ignored session on the day before does not start the observed range.
        assertEquals(today, a.observedFrom)
        // Monday (the ignored session's day) has no sessions left.
        assertEquals(0f, a.avgSessionsPerWeekday[DayOfWeek.MONDAY.ordinal], 0.001f)
    }

    @Test
    fun noSessionsFallsBackToTheWholePeriod() {
        val today = LocalDate.of(2026, 3, 10)
        val a = computeAnalytics(emptyList(), today, 30, zone)
        assertEquals(today.minusDays(29), a.observedFrom)
        assertEquals(30, a.observedDays)
        assertEquals(0f, a.avgSessionsPerDay, 0.0001f)
    }
}
