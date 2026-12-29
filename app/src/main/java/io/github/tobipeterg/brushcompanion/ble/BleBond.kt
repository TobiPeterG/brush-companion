package io.github.tobipeterg.brushcompanion.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.util.Log

/**
 * Drops a Bluetooth bond (pairing) the system keeps for a device.
 *
 * Android has no public API for that before API 36
 * (`CompanionDeviceManager.removeBond(associationId)` exists from 36 and
 * needs a companion association). `BluetoothDevice.removeBond()` is hidden
 * from the SDK but whitelisted for SDK use, so it is reached by reflection.
 * Every call is best effort: a missing or blocked method only logs, the caller
 * falls back to the user removing the device in the system settings.
 */
object BleBond {
    private const val TAG = "BleBond"

    /**
     * Asks the system to remove the bond to [dev]. Returns true when the
     * request was accepted; the removal itself is asynchronous, watch
     * ACTION_BOND_STATE_CHANGED for BOND_NONE.
     */
    @SuppressLint("MissingPermission")
    fun requestRemove(dev: BluetoothDevice): Boolean {
        if (dev.bondState == BluetoothDevice.BOND_NONE) return true
        val accepted = runCatching {
            BluetoothDevice::class.java.getMethod("removeBond").invoke(dev) as? Boolean ?: false
        }.onFailure { Log.w(TAG, "removeBond not available", it) }.getOrDefault(false)
        if (accepted) Log.i(TAG, "bond removal requested")
        return accepted
    }

    /** Same as [requestRemove], resolving [address] through the local adapter. */
    @SuppressLint("MissingPermission")
    fun requestRemove(context: Context, address: String): Boolean {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            ?: return false
        val dev = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return false
        return requestRemove(dev)
    }
}

/** Why a GATT connect attempt failed. */
internal enum class ConnectFailure { NONE, CONNECT, DISCOVERY }

/**
 * Whether a failed connect is worth one retry with a fresh bond.
 *
 * Only a link that connected but never finished service discovery points at a
 * bond without a usable LE key: the phone encrypts with a key it no longer
 * has, discovery times out and every later attempt fails the same way. A
 * failed connect (brush off, out of range) says nothing about the bond, so an
 * existing bond is left alone then.
 */
internal fun shouldRecreateBond(failure: ConnectFailure, bondState: Int): Boolean =
    failure == ConnectFailure.DISCOVERY && bondState == BluetoothDevice.BOND_BONDED
