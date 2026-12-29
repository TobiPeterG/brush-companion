package io.github.tobipeterg.brushcompanion.ble

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.util.Log
import io.github.tobipeterg.brushcompanion.BrushCompanionApp

/**
 * Makes the brush visible to the system's companion-device chooser.
 *
 * The chooser scans for [Gatt.SVC_SONICARE] with a short window, but a brush
 * that is connected to the app does not advertise at all, and a brush that is
 * merely idle advertises only occasionally - while the app's wakeup scan
 * immediately claims every advertisement it sees. The chooser therefore saw
 * nothing (0 results over ~260 s of chooser scans on the test phone) and sat
 * on "searching for device" until the user gave up.
 *
 * [associate] pauses the app's scan and connection right before the chooser
 * opens, so the next advertisement is left for the chooser, and re-arms the
 * app once the chooser is gone. The UI also calls [resume] on ON_RESUME, in
 * case the chooser result never comes back.
 */
object CompanionChooser {
    private const val TAG = "CompanionChooser"

    private fun prefs(context: Context) =
        (context.applicationContext as? BrushCompanionApp)?.prefs

    /**
     * Runs the system association flow ([CompanionPairing.associate]) with
     * the app's wakeup scan and link out of the way: the app is paused right
     * before the chooser is launched (not when the association is requested,
     * because an existing association answers without showing a chooser) and
     * re-armed when the flow reports back.
     */
    fun associate(
        context: Context,
        onChooser: (IntentSender) -> Unit,
        onResult: (Boolean) -> Unit,
    ) {
        CompanionPairing.associate(
            context,
            onChooser = { launcher ->
                pause(context)
                onChooser(launcher)
            },
            onResult = { ok ->
                resume(context)
                onResult(ok)
            },
        )
    }

    /** Call right before launching the system chooser. */
    fun pause(context: Context) {
        val app = context.applicationContext
        if (!BleWakeup.suppressed) {
            BleWakeup.pause(app)
            Log.d(TAG, "chooser: wakeup scan paused")
        }
        // Drop the live link so the brush starts advertising again. Stopping
        // the service does not re-arm the wakeup scan while paused
        // (BrushService.refreshWakeup -> BleWakeup.register returns false).
        if (BrushBus.state.value.connected || BrushBus.state.value.connecting ||
            prefs(app)?.hasDevice == true
        ) {
            runCatching { app.stopService(Intent(app, BrushService::class.java)) }
        }
        // On some phones (OPPO/OnePlus: com.heytap.accessory) a system service
        // keeps the ACL link alive after the app disconnects, so the brush
        // keeps not advertising. Removing the bond is the one thing measured
        // to drop that link (CONNECTION_TERMINATED_BY_LOCAL_HOST); the app
        // re-bonds on the next connect.
        prefs(app)?.deviceAddress?.let { address ->
            BleBond.requestRemove(app, address)
            Log.d(TAG, "chooser: bond removal requested for $address")
        }
    }

    /** Call when the chooser result arrives (and on ON_RESUME as a fallback). */
    fun resume(context: Context) {
        if (!BleWakeup.suppressed) return
        val app = context.applicationContext
        val hasDevice = prefs(app)?.hasDevice == true
        if (hasDevice) BleWakeup.resume(app) else BleWakeup.suppressed = false
        Log.d(TAG, "chooser closed: wakeup scan re-armed (hasDevice=$hasDevice)")
    }
}
