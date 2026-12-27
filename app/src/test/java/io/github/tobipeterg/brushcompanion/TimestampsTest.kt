package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.isDated
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimestampsTest {
    @Test
    fun separatesRealDatesFromRawCounters() {
        assertTrue(isDated(1_700_000_000L))
        assertFalse(isDated(0L))
        assertFalse(isDated(0x00075f7dL))
        assertFalse(isDated(1_500_000_000L - 1))
    }
}
