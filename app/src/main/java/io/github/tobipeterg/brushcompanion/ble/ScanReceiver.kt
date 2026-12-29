package io.github.tobipeterg.brushcompanion.ble

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.tobipeterg.brushcompanion.BrushCompanionApp

/** Delivered by the pending-intent scan when the brush advertises. */
class ScanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_BRUSH_SEEN) return
        // The system chooser is searching: leave the advertisement to it.
        if (BleWakeup.suppressed) return
        val app = context.applicationContext as BrushCompanionApp
        if (!app.prefs.hasDevice) return
        if (BrushBus.state.value.connected || BrushBus.state.value.connecting) return
        val service = Intent(context, BrushService::class.java)
        runCatching { context.startForegroundService(service) }
            .onFailure { Log.w("ScanReceiver", "could not start BrushService", it) }
    }

    companion object {
        const val ACTION_BRUSH_SEEN = "io.github.tobipeterg.brushcompanion.action.BRUSH_SEEN"
    }
}
