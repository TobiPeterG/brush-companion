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
    data class Imported(val sessions: Int, val habits: Int) : SyncOutcome
    data class Exported(val sessions: Int, val habits: Int, val heads: Int) : SyncOutcome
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

    /** Pull everything from HA and merge into the local store. */
    suspend fun importFromHa(): Result<SyncOutcome.Imported> {
        val api = api() ?: return notConfigured()
        return runCatchingCancellable {
            val sessions = api.fetchSessions().getOrThrow()
            val habits = api.fetchHabits().getOrThrow()
            val added = store.mergeFromHa(sessions)
            store.mergeHabitsFromHa(habits)
            SyncOutcome.Imported(added, habits.size)
        }
    }

    /** Push everything local to HA (first connection). */
    suspend fun exportToHa(): Result<SyncOutcome.Exported> {
        val api = api() ?: return notConfigured()
        return runCatchingCancellable {
            val sessions = store.sessions.value
            val habits = store.habits.value
            val heads = store.heads.value
            api.pushSessions(sessions).getOrThrow()
            api.pushHabits(habits).getOrThrow()
            api.pushBrushHeads(heads).getOrThrow()
            store.battery.value.lastOrNull()?.let { api.pushBattery(it).getOrThrow() }
            SyncOutcome.Exported(sessions.size, habits.size, heads.size)
        }
    }
}
