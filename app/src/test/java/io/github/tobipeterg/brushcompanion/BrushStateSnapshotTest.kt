package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.ble.BrushingInfo
import io.github.tobipeterg.brushcompanion.ble.Counters
import io.github.tobipeterg.brushcompanion.ble.DeviceInfo
import io.github.tobipeterg.brushcompanion.ble.HeadInfo
import io.github.tobipeterg.brushcompanion.ble.LinkState
import io.github.tobipeterg.brushcompanion.ble.LiveMetrics
import io.github.tobipeterg.brushcompanion.ble.brushStateFromSnapshot
import io.github.tobipeterg.brushcompanion.ble.toSnapshotJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushStateSnapshotTest {

    private val full = BrushState(
        link = LinkState(connected = true, deviceName = "Philips Sonicare"),
        device = DeviceInfo(
            model = "HX991X", serial = "ABC123", firmware = "1.2.3",
            hardware = "HW1", software = "SW2", manufacturer = "Philips",
        ),
        brushing = BrushingInfo(
            handleState = "standby", brushingState = "off", mode = "gum_health",
            intensity = "high", brushingTime = 0, routineLength = 200,
            quadPacerSegment = 3, easyStartStage = 2, battery = 71,
        ),
        counters = Counters(
            motorRuntime = 123456L, handleTime = 1700000000L, sessionCount = 42,
            latestSessionId = 99, sessionId = 99, availableRoutineIds = "aabb",
        ),
        head = HeadInfo(
            serial = "HEAD1", type = "adaptive_clean", date = "2026-01-01",
            limit = 100000, usage = 25000, ringId = 7, nfcVersion = 4,
            payload = "deadbeef", wear = 25.5f, sessionsLeft = 12,
        ),
        live = LiveMetrics(temperature = 34.25f),
    )

    @Test
    fun roundTripKeepsDeviceDataAndDropsLink() {
        val restored = brushStateFromSnapshot(full.toSnapshotJson())!!
        assertFalse(restored.connected)
        assertFalse(restored.connecting)
        assertEquals("HX991X", restored.model)
        assertEquals("ABC123", restored.serial)
        assertEquals("1.2.3", restored.firmware)
        assertEquals("HW1", restored.hardware)
        assertEquals("SW2", restored.software)
        assertEquals("Philips", restored.manufacturer)
        assertEquals("gum_health", restored.mode)
        assertEquals("high", restored.intensity)
        assertEquals("standby", restored.handleState)
        assertEquals(200, restored.routineLength)
        assertEquals(71, restored.battery)
        assertEquals(123456L, restored.motorRuntime)
        assertEquals(1700000000L, restored.handleTime)
        assertEquals(42, restored.sessionCount)
        assertEquals("aabb", restored.availableRoutineIds)
        assertEquals("HEAD1", restored.brushHeadSerial)
        assertEquals(25.5f, restored.brushHeadWear!!, 0.001f)
        assertEquals(12, restored.brushHeadSessionsLeft)
        assertEquals(34.25f, restored.temperature!!, 0.001f)
    }

    @Test
    fun runningBrushingIsNotRestoredAsBrushing() {
        val brushing = full.copy(
            brushing = full.brushing.copy(brushingState = "on", handleState = "run", brushingTime = 45),
        )
        assertTrue(brushing.isBrushing)
        val restored = brushStateFromSnapshot(brushing.toSnapshotJson())!!
        assertFalse(restored.isBrushing)
        assertNull(restored.brushingState)
        assertNull(restored.handleState)
        assertNull(restored.brushingTime)
        // the selected mode stays
        assertEquals("gum_health", restored.mode)
    }

    @Test
    fun liveOnlyFieldsAreDroppedOnRestore() {
        val live = full.copy(
            live = LiveMetrics(
                pressure = 250, pressureAlarm = "optimal", pressureSecondsCurrent = 12.5,
                temperature = 33.0f, accelX = 1, accelY = 2, accelZ = 3,
                gyroX = 4, gyroY = 5, gyroZ = 6, accelMagnitude = 1.0f,
                gyroMagnitude = 2.0f, restAccelMagnitude = 1.0f, gyroActive = true,
            ),
        )
        val restored = brushStateFromSnapshot(live.toSnapshotJson())!!
        assertNull(restored.pressure)
        assertNull(restored.pressureAlarm)
        assertNull(restored.accelX)
        assertFalse(restored.gyroActive)
        assertEquals(33.0f, restored.temperature!!, 0.001f)
    }

    @Test
    fun brokenInputGivesNullAndEmptyObjectStaysEmpty() {
        assertNull(brushStateFromSnapshot(""))
        assertNull(brushStateFromSnapshot("not json"))
        val empty = brushStateFromSnapshot("{}")!!
        assertNull(empty.model)
        assertFalse(empty.connected)
    }

    @Test
    fun minimalStateRoundTripsWithoutCrashing() {
        val restored = brushStateFromSnapshot(BrushState().toSnapshotJson())!!
        assertNull(restored.model)
        assertFalse(restored.connected)
    }
}
