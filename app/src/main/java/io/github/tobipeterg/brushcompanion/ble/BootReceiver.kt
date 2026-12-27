package io.github.tobipeterg.brushcompanion.ble

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.tobipeterg.brushcompanion.BrushCompanionApp

/**
 * Re-registers the wakeup scan after a reboot or an app update. A pending-intent
 * BLE scan does not survive either, so without this the brush would never wake
 * the app again until the user opened it.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val app = context.applicationContext as BrushCompanionApp
        if (app.prefs.hasDevice) {
            BleWakeup.register(context)
        }
    }
}
