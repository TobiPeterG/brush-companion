package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.ble.BleLog
import io.github.tobipeterg.brushcompanion.data.buildDebugReport
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugReportTest {

    private val entry = BleLog.Entry(short = "4020", name = "routine_ids", hex = "0102", count = 3, lastAt = 0)

    @Test
    fun reportContainsCrashAndLogEntry() {
        val r = buildDebugReport("java.lang.IllegalStateException: boom\n\tat Foo.bar(Foo.kt:1)", listOf(entry), now = 0)
        assertTrue(r.contains("boom"))
        assertTrue(r.contains("Foo.kt:1"))
        assertTrue(r.contains("routine_ids [4020] x3  0102"))
    }

    @Test
    fun reportWorksWithoutCrashOrEntries() {
        val r = buildDebugReport(null, emptyList(), now = 0)
        assertTrue(r.contains("(none recorded)"))
        assertTrue(r.contains("(empty)"))
        assertFalse(r.contains("routine_ids"))
    }

    @Test
    fun crashIsNotTruncatedInReport() {
        val long = "x".repeat(10_000)
        assertTrue(buildDebugReport(long, emptyList(), now = 0).contains(long))
    }
}
