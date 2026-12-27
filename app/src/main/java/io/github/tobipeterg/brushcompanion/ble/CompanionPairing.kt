package io.github.tobipeterg.brushcompanion.ble

import android.annotation.SuppressLint
import android.companion.AssociationRequest
import android.companion.BluetoothLeDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log

/**
 * Registers the paired brush as a Companion Device. That association is what
 * grants the app the exemption to start [BrushService] from a background
 * broadcast (see [ScanReceiver]) when the brush advertises, without a
 * permanent foreground service.
 */
object CompanionPairing {
    private const val TAG = "CompanionPairing"

    /** True when an association exists (API 33+; on 31/32 unknown, treated as none). */
    fun hasAssociation(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val cdm = context.getSystemService(CompanionDeviceManager::class.java) ?: return false
        // On some Android versions the system throws IllegalStateException here
        // when the manifest lacks the companion_device_setup uses-feature; treat
        // that as "no association" instead of crashing the screen.
        return runCatching { cdm.myAssociations.isNotEmpty() }.getOrDefault(false)
    }

    /**
     * Starts the system association flow. The system shows its chooser from
     * the returned [IntentSender] (to be launched by the calling activity) or
     * reports an error via the callback; [onResult] tells whether an
     * association now exists.
     */
    @SuppressLint("MissingPermission")
    fun associate(context: Context, onChooser: (IntentSender) -> Unit, onResult: (Boolean) -> Unit) {
        if (hasAssociation(context)) {
            onResult(true)
            return
        }
        val cdm = context.getSystemService(CompanionDeviceManager::class.java)
        if (cdm == null) {
            onResult(false)
            return
        }
        val filter = BluetoothLeDeviceFilter.Builder()
            .setScanFilter(
                android.bluetooth.le.ScanFilter.Builder()
                    .setServiceUuid(ParcelUuid(Gatt.SVC_SONICARE))
                    .build()
            )
            .build()
        val request = AssociationRequest.Builder()
            .addDeviceFilter(filter)
            .setSingleDevice(true)
            .build()
        val callback = object : CompanionDeviceManager.Callback() {
            override fun onDeviceFound(chooserLauncher: IntentSender) {
                onChooser(chooserLauncher)
            }

            override fun onFailure(error: CharSequence?) {
                Log.w(TAG, "association failed: $error")
                onResult(false)
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                cdm.associate(request, context.mainExecutor, callback)
            } else {
                @Suppress("DEPRECATION")
                cdm.associate(request, callback, Handler(Looper.getMainLooper()))
            }
        } catch (e: Exception) {
            Log.w(TAG, "could not associate", e)
            onResult(false)
        }
    }
}
