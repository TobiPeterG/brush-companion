package io.github.tobipeterg.brushcompanion.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * JSON-file backed store for sessions, brush heads and habit tracking.
 * Small enough to keep everything in memory and rewrite the file on each change.
 */
class BrushStore(
    context: Context,
    /** Dispatcher for the file writes; injectable so tests can use a direct one. */
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val file = File(context.filesDir, "brush_store.json")
    private val mutex = Mutex()

    private val _sessions = MutableStateFlow<List<Session>>(emptyList())
    val sessions: StateFlow<List<Session>> = _sessions

    private val _habits = MutableStateFlow<List<HabitEntry>>(emptyList())
    val habits: StateFlow<List<HabitEntry>> = _habits

    private val _heads = MutableStateFlow<List<BrushHead>>(emptyList())
    val heads: StateFlow<List<BrushHead>> = _heads

    private val _battery = MutableStateFlow<List<BatterySample>>(emptyList())
    val battery: StateFlow<List<BatterySample>> = _battery

    /**
     * Reads the store file. Called once from [io.github.tobipeterg.brushcompanion.BrushCompanionApp.onCreate]
     * before any screen exists; the file holds at most a few thousand small
     * records, so the read is done synchronously to have the flows populated
     * from the first frame. Everything after this goes through [io].
     */
    fun load() {
        if (!file.exists()) return
        try {
            val root = JSONObject(file.readText())
            // Files written before schema versioning have no "version" field and
            // are version 1. Unknown newer versions still parse best-effort: all
            // fields are read by name with defaults, so extra keys are ignored.
            val version = root.optInt("version", 1)
            if (version > SCHEMA_VERSION) {
                Log.w(TAG, "store written by newer schema v$version (this build knows v$SCHEMA_VERSION)")
            }
            _sessions.value = parseArray(root, "sessions") { Session.fromJson(it) }
                .sortedByDescending { it.startedAt }
            _habits.value = parseArray(root, "habits") { HabitEntry.fromJson(it) }
            _heads.value = parseArray(root, "heads") { BrushHead.fromJson(it) }
            _battery.value = parseArray(root, "battery") { BatterySample.fromJson(it) }
        } catch (e: Exception) {
            Log.w(TAG, "could not read store", e)
        }
    }

    private fun <T> parseArray(root: JSONObject, key: String, parse: (JSONObject) -> T): List<T> {
        val arr = root.optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull {
            runCatching { parse(arr.getJSONObject(it)) }.getOrNull()
        }
    }

    /** Writes the store file on the IO dispatcher; never blocks the caller's thread. */
    private suspend fun persist(sessions: List<Session>, habits: List<HabitEntry>, heads: List<BrushHead>) {
        try {
            val root = JSONObject()
            root.put("version", SCHEMA_VERSION)
            root.put("sessions", JSONArray().apply { sessions.forEach { put(it.toJson()) } })
            root.put("habits", JSONArray().apply { habits.forEach { put(it.toJson()) } })
            root.put("heads", JSONArray().apply { heads.forEach { put(it.toJson()) } })
            root.put("battery", JSONArray().apply { _battery.value.forEach { put(it.toJson()) } })
            withContext(io) { file.writeText(root.toString()) }
        } catch (e: Exception) {
            Log.w(TAG, "could not write store", e)
        }
    }

    /** True when a session with this handle session id is already stored. */
    fun isSessionKnown(sessionId: Int): Boolean =
        _sessions.value.any { it.sessionId == sessionId && it.key.startsWith("stored-") }

    /** Adds or replaces a session. Returns true when the session was new. */
    suspend fun upsert(session: Session): Boolean = mutex.withLock {
        val current = _sessions.value
        val existing = current.firstOrNull { it.key == session.key }
        val isNew = existing == null
        // A session the handle reports again must not lose the "ignore" mark
        // the user set in the app.
        val merged = if (existing != null) session.copy(ignored = existing.ignored) else session
        val updated = if (isNew) {
            (current + merged).sortedByDescending { it.startedAt }
        } else {
            current.map { if (it.key == session.key) merged else it }
        }
        _sessions.value = updated
        persist(updated, _habits.value, _heads.value)
        isNew
    }

    /** Marks a session as ignored (or restores it) and persists the change. */
    suspend fun setSessionIgnored(key: String, ignored: Boolean) = mutex.withLock {
        val current = _sessions.value
        if (current.none { it.key == key && it.ignored != ignored }) return@withLock
        val updated = current.map { if (it.key == key) it.copy(ignored = ignored) else it }
        _sessions.value = updated
        persist(updated, _habits.value, _heads.value)
    }

    /** Merges sessions coming from Home Assistant, local ones win. */
    suspend fun mergeFromHa(incoming: List<Session>): Int = mutex.withLock {
        val (updated, added) = mergeSessionsById(_sessions.value, incoming)
        if (added > 0) {
            _sessions.value = updated
            persist(updated, _habits.value, _heads.value)
        }
        added
    }

    suspend fun setHabit(date: String, habit: String, done: Boolean) = mutex.withLock {
        val current = _habits.value.filterNot { it.date == date && it.habit == habit }
        val updated = if (done) current + HabitEntry(date, habit, true) else current
        _habits.value = updated
        persist(_sessions.value, updated, _heads.value)
    }

    /** Merges habit entries coming from Home Assistant; returns how many were new. */
    suspend fun mergeHabitsFromHa(incoming: List<HabitEntry>): Int = mutex.withLock {
        val before = _habits.value.size
        val (updated, changed) = mergeHabits(_habits.value, incoming)
        if (changed) {
            _habits.value = updated
            persist(_sessions.value, updated, _heads.value)
        }
        updated.size - before
    }

    /**
     * Note a brush head the handle reported. Usage only grows for a given
     * serial (it can move between handles), limit is kept as reported.
     */
    suspend fun noteBrushHead(head: BrushHead): BrushHead = mutex.withLock {
        val current = _heads.value
        val existing = current.firstOrNull { it.serial == head.serial }
        val merged = mergeBrushHead(existing, head, System.currentTimeMillis())
        val updated = current.filterNot { it.serial == head.serial } + merged
        _heads.value = updated.sortedByDescending { it.lastSeen }
        persist(_sessions.value, _habits.value, _heads.value)
        merged
    }

    /**
     * Record a battery observation, keeping the history compact: a sample is
     * stored when the level changed, the charging state changed or the last
     * sample is older than [MAX_SAMPLE_GAP_MS]. History is capped at
     * [MAX_BATTERY_SAMPLES] entries (oldest dropped).
     */
    suspend fun noteBattery(
        level: Int,
        charging: Boolean,
        now: Long = System.currentTimeMillis(),
    ): BatterySample? = mutex.withLock {
        val current = _battery.value
        val last = current.lastOrNull()
        if (!shouldRecordBattery(last, level, charging, now)) return@withLock null
        val sample = BatterySample(now, level, charging)
        _battery.value = (current + sample).takeLast(MAX_BATTERY_SAMPLES)
        persist(_sessions.value, _habits.value, _heads.value)
        sample
    }

    /** Count a session for the head it was brushed with and advance its usage to the record's value. */
    suspend fun noteSessionHead(session: Session) = mutex.withLock {
        val serial = session.brushHeadSerial ?: return@withLock
        val current = _heads.value
        val existing = current.firstOrNull { it.serial == serial } ?: return@withLock
        val updatedHead = countSessionForHead(existing, session, System.currentTimeMillis())
        val updated = current.map { if (it.serial == serial) updatedHead else it }
        _heads.value = updated
        persist(_sessions.value, _habits.value, updated)
    }

    companion object {
        private const val TAG = "BrushStore"
        private const val MAX_BATTERY_SAMPLES = 2000

        /** Schema version of the store file. Bump when a field changes meaning. */
        const val SCHEMA_VERSION = 1
    }
}
