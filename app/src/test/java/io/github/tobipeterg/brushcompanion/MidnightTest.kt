package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.logicalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MidnightTest {

    private val zone = ZoneId.of("Europe/Berlin")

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

    @Test
    fun logicalDateShiftsAcrossTheDstSwitch() {
        // 2026-03-29: clocks jump from 02:00 to 03:00 in Europe/Berlin.
        val beforeSwitch = ZonedDateTime.of(2026, 3, 29, 0, 30, 0, 0, zone).toInstant().toEpochMilli()
        val afterSwitch = ZonedDateTime.of(2026, 3, 29, 3, 30, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(java.time.LocalDate.of(2026, 3, 28), logicalDate(beforeSwitch, zone, 4))
        assertEquals(java.time.LocalDate.of(2026, 3, 28), logicalDate(afterSwitch, zone, 4))
    }
}
