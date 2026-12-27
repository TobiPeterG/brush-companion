package io.github.tobipeterg.brushcompanion

import android.app.Application
import android.util.Log
import io.github.tobipeterg.brushcompanion.ble.BrushBus
import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.ble.brushStateFromSnapshot
import io.github.tobipeterg.brushcompanion.ble.toSnapshotJson
import io.github.tobipeterg.brushcompanion.data.Prefs
import io.github.tobipeterg.brushcompanion.data.BrushStore
import java.io.File
import java.util.Date

class BrushCompanionApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var store: BrushStore
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        store = BrushStore(this)
        store.load()
        installCrashRecorder()
        restoreLastDeviceState()
    }

    /**
     * The connection state lives only in memory while the service is connected.
     * After the process was killed, seed [BrushBus] with the last persisted
     * snapshot so model, counters, selected mode etc. stay visible; the link
     * itself is always disconnected until the brush connects again. Every new
     * state with real device data is written back.
     */
    private fun restoreLastDeviceState() {
        var lastJson: String? = prefs.lastDeviceState
        var lastAt = 0L
        prefs.lastDeviceState?.let { json ->
            brushStateFromSnapshot(json)?.let { BrushBus.set(it) }
        }
        BrushBus.onChanged = { state ->
            if (state.model != null || state.connected) {
                val json = state.toSnapshotJson()
                // Sensor frames arrive several times a second; only write when
                // the snapshot content actually changed (and not more than
                // once per second), so the preferences file is not rewritten
                // on every notification.
                val now = System.currentTimeMillis()
                if (json != lastJson && now - lastAt >= 1000L) {
                    lastJson = json
                    lastAt = now
                    prefs.lastDeviceState = json
                }
            }
        }
    }

    /**
     * Android only logs uncaught exceptions to logcat, which is lost once the
     * process is gone. Keep the last one in a file so the debug screen can
     * show it. Native crashes (and processes killed by the system) never reach
     * this handler; for those use `adb logcat -b crash` or the tombstone.
     */
    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                File(filesDir, CRASH_FILE).writeText(
                    buildString {
                        appendLine("time: ${Date()}")
                        appendLine("thread: ${thread.name}")
                        appendLine("version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        append(error.stackTraceToString())
                    }
                )
                Log.e("BrushCompanionCrash", "uncaught exception", error)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    companion object {
        const val CRASH_FILE = "last_crash.txt"
    }
}
