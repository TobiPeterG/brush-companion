package io.github.tobipeterg.brushcompanion.ble

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import io.github.tobipeterg.brushcompanion.BrushCompanionApp
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.ha.HaSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One connection session to the paired toothbrush: connects, reads state,
 * streams the brushing session, stores the finished session and pushes it to
 * Home Assistant. It is started on demand (by the app or by the pending-intent
 * scan when the brush advertises) and stops itself when the brush goes away or
 * stays idle for [IDLE_STOP_MS] without brushing.
 */
class BrushService : Service(), BrushProtocol.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var client: BrushProtocol
    private lateinit var app: BrushCompanionApp
    private lateinit var haSync: HaSync
    private var connectionJob: Job? = null
    private var idleJob: Job? = null
    private var lastBrushing: Boolean = false
    private var brushingNotificationShown = false
    /** Set in [onDestroy]: the link state must not post anything any more. */
    @Volatile
    private var destroyed = false
    private val serviceGate = ChangeGate(SERVICE_NOTIF_HEARTBEAT_MS)
    private val brushingGate = ChangeGate(SERVICE_NOTIF_HEARTBEAT_MS)
    private var lastBatteryKey: String = ""
    private var lastBatteryAt: Long = 0L

    companion object {
        private const val TAG = "BrushService"

        /**
         * Set while the service is alive; lets the UI ask for a history
         * backfill and await its end, so the reported count is final.
         */
        @Volatile
        var backfillRequester: (suspend () -> Unit)? = null

        /** How long the service stays connected without brushing before it stops. */
        const val IDLE_STOP_MS = 90_000L

        /** Rebuild a notification even when its text did not change, at most this often. */
        private const val SERVICE_NOTIF_HEARTBEAT_MS = 10_000L

        /** Record the battery at most this often while its level is unchanged. */
        private const val BATTERY_RECORD_INTERVAL_MS = 15 * 60_000L

        /** Re-register the wakeup scan whenever the service ends. */
        private fun refreshWakeup(context: BrushCompanionApp) {
            if (context.prefs.hasDevice) BleWakeup.register(context)
        }
    }

    override fun onCreate() {
        super.onCreate()
        app = application as BrushCompanionApp
        client = BrushProtocolFactory.create(this)
        client.listener = this
        client.isSessionKnown = { id -> app.store.isSessionKnown(id) }
        haSync = HaSync(app.prefs, app.store)
        backfillRequester = { withContext(Dispatchers.Default) { client.backfill() } }
        BrushNotifications.ensureChannels(this)
        startForegroundWithNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // The system chooser is searching: do not connect, the brush has to
        // stay visible for the chooser (see CompanionChooser).
        if (BleWakeup.suppressed) {
            stopSelf()
            return START_NOT_STICKY
        }
        val address = app.prefs.deviceAddress
        if (address != null) {
            connectionJob?.cancel()
            connectionJob = scope.launch {
                if (client.connect(address)) {
                    client.requestNewestSession()
                    armIdleStop()
                } else {
                    stopSelf()
                }
            }
        } else {
            stopSelf()
        }
        // Do not restart on a kill: the wakeup scan starts us again when the brush appears.
        return START_NOT_STICKY
    }

    /**
     * Stop the service when no brushing is happening for a while, or when the
     * link is gone. Called once a connection attempt has finished; the loop
     * only ever stops the service after it observed [IDLE_STOP_MS] of
     * non-brushing with a live link (or a lost link), so a slow connect is
     * never aborted.
     */
    private fun armIdleStop() {
        idleJob?.cancel()
        idleJob = scope.launch {
            while (true) {
                delay(5_000)
                when (ServicePolicies.idleTick(BrushBus.state.value)) {
                    IdleAction.CONTINUE -> continue
                    IdleAction.STOP -> break
                    IdleAction.WAIT_IDLE -> {
                        delay(IDLE_STOP_MS)
                        if (ServicePolicies.afterIdleWindow(BrushBus.state.value) == IdleAction.STOP) break
                    }
                }
            }
            stopSelf()
        }
    }

    override fun onStateChanged(state: BrushState) {
        // destroy() publishes the disconnected state; the service is gone by
        // then and must not post its notification again (it would outlive the
        // foreground notification the system already removed).
        if (destroyed) return
        val nowBrushing = state.isBrushing
        if (lastBrushing && !nowBrushing) {
            scope.launch {
                delay(2_000)
                client.requestNewestSession()
            }
        }
        lastBrushing = nowBrushing
        updateNotification(state)
        // The link is gone and no connect attempt is running: stop the
        // service right away. Otherwise the foreground notification (and the
        // foreground state) sit there until the idle loop wakes up.
        if (ServicePolicies.linkLost(state, connectionActive = connectionJob?.isActive == true)) {
            stopSelf()
            return
        }
        if (state.connected) {
            val battery = state.battery
            val charging = state.handleState == "charge"
            if (battery != null) {
                val key = "$battery|$charging"
                val now = System.currentTimeMillis()
                if (key != lastBatteryKey || now - lastBatteryAt > BATTERY_RECORD_INTERVAL_MS) {
                    lastBatteryKey = key
                    lastBatteryAt = now
                    scope.launch {
                        val sample = app.store.noteBattery(battery, charging = charging)
                        if (sample != null && app.prefs.hasHa) haSync.pushBattery(sample)
                    }
                }
            }
        }
    }

    /**
     * Update the notifications. Sensor frames arrive several times a second,
     * so a notification is only rebuilt when its visible content changed
     * (or at most every few seconds as a heartbeat).
     */
    private fun updateNotification(state: BrushState) {
        val nm = getSystemService(NotificationManager::class.java)
        val now = System.currentTimeMillis()

        if (ServicePolicies.serviceNoticeActive(state)) {
            val serviceKey = "${state.connected}|${state.connecting}|${state.battery}|${state.brushHeadSessionsLeft}"
            if (serviceGate.shouldEmit(serviceKey, now)) {
                nm.notify(BrushNotifications.NOTIF_SERVICE, BrushNotifications.serviceNotification(this, state))
            }
        }

        if (state.isBrushing) {
            val elapsed = state.brushingTime ?: 0
            val brushingKey = "$elapsed|${state.mode}|${state.pressureAlarm}|${state.routineLength}"
            if (brushingGate.shouldEmit(brushingKey, now)) {
                nm.notify(BrushNotifications.NOTIF_BRUSHING, BrushNotifications.brushingNotification(this, state))
            }
            brushingNotificationShown = true
        } else if (brushingNotificationShown) {
            nm.cancel(BrushNotifications.NOTIF_BRUSHING)
            brushingNotificationShown = false
            brushingGate.reset()
        }
    }

    override fun onSession(session: Session) {
        scope.launch {
            app.store.upsert(session)
            app.store.noteSessionHead(session)
            if (app.prefs.hasHa) {
                haSync.pushNewSessions(listOf(session))
            }
        }
    }

    override fun onBrushHead(head: BrushHead) {
        scope.launch {
            val merged = app.store.noteBrushHead(head)
            if (app.prefs.hasHa) haSync.pushBrushHeads(listOf(merged))
        }
    }

    private fun startForegroundWithNotification() {
        // The service is started to connect: a snapshot restored from the
        // last run is disconnected, but the attempt is about to begin.
        val state = BrushBus.state.value
        val shown = if (state.connected || state.connecting) state
        else state.copy(link = state.link.copy(connecting = true))
        val notif = BrushNotifications.serviceNotification(this, shown)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                BrushNotifications.NOTIF_SERVICE, notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
            )
        } else {
            startForeground(BrushNotifications.NOTIF_SERVICE, notif)
        }
    }

    override fun onDestroy() {
        destroyed = true
        backfillRequester = null
        connectionJob?.cancel()
        idleJob?.cancel()
        getSystemService(NotificationManager::class.java).apply {
            cancel(BrushNotifications.NOTIF_BRUSHING)
            cancel(BrushNotifications.NOTIF_SERVICE)
        }
        client.destroy()
        scope.cancel()
        // Listen for the next advertisement again.
        refreshWakeup(app)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
