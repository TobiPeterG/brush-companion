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
import java.time.Instant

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

    @Test
    fun fromHaJsonParsesIsoTimestampAndKeepsIgnoredFlag() {
        val ha = JSONObject(
            """{"key":"stored-7","session_id":7,"started_at":"2026-03-29T07:30:00Z","duration":130,
               "routine_length":120,"mode":"clean","intensity":"high","pressure_seconds":4.5,
               "brushhead_serial":"AA:BB","brushhead_type":"adaptive_clean","brushhead_usage":900,
               "ignored":true}"""
        )
        val s = Session.fromHaJson(ha)!!
        assertEquals("stored-7", s.key)
        assertEquals(Instant.parse("2026-03-29T07:30:00Z").toEpochMilli(), s.startedAt)
        assertEquals(130, s.duration)
        assertEquals("clean", s.mode)
        assertEquals(4.5, s.pressureSeconds!!, 0.0)
        assertEquals("AA:BB", s.brushHeadSerial)
        assertEquals("ha", s.source)
        assertTrue("ignored must survive the HA import", s.ignored)
    }

    @Test
    fun fromHaJsonWithoutIgnoredFlagIsActive() {
        val ha = JSONObject("""{"key":"k","started_at":"2026-03-29T07:30:00Z","duration":60}""")
        val s = Session.fromHaJson(ha)!!
        assertFalse(s.ignored)
        assertEquals("app", Session.fromJson(JSONObject("""{"key":"k","duration":60}""")).source)
    }

    @Test
    fun fromHaJsonRejectsMissingKeyOrBadTimestamp() {
        assertNull(Session.fromHaJson(JSONObject("""{"started_at":"2026-03-29T07:30:00Z"}""")))
        assertNull(Session.fromHaJson(JSONObject("""{"key":"k","started_at":"not a date"}""")))
    }

    @Test
    fun haJsonCarriesStartAsIsoStringAndAlwaysIncludesIgnored() {
        val s = Session("k", 1, 1_700_000_000_000L, 60, 120, ignored = true)
        val o = s.toHaJson()
        assertEquals("2023-11-14T22:13:20Z", o.getString("started_at"))
        assertTrue(o.getBoolean("ignored"))
        assertFalse(o.has("handle_stamp")) // handle clock is app-internal
    }

    @Test
    fun wearPercentAndSessionsLeft() {
        assertEquals(50f, io.github.tobipeterg.brushcompanion.data.wearPercent(10800, 21600)!!, 0.01f)
        assertEquals(100f, io.github.tobipeterg.brushcompanion.data.wearPercent(99999, 21600)!!, 0.01f)
        assertNull(io.github.tobipeterg.brushcompanion.data.wearPercent(100, 0))
        assertEquals(60, io.github.tobipeterg.brushcompanion.data.sessionsLeft(7200, 14400, 120))
        assertEquals(0, io.github.tobipeterg.brushcompanion.data.sessionsLeft(30000, 21600))
        assertEquals(60, io.github.tobipeterg.brushcompanion.data.sessionsLeft(7200, 14400, 0)) // 0 => 2 min
    }
}
