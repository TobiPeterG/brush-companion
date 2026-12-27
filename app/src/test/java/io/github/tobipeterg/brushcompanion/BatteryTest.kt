package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.BatterySample
import io.github.tobipeterg.brushcompanion.data.computeBatteryForecast
import io.github.tobipeterg.brushcompanion.data.shouldRecordBattery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryTest {
    private val hour = 3_600_000L
    private val day = 24 * hour

    @Test
    fun emptyHistoryHasNoForecast() {
        val f = computeBatteryForecast(emptyList(), now = 0)
        assertNull(f.level)
        assertNull(f.drainPerDay)
    }

    @Test
    fun steadyDrainGivesLinearPrediction() {
        // 90% at day 0 to 70% at day 4: 5 points per day.
        val t0 = 1_000_000_000_000L
        val samples = listOf(
            BatterySample(t0, 90, false),
            BatterySample(t0 + 4 * day, 70, false),
        )
        val f = computeBatteryForecast(samples, now = t0 + 4 * day)
        assertEquals(70, f.level)
        assertEquals(5.0, f.drainPerDay!!, 0.001)
        // 70 -> 20 at 5 points/day = 10 days.
        assertEquals(10.0, f.daysUntilCharge!!, 0.001)
        assertEquals(t0 + 14 * day, f.chargeBy)
    }

    @Test
    fun chargingSamplesAreIgnoredForDrain() {
        val t0 = 1_000_000_000_000L
        val samples = listOf(
            BatterySample(t0, 80, false),
            BatterySample(t0 + 2 * day, 70, false),
            BatterySample(t0 + 2 * day + hour, 70, true),
            BatterySample(t0 + 2 * day + 2 * hour, 95, true),
            BatterySample(t0 + 3 * day, 95, false),
            BatterySample(t0 + 5 * day, 85, false),
        )
        val f = computeBatteryForecast(samples, now = t0 + 5 * day)
        // both discharge runs drop 10 points in 2 days -> 5 %/day
        assertEquals(5.0, f.drainPerDay!!, 0.001)
    }

    @Test
    fun flatHistoryHasNoDrain() {
        val t0 = 1_000_000_000_000L
        val samples = listOf(BatterySample(t0, 55, false), BatterySample(t0 + day, 55, false))
        val f = computeBatteryForecast(samples, now = t0 + day)
        assertEquals(55, f.level)
        assertNull(f.drainPerDay)
        assertNull(f.chargeBy)
    }

    @Test
    fun belowThresholdChargesNow() {
        val t0 = 1_000_000_000_000L
        val samples = listOf(BatterySample(t0, 60, false), BatterySample(t0 + 4 * day, 15, false))
        val f = computeBatteryForecast(samples, now = t0 + 4 * day)
        assertNotNull(f.daysUntilCharge)
        assertEquals(0.0, f.daysUntilCharge!!, 0.001)
        assertEquals(t0 + 4 * day, f.chargeBy)
    }

    @Test
    fun samplingPolicy() {
        val t0 = 1_000_000_000_000L
        // first ever sample is always recorded
        assertTrue(shouldRecordBattery(null, 50, false, t0))
        val last = BatterySample(t0, 50, false)
        // unchanged level, same charging state, short gap -> skip
        assertFalse(shouldRecordBattery(last, 50, false, t0 + hour))
        // level changed -> record
        assertTrue(shouldRecordBattery(last, 49, false, t0 + hour))
        // charging state changed -> record
        assertTrue(shouldRecordBattery(last, 50, true, t0 + hour))
        // unchanged but gap long enough -> record for the time span
        assertTrue(shouldRecordBattery(last, 50, false, t0 + 7 * hour))
    }
}
