package io.github.tobipeterg.brushcompanion.ble

import android.bluetooth.BluetoothDevice
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.Session

/**
 * Everything the app needs from a toothbrush, independent of the radio
 * protocol. The classic GATT implementation is [ClassicGattProtocol]; a
 * future ByteStreaming or Condor implementation implements the same
 * interface and produces the same protocol-neutral [BrushState] and
 * [Session] models.
 */
interface BrushProtocol {

    interface Listener {
        fun onStateChanged(state: BrushState)
        fun onSession(session: Session)
        fun onBrushHead(head: BrushHead)
    }

    var listener: Listener?

    /** Session ids the store already holds; used to skip re-fetching. */
    var isSessionKnown: (Int) -> Boolean

    suspend fun scan(timeoutMs: Long = DefaultBleTimeouts.scanMs): BluetoothDevice?

    suspend fun connect(address: String): Boolean

    suspend fun disconnect()

    /** Fetch the newest stored session if it is unknown, then backfill older ones. */
    suspend fun requestNewestSession()

    /** Walk back over stored sessions and fetch up to the configured maximum. */
    suspend fun backfill(fromLatest: Int? = null)

    /** Set the handle's clock to the current time so sessions carry a date. */
    suspend fun syncHandleClock()

    fun destroy()
}
