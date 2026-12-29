package io.github.tobipeterg.brushcompanion

import android.bluetooth.BluetoothDevice
import io.github.tobipeterg.brushcompanion.ble.ConnectFailure
import io.github.tobipeterg.brushcompanion.ble.shouldRecreateBond
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When a failed connect is worth dropping and re-creating the bond for. */
class BleBondPolicyTest {

    @Test
    fun discoveryFailureOnABondedDeviceRecreatesTheBond() {
        assertTrue(shouldRecreateBond(ConnectFailure.DISCOVERY, BluetoothDevice.BOND_BONDED))
    }

    @Test
    fun discoveryFailureWithoutABondDoesNot() {
        // Nothing to remove: ensureBond() already tried to pair.
        assertFalse(shouldRecreateBond(ConnectFailure.DISCOVERY, BluetoothDevice.BOND_NONE))
        assertFalse(shouldRecreateBond(ConnectFailure.DISCOVERY, BluetoothDevice.BOND_BONDING))
    }

    @Test
    fun plainConnectFailureLeavesTheBondAlone() {
        // Brush off or out of range says nothing about the bond.
        assertFalse(shouldRecreateBond(ConnectFailure.CONNECT, BluetoothDevice.BOND_BONDED))
        assertFalse(shouldRecreateBond(ConnectFailure.CONNECT, BluetoothDevice.BOND_NONE))
    }

    @Test
    fun successNeverRetries() {
        assertFalse(shouldRecreateBond(ConnectFailure.NONE, BluetoothDevice.BOND_BONDED))
    }
}
