package io.github.tobipeterg.brushcompanion.ble

/** What the idle-stop loop of [BrushService] should do after its check tick. */
enum class IdleAction {
    /** Wait for the next tick (connection attempt in progress). */
    CONTINUE,
    /** Link is live and not brushing: start counting the idle window. */
    WAIT_IDLE,
    /** Stop the service. */
    STOP,
}

/**
 * Pure decisions of the service lifecycle. Kept free of Android so the rules
 * that previously caused bugs (stopping during a slow connect, or the
 * per-frame notification spam) are covered by unit tests.
 */
object ServicePolicies {

    /**
     * Whether the ongoing notification belongs in the shade: only while the
     * link is up or a connection attempt is running. A disconnected state
     * must not be posted (a plain notification without the foreground-service
     * flag would outlive the service forever).
     */
    fun serviceNoticeActive(state: BrushState): Boolean = state.connected || state.connecting

    /**
     * True when the brush is disconnected and no connection attempt is in
     * progress, so the service has nothing left to stay alive for. The
     * foreground notification would otherwise outlive the connection until
     * the idle loop happens to wake up.
     */
    fun linkLost(state: BrushState, connectionActive: Boolean): Boolean =
        !connectionActive && !state.connected && !state.connecting

    /** Decision after the short check tick (every 5 s). */
    fun idleTick(state: BrushState): IdleAction = when {
        state.connecting -> IdleAction.CONTINUE
        !state.connected -> IdleAction.STOP
        !state.isBrushing -> IdleAction.WAIT_IDLE
        else -> IdleAction.CONTINUE
    }

    /**
     * Decision after the idle window ([BrushService.IDLE_STOP_MS]) has
     * elapsed: stop unless a brushing or a connection attempt is in progress.
     */
    fun afterIdleWindow(state: BrushState): IdleAction =
        if (state.isBrushing || state.connecting) IdleAction.CONTINUE else IdleAction.STOP
}

/**
 * Throttles repeating work (notifications) by visible content: an update is
 * emitted when the content key changes or when the heartbeat interval has
 * passed since the last emission.
 */
class ChangeGate(private val heartbeatMs: Long) {
    private var lastKey: String? = null
    private var lastAt: Long = 0L

    fun shouldEmit(key: String, now: Long): Boolean {
        if (key != lastKey || now - lastAt > heartbeatMs) {
            lastKey = key
            lastAt = now
            return true
        }
        return false
    }

    fun reset() {
        lastKey = null
        lastAt = 0L
    }
}
