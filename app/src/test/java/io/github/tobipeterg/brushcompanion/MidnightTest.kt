package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.logicalDate
import io.github.tobipeterg.brushcompanion.data.millisUntilNextDayStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MidnightTest {

    private val zone = ZoneId.of("Europe/Berlin")

    @Test
    fun countsForwardToTheNextLocalMidnight() {
        val now = ZonedDateTime.of(2026, 3, 29, 23, 59, 0, 0, zone)
        // one minute to midnight; DST switch at 02:00 does not matter here
        assertEquals(60_000L, millisUntilNextDayStart(now, 0))
    }

    @Test
    fun countsAcrossADstSwitchDay() {
        // 2026-03-29: clocks jump from 02:00 to 03:00 in Europe/Berlin, so the day has 23 h.
        val now = ZonedDateTime.of(2026, 3, 29, 0, 0, 0, 0, zone)
        assertEquals(23 * 3_600_000L, millisUntilNextDayStart(now, 0))
    }

    @Test
    fun neverReturnsLessThanOneMinute() {
        val almostMidnight = ZonedDateTime.of(2026, 3, 29, 23, 59, 59, 900_000_000, zone)
        assertTrue(millisUntilNextDayStart(almostMidnight, 0) >= 60_000L)
    }

    @Test
    fun dayStartHourShiftsTheBoundary() {
        // 01:30 local: with a day start of 4 the day has not changed yet; next boundary is 04:00.
        val now = ZonedDateTime.of(2026, 3, 29, 1, 30, 0, 0, zone)
        assertEquals(150 * 60_000L, millisUntilNextDayStart(now, 4))
    }

    @Test
    fun dayStartHourAfterTheBoundaryTargetsTomorrow() {
        // 05:00 local with day start 4: the 04:00 boundary has passed, next is tomorrow 04:00.
        val now = ZonedDateTime.of(2026, 3, 29, 5, 0, 0, 0, zone)
        assertEquals(23 * 3_600_000L, millisUntilNextDayStart(now, 4))
    }

    @Test
    fun logicalDateKeepsLateNightBrushingOnThePreviousDay() {
        val lateNight = ZonedDateTime.of(2026, 3, 30, 0, 30, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(java.time.LocalDate.of(2026, 3, 29), logicalDate(lateNight, zone, 4))
        assertEquals(java.time.LocalDate.of(2026, 3, 30), logicalDate(lateNight, zone, 0))
    }

    @Test
    fun logicalDateSwitchesAtTheConfiguredHour() {
        val fourAm = ZonedDateTime.of(2026, 3, 30, 4, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(java.time.LocalDate.of(2026, 3, 30), logicalDate(fourAm, zone, 4))
    }
}
