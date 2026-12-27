package io.github.tobipeterg.brushcompanion.ha

import io.github.tobipeterg.brushcompanion.data.BatterySample
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.HabitEntry
import io.github.tobipeterg.brushcompanion.data.Prefs
import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.data.BrushStore

/** Outcome of a sync step, rendered by the UI with localized strings. */
sealed interface SyncOutcome {
    /** The connection worked; [name] is the device name the integration reported, if any. */
    data class Checked(val name: String?) : SyncOutcome

    /**
     * A full sync finished. The first three counts are what was pushed to Home
     * Assistant, the last two what came back as new local records.
     */
    data class Synced(
        val sessions: Int,
        val habits: Int,
        val heads: Int,
        val importedSessions: Int,
        val importedHabits: Int,
    ) : SyncOutcome
}

/**
 * Raised when a sync step needs a Home Assistant connection that was never
 * set up. A distinct type instead of a message string, so the UI does not
 * have to compare texts to tell "not configured" from a network failure.
 */
class SyncNotConfiguredException : Exception("Home Assistant is not configured")

/** Coordinates pushing local data to Home Assistant and pulling existing data back. */
class HaSync(private val prefs: Prefs, private val store: BrushStore) {

    private fun api(): HomeAssistantApi? {
        val url = prefs.haUrl ?: return null
        val token = prefs.haToken ?: return null
        return HomeAssistantApi(url, token)
    }

    private fun notConfigured(): Result<Nothing> =
        Result.failure(SyncNotConfiguredException())

    suspend fun check(): Result<SyncOutcome.Checked> {
        val api = api() ?: return notConfigured()
        return api.check().map { SyncOutcome.Checked(it.takeIf { n -> n != "ok" }) }
    }

    suspend fun pushNewSessions(sessions: List<Session>): Result<Unit> =
        api()?.pushSessions(sessions) ?: notConfigured()

    suspend fun pushHabits(habits: List<HabitEntry>): Result<Unit> =
        api()?.pushHabits(habits) ?: notConfigured()

    suspend fun pushBrushHeads(heads: List<BrushHead>): Result<Unit> =
        api()?.pushBrushHeads(heads) ?: notConfigured()

    suspend fun pushBattery(sample: BatterySample): Result<Unit> =
        api()?.pushBattery(sample) ?: notConfigured()

    /**
     * Full two-way sync: push all local data to Home Assistant, then pull what
     * Home Assistant has and merge it into the local store. Runs right after
     * the connection is set up and from the manual sync button.
     *
     * Both sides end up with the union of their records, local data winning on
     * a shared key (the integration stores pushes by key with the same rule).
     */
    suspend fun syncAll(): Result<SyncOutcome.Synced> {
        val api = api() ?: return notConfigured()
        return runCatchingCancellable {
            val sessions = store.sessions.value
            val habits = store.habits.value
            val heads = store.heads.value
            api.pushSessions(sessions).getOrThrow()
            api.pushHabits(habits).getOrThrow()
            api.pushBrushHeads(heads).getOrThrow()
            store.battery.value.lastOrNull()?.let { api.pushBattery(it).getOrThrow() }
            val remoteSessions = api.fetchSessions().getOrThrow()
            val remoteHabits = api.fetchHabits().getOrThrow()
            val addedSessions = store.mergeFromHa(remoteSessions)
            val addedHabits = store.mergeHabitsFromHa(remoteHabits)
            SyncOutcome.Synced(
                sessions = sessions.size,
                habits = habits.size,
                heads = heads.size,
                importedSessions = addedSessions,
                importedHabits = addedHabits,
            )
        }
    }
}
