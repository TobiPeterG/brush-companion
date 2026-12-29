package io.github.tobipeterg.brushcompanion.ble

import android.app.PendingIntent
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.os.ParcelUuid
import android.util.Log

/**
 * Registers a background (hardware-offloaded) BLE scan for the brush.
 *
 * The brush is a peripheral: it never connects to the phone on its own, it
 * only advertises for a short time after it is picked up or after a session.
 * With a PendingIntent scan the phone listens for that advertisement without
 * keeping a foreground service or a permanent notification alive: Android
 * starts [ScanReceiver] only when the brush actually appears, and the
 * receiver then starts [BrushService] for one connection session.
 */
object BleWakeup {
    private const val TAG = "BleWakeup"
    private const val REQUEST_CODE = 4711

    /**
     * Set while the system's companion-device chooser is searching.
     *
     * The brush only advertises occasionally, and the wakeup scan answers
     * every advertisement by connecting. A connected peripheral stops
     * advertising, so the chooser (a 20 s scan window in
     * CompanionDeviceDiscoveryService) would never see the brush. While the
     * chooser is up the wakeup scan is therefore unregistered and connecting
     * is suppressed, so the advertisement is left for the chooser.
     */
    @Volatile
    var suppressed: Boolean = false
        internal set

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ScanReceiver::class.java).setAction(ScanReceiver.ACTION_BRUSH_SEEN)
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /**
     * Pauses the wakeup scan for the duration of the system chooser: the
     * scan is unregistered and [register] becomes a no-op, so a service
     * restart (which re-registers the scan) cannot take the advertisement
     * away from the chooser. Arm [resume] when the chooser returns.
     */
    @Suppress("MissingPermission")
    fun pause(context: Context) {
        suppressed = true
        unregister(context)
    }

    /** Re-arms the wakeup scan after the chooser returned. */
    @Suppress("MissingPermission")
    fun resume(context: Context) {
        suppressed = false
        register(context)
    }

    /** Starts the pending-intent scan. Returns false when Bluetooth is off or the scan failed. */
    @Suppress("MissingPermission")
    fun register(context: Context): Boolean {
        if (suppressed) return false
        val manager = context.getSystemService(android.bluetooth.BluetoothManager::class.java)
        val adapter = manager?.adapter ?: return false
        if (!adapter.isEnabled) return false
        val scanner = adapter.bluetoothLeScanner ?: return false
        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(Gatt.SVC_SONICARE))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
            // Report every advertisement so a brushed handle is not missed
            // while another device advertises at the same time.
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .build()
        return try {
            scanner.startScan(listOf(filter), settings, pendingIntent(context))
            Log.d(TAG, "wakeup scan registered")
            true
        } catch (e: Exception) {
            Log.w(TAG, "could not register wakeup scan", e)
            false
        }
    }

    /** Stops the pending-intent scan (e.g. after unpairing). */
    @Suppress("MissingPermission")
    fun unregister(context: Context) {
        val manager = context.getSystemService(android.bluetooth.BluetoothManager::class.java)
        val scanner = manager?.adapter?.bluetoothLeScanner ?: return
        runCatching { scanner.stopScan(pendingIntent(context)) }
    }
}
