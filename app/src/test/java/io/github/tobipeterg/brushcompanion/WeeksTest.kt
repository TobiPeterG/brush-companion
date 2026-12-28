package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.data.sessionWeek
import io.github.tobipeterg.brushcompanion.data.weekStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WeeksTest {

    private val zone = ZoneId.of("Europe/Berlin")

    private fun session(key: String, at: ZonedDateTime) = Session(
        key = key,
        sessionId = key.hashCode(),
        startedAt = at.toInstant().toEpochMilli(),
        duration = 120,
        routineLength = 120,
    )

    /** Monday 2026-12-28, the week 2026-12-28 .. 2027-01-03. */
    private val today = LocalDate.of(2026, 12, 28)

    @Test
    fun weekRunsMondayToSunday() {
        assertEquals(LocalDate.of(2026, 12, 28), weekStart(today))
        assertEquals(LocalDate.of(2026, 12, 28), weekStart(LocalDate.of(2027, 1, 3))) // Sunday
        assertEquals(LocalDate.of(2026, 12, 21), weekStart(LocalDate.of(2026, 12, 27))) // Sunday
    }

    @Test
    fun currentWeekOnlyContainsItsOwnSessionsNewestFirst() {
        val sessions = listOf(
            session("a", ZonedDateTime.of(2026, 12, 27, 23, 0, 0, 0, zone)), // Sunday, previous week
            session("b", ZonedDateTime.of(2026, 12, 28, 8, 0, 0, 0, zone)),  // Monday, this week
            session("c", ZonedDateTime.of(2027, 1, 3, 22, 0, 0, 0, zone)),  // Sunday, this week
            session("d", ZonedDateTime.of(2027, 1, 4, 8, 0, 0, 0, zone)),   // Monday, next week
        )
        val week = sessionWeek(sessions, today, zone = zone)

        assertEquals(LocalDate.of(2026, 12, 28), week.start)
        assertEquals(LocalDate.of(2027, 1, 3), week.end)
        assertEquals(listOf("c", "b"), week.sessions.map { it.key })
        assertFalse(week.hasNewer)
        assertTrue(week.hasOlder)
    }

    @Test
    fun olderWeekIsReachableAndFlagsBothSides() {
        val sessions = listOf(
            session("old", ZonedDateTime.of(2026, 12, 22, 9, 0, 0, 0, zone)), // Tuesday, week before
            session("mid", ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, zone)), // this week
        )
        val prev = sessionWeek(sessions, today, weeksBack = 1, zone = zone)
        assertEquals(LocalDate.of(2026, 12, 21), prev.start)
        assertEquals(LocalDate.of(2026, 12, 27), prev.end)
        assertEquals(listOf("old"), prev.sessions.map { it.key })
        assertTrue(prev.hasNewer)
        assertFalse(prev.hasOlder) // nothing before 2026-12-21: the oldest week
    }

    @Test
    fun weeksWithoutSessionsAreStillReachableUntilTheOldestOne() {
        val sessions = listOf(
            session("ancient", ZonedDateTime.of(2025, 1, 1, 9, 0, 0, 0, zone)),
        )
        val empty = sessionWeek(sessions, today, weeksBack = 10, zone = zone)
        assertTrue(empty.sessions.isEmpty())
        assertTrue(empty.hasNewer)
        assertTrue(empty.hasOlder)
    }

    @Test
    fun logicalDayAppliesToTheWeekBoundary() {
        // With day start 4, brushing at 01:00 on Monday belongs to Sunday, i.e. the previous week.
        val lateNight = listOf(session("late", ZonedDateTime.of(2026, 12, 28, 1, 0, 0, 0, zone)))
        val week = sessionWeek(lateNight, today, zone = zone, dayStartHour = 4)
        assertTrue(week.sessions.isEmpty())
        val prev = sessionWeek(lateNight, today, weeksBack = 1, zone = zone, dayStartHour = 4)
        assertEquals(listOf("late"), prev.sessions.map { it.key })
    }

    @Test
    fun emptyStoreHasNoWeeksAtAll() {
        val week = sessionWeek(emptyList(), today, zone = zone)
        assertTrue(week.sessions.isEmpty())
        assertFalse(week.hasNewer)
        assertFalse(week.hasOlder)
    }
}
