package io.github.tobipeterg.brushcompanion.ble

import android.content.Context

/**
 * Creates the protocol implementation for a connected brush. Today only the
 * classic GATT protocol exists; a second protocol (for example the
 * ByteStreaming or Condor family) is added here by inspecting the advertised
 * services or the stored device family — no caller has to change.
 */
object BrushProtocolFactory {
    fun create(context: Context, timeouts: BleTimeouts = DefaultBleTimeouts): BrushProtocol =
        ClassicGattProtocol(context, timeouts)
}
