package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.data.computeStats
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StatsTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 3, 29) // DST switch day in Europe/Berlin

    private fun session(day: LocalDate, hour: Int, duration: Int, id: Int = day.dayOfMonth) = Session(
        key = "stored-$id-$hour",
        sessionId = id,
        startedAt = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli(),
        duration = duration,
        routineLength = 120,
    )

    @Test
    fun emptyStatsStillHaveSevenDays() {
        val s = computeStats(emptyList(), today, zone)
        assertEquals(7, s.last7.size)
        assertEquals(0, s.totalSessions)
        assertEquals(0, s.totalSeconds)
        // The seven days end yesterday: today is still running.
        assertEquals(today.minusDays(1), s.last7.last().date)
    }

    @Test
    fun countsTodayAndStreak() {
        val sessions = listOf(
            session(today, 7, 120),
            session(today, 21, 90),
            session(today.minusDays(1), 8, 120),
            session(today.minusDays(2), 8, 60),
            session(today.minusDays(5), 8, 120),
        )
        val s = computeStats(sessions, today, zone)
        assertEquals(5, s.totalSessions)
        assertEquals(2, s.todaySessions)
        assertEquals(210, s.todaySeconds)
        assertEquals(3, s.streak)
        assertEquals(510, s.totalSeconds)
        // The last-seven window and its total cover the completed days only:
        // today's two sessions are not in it.
        assertEquals(300, s.last7Seconds)
        // Streak days today (210 s), yesterday (120 s) and the day before (60 s):
        // 390 s over 3 days.
        assertEquals(130, s.avgStreakDuration)
        assertEquals(today.minusDays(1), s.last7.last().date)
    }

    @Test
    fun last7WindowExcludesTodayButKeepsTheOtherSixDaysPlusYesterday() {
        // Seven completed days: yesterday back to yesterday - 6.
        val sessions = (0..7).map { session(today.minusDays(it.toLong()), 8, 120, id = 100 + it) }
        val s = computeStats(sessions, today, zone)
        assertEquals(7, s.last7.count { it.sessions > 0 })
        assertEquals(today.minusDays(7), s.last7.first().date)
        assertEquals(today.minusDays(1), s.last7.last().date)
        // Today still counts in the totals and in the streak.
        assertEquals(8, s.totalSessions)
        assertEquals(1, s.todaySessions)
        assertEquals(8, s.streak)
    }

    @Test
    fun streakCountsFromYesterdayWhenTodayIsStillEmpty() {
        val sessions = listOf(
            session(today.minusDays(1), 8, 120),
            session(today.minusDays(2), 8, 120),
        )
        assertEquals(2, computeStats(sessions, today, zone).streak)
    }

    @Test
    fun lateNightSessionCountsForPreviousDayWithDayStartHour() {
        // 00:30 on the 30th with a day start of 4 belongs to the 29th.
        val lateNight = Session(
            key = "k", sessionId = 9,
            startedAt = LocalDate.of(2026, 3, 30).atTime(0, 30).atZone(zone).toInstant().toEpochMilli(),
            duration = 120, routineLength = 120,
        )
        val s = computeStats(listOf(lateNight), LocalDate.of(2026, 3, 29), zone, dayStartHour = 4)
        assertEquals(1, s.todaySessions)
        assertEquals(LocalDate.of(2026, 3, 28), s.last7.last().date)
    }

    @Test
    fun lateNightSessionIsNotCountedForTheNextDay() {
        val lateNight = Session(
            key = "k", sessionId = 10,
            startedAt = LocalDate.of(2026, 3, 30).atTime(0, 30).atZone(zone).toInstant().toEpochMilli(),
            duration = 120, routineLength = 120,
        )
        val s = computeStats(listOf(lateNight), LocalDate.of(2026, 3, 30), zone, dayStartHour = 4)
        assertEquals(0, s.todaySessions)
    }

    @Test
    fun sessionNearMidnightLandsOnItsLocalDay() {
        // 00:30 local on the DST day is still 23:30 the day before in UTC.
        val late = Session(
            key = "k", sessionId = 1,
            startedAt = today.atTime(0, 30).atZone(zone).toInstant().toEpochMilli(),
            duration = 120, routineLength = 120,
        )
        val s = computeStats(listOf(late), today, zone)
        assertEquals(1, s.todaySessions)
        assertEquals(today.minusDays(1), s.last7.last().date)
    }

    @Test
    fun ignoredSessionsDoNotCountInStats() {
        val kept = session(today, 7, 120, id = 1)
        val ignored = session(today, 20, 90, id = 2).copy(ignored = true)
        val s = computeStats(listOf(kept, ignored), today, zone)
        assertEquals(1, s.todaySessions)
        assertEquals(120, s.todaySeconds)
        assertEquals(1, s.totalSessions)
        assertEquals(120, s.totalSeconds)
        assertEquals(1, s.streak)
        assertEquals(kept, s.last)
    }

    @Test
    fun onlyIgnoredSessionsGiveEmptyStats() {
        val ignored = session(today, 7, 120, id = 1).copy(ignored = true)
        val s = computeStats(listOf(ignored), today, zone)
        assertEquals(0, s.totalSessions)
        assertEquals(0, s.todaySessions)
        assertEquals(0, s.streak)
        assertEquals(7, s.last7.size)
        assertEquals(null, s.last)
    }
}
