package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.BatterySample
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.HabitEntry
import io.github.tobipeterg.brushcompanion.data.Session
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class ModelsJsonTest {

    @Test
    fun sessionJsonRoundTripKeepsAllFields() {
        val s = Session(
            key = "stored-7", sessionId = 7, startedAt = 1_700_000_000_000L, duration = 130,
            routineLength = 120, mode = "clean", intensity = "high", pressureSeconds = 4.5,
            brushHeadSerial = "AA:BB", brushHeadType = "adaptive_clean", brushHeadUsage = 900,
            handledStamp = 1_700_000_000L, source = "app",
        )
        assertEquals(s, Session.fromJson(JSONObject(s.toJson().toString())))
    }

    @Test
    fun sessionIgnoredFlagSurvivesJsonRoundTrip() {
        val s = Session("k", 1, 0, 60, 120, ignored = true)
        val back = Session.fromJson(JSONObject(s.toJson().toString()))
        assertTrue(back.ignored)
    }

    @Test
    fun sessionJsonWithoutIgnoredFieldDefaultsToFalse() {
        val back = Session.fromJson(JSONObject("""{"key":"k","session_id":1,"started_at":0,"duration":60}"""))
        assertFalse(back.ignored)
    }

    @Test
    fun sessionJsonRoundTripKeepsNullFields() {
        val s = Session("k", 1, 0, 60, 120)
        val back = Session.fromJson(JSONObject(s.toJson().toString()))
        assertEquals(s, back)
        assertNull(back.mode)
        assertNull(back.pressureSeconds)
    }

    @Test
    fun habitJsonRoundTrip() {
        val h = HabitEntry("2026-03-29", "floss", true)
        assertEquals(h, HabitEntry.fromJson(JSONObject(h.toJson().toString())))
    }

    @Test
    fun brushHeadJsonRoundTrip() {
        val h = BrushHead("AA:BB", "adaptive_clean", "clean", 1200, 21600, 1000, 2000, 3)
        assertEquals(h, BrushHead.fromJson(JSONObject(h.toJson().toString())))
    }

    @Test
    fun batterySampleJsonRoundTrip() {
        val b = BatterySample(1234, 80, true)
        assertEquals(b, BatterySample.fromJson(JSONObject(b.toJson().toString())))
    }
}
