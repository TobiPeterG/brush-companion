package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.ble.BrushingInfo
import io.github.tobipeterg.brushcompanion.ble.ChangeGate
import io.github.tobipeterg.brushcompanion.ble.IdleAction
import io.github.tobipeterg.brushcompanion.ble.LinkState
import io.github.tobipeterg.brushcompanion.ble.ServicePolicies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServicePoliciesTest {

    private fun state(connected: Boolean = true, connecting: Boolean = false, brushing: Boolean = false) = BrushState(
        link = LinkState(connected = connected, connecting = connecting),
        brushing = BrushingInfo(brushingState = if (brushing) "on" else "off"),
    )

    @Test
    fun slowConnectIsNeverAborted() {
        assertEquals(IdleAction.CONTINUE, ServicePolicies.idleTick(state(connected = false, connecting = true)))
        assertEquals(IdleAction.CONTINUE, ServicePolicies.afterIdleWindow(state(connected = false, connecting = true)))
    }

    @Test
    fun lostLinkStops() {
        assertEquals(IdleAction.STOP, ServicePolicies.idleTick(state(connected = false)))
    }

    @Test
    fun idleLinkWaitsThenStops() {
        val idle = state(connected = true, brushing = false)
        assertEquals(IdleAction.WAIT_IDLE, ServicePolicies.idleTick(idle))
        assertEquals(IdleAction.STOP, ServicePolicies.afterIdleWindow(idle))
        // brushing started during the idle window -> keep going
        assertEquals(IdleAction.CONTINUE, ServicePolicies.afterIdleWindow(state(connected = true, brushing = true)))
    }

    @Test
    fun activeBrushingKeepsServiceAlive() {
        assertEquals(IdleAction.CONTINUE, ServicePolicies.idleTick(state(connected = true, brushing = true)))
    }

    @Test
    fun serviceNoticeOnlyWhileConnectedOrConnecting() {
        // A plain notification (no FOREGROUND_SERVICE flag) posted for a
        // disconnected state would never be cancelled and stay in the shade.
        assertTrue(ServicePolicies.serviceNoticeActive(state(connected = true)))
        assertTrue(ServicePolicies.serviceNoticeActive(state(connected = false, connecting = true)))
        assertTrue(ServicePolicies.serviceNoticeActive(state(connected = true, connecting = true)))
        assertFalse(ServicePolicies.serviceNoticeActive(state(connected = false)))
    }

    @Test
    fun serviceStopsAtOnceWhenTheLinkIsLost() {
        // No connection attempt running: the service must stop right away
        // instead of waiting for the idle loop.
        assertTrue(ServicePolicies.linkLost(state(connected = false), connectionActive = false))
        // A connect attempt is still running: keep waiting for its result.
        assertFalse(ServicePolicies.linkLost(state(connected = false, connecting = true), connectionActive = true))
        assertFalse(ServicePolicies.linkLost(state(connected = false), connectionActive = true))
        // Link is up: nothing to stop for.
        assertFalse(ServicePolicies.linkLost(state(connected = true), connectionActive = false))
    }

    @Test
    fun changeGateEmitsOnChangeAndOnHeartbeat() {
        val gate = ChangeGate(heartbeatMs = 10_000)
        assertTrue(gate.shouldEmit("a", now = 1_000))
        assertFalse(gate.shouldEmit("a", now = 2_000))
        assertFalse(gate.shouldEmit("a", now = 10_000))
        assertTrue(gate.shouldEmit("a", now = 11_001)) // heartbeat exceeded
        assertTrue(gate.shouldEmit("b", now = 11_100))  // content changed
        gate.reset()
        assertTrue(gate.shouldEmit("b", now = 11_200))
    }
}
