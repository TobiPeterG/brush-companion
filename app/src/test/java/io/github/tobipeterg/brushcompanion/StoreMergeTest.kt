package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.HabitEntry
import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.data.countSessionForHead
import io.github.tobipeterg.brushcompanion.data.mergeBrushHead
import io.github.tobipeterg.brushcompanion.data.mergeHabits
import io.github.tobipeterg.brushcompanion.data.mergeSessionsById
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreMergeTest {

    private fun session(key: String, startedAt: Long, id: Int = 0) =
        Session(key = key, sessionId = id, startedAt = startedAt, duration = 120, routineLength = 120)

    @Test
    fun mergeSessionsAddsOnlyUnknownKeys() {
        val local = listOf(session("a", 1000), session("b", 2000))
        val incoming = listOf(session("b", 2000), session("c", 3000))
        val (merged, added) = mergeSessionsById(local, incoming)
        assertEquals(1, added)
        assertEquals(listOf("c", "b", "a"), merged.map { it.key })
    }

    @Test
    fun mergeSessionsKeepsLocalVersionOnDuplicateKey() {
        val local = listOf(session("a", 1000).copy(duration = 150))
        val incoming = listOf(session("a", 1000).copy(duration = 99))
        val (merged, added) = mergeSessionsById(local, incoming)
        assertEquals(0, added)
        assertEquals(150, merged.single().duration)
    }

    @Test
    fun mergeHabitsOnlyAddsDoneEntries() {
        val local = listOf(HabitEntry("2026-03-01", "floss"))
        val incoming = listOf(
            HabitEntry("2026-03-01", "floss", true),       // already there
            HabitEntry("2026-03-02", "floss", true),       // new
            HabitEntry("2026-03-02", "mouthwash", false),  // not done -> ignored
        )
        val (merged, changed) = mergeHabits(local, incoming)
        assertTrue(changed)
        assertEquals(2, merged.size)
        assertTrue(merged.none { it.habit == "mouthwash" })
    }

    @Test
    fun mergeHabitsReportsNoChangeWhenNothingNew() {
        val local = listOf(HabitEntry("2026-03-01", "floss"))
        val (merged, changed) = mergeHabits(local, listOf(HabitEntry("2026-03-01", "floss")))
        assertFalse(changed)
        assertEquals(1, merged.size)
    }

    @Test
    fun firstHeadReportGetsTimestamps() {
        val reported = BrushHead(serial = "AA:BB", type = "adaptive_clean", usageSeconds = 100, limitSeconds = 21600)
        val merged = mergeBrushHead(null, reported, now = 5000)
        assertEquals(5000, merged.firstSeen)
        assertEquals(5000, merged.lastSeen)
        assertEquals(100, merged.usageSeconds)
    }

    @Test
    fun headUsageOnlyGrowsAndLimitIsKept() {
        val existing = BrushHead(serial = "AA:BB", type = "adaptive_clean", usageSeconds = 200, limitSeconds = 21600, firstSeen = 1000, lastSeen = 2000)
        val reported = BrushHead(serial = "AA:BB", type = null, usageSeconds = 150, limitSeconds = 18000)
        val merged = mergeBrushHead(existing, reported, now = 5000)
        assertEquals(200, merged.usageSeconds)          // older value does not shrink usage
        assertEquals("adaptive_clean", merged.type)     // missing type keeps the old one
        assertEquals(18000, merged.limitSeconds)        // reported limit wins
        assertEquals(1000, merged.firstSeen)
        assertEquals(5000, merged.lastSeen)
    }

    @Test
    fun countSessionAdvancesHead() {
        val head = BrushHead(serial = "AA:BB", type = "adaptive_clean", usageSeconds = 300, limitSeconds = 21600, sessions = 2)
        val s = session("k", 5000).copy(brushHeadSerial = "AA:BB", brushHeadUsage = 420, brushHeadType = "adaptive_white")
        val updated = countSessionForHead(head, s, now = 9000)
        assertEquals(3, updated.sessions)
        assertEquals(420, updated.usageSeconds)
        assertEquals("adaptive_white", updated.type)
        assertEquals(9000, updated.lastSeen)
    }
}
