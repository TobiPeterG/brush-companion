package io.github.tobipeterg.brushcompanion.data

import org.json.JSONObject
import java.time.Instant

/** One brushing session, either observed locally or imported from HA. */
data class Session(
    val key: String,
    val sessionId: Int,
    val startedAt: Long,
    val duration: Int,
    val routineLength: Int,
    val mode: String? = null,
    val intensity: String? = null,
    val pressureSeconds: Double? = null,
    // Brush head that was on the handle for this session (from record kind 4).
    val brushHeadSerial: String? = null,
    val brushHeadType: String? = null,
    val brushHeadUsage: Int? = null,
    // Handle clock stamp at session start, kept for judging the chain of clocks.
    val handledStamp: Long? = null,
    val source: String = "app",
    /** Set by the user to leave the session out of all statistics (kept in the list). */
    val ignored: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("key", key)
        put("session_id", sessionId)
        put("started_at", startedAt)
        put("duration", duration)
        put("routine_length", routineLength)
        put("mode", mode ?: JSONObject.NULL)
        put("intensity", intensity ?: JSONObject.NULL)
        put("pressure_seconds", pressureSeconds ?: JSONObject.NULL)
        put("brushhead_serial", brushHeadSerial ?: JSONObject.NULL)
        put("brushhead_type", brushHeadType ?: JSONObject.NULL)
        put("brushhead_usage", brushHeadUsage ?: JSONObject.NULL)
        put("handle_stamp", handledStamp ?: JSONObject.NULL)
        put("source", source)
        if (ignored) put("ignored", true)
    }

    /** Payload for the Home Assistant service call. */
    fun toHaJson(): JSONObject = JSONObject().apply {
        put("key", key)
        put("session_id", sessionId)
        put("started_at", Instant.ofEpochMilli(startedAt).toString())
        put("duration", duration)
        put("routine_length", routineLength)
        put("mode", mode ?: JSONObject.NULL)
        put("intensity", intensity ?: JSONObject.NULL)
        if (pressureSeconds != null) put("pressure_seconds", pressureSeconds)
        if (brushHeadSerial != null) put("brushhead_serial", brushHeadSerial)
        if (brushHeadType != null) put("brushhead_type", brushHeadType)
        if (brushHeadUsage != null) put("brushhead_usage", brushHeadUsage)
        // Always sent: restoring a session has to clear the flag in HA too.
        put("ignored", ignored)
    }

    companion object {
        private fun JSONObject.optDoubleOrNull(key: String): Double? =
            if (has(key) && !isNull(key)) optDouble(key) else null

        private fun JSONObject.optIntOrNull(key: String): Int? =
            if (has(key) && !isNull(key)) optInt(key) else null

        private fun JSONObject.optLongOrNull(key: String): Long? =
            if (has(key) && !isNull(key)) optLong(key) else null

        fun fromJson(o: JSONObject): Session = Session(
            key = o.optString("key"),
            sessionId = o.optInt("session_id"),
            startedAt = o.optLong("started_at"),
            duration = o.optInt("duration"),
            routineLength = o.optInt("routine_length", 120),
            mode = o.optStringOrNull("mode"),
            intensity = o.optStringOrNull("intensity"),
            pressureSeconds = o.optDoubleOrNull("pressure_seconds"),
            brushHeadSerial = o.optStringOrNull("brushhead_serial"),
            brushHeadType = o.optStringOrNull("brushhead_type"),
            brushHeadUsage = o.optIntOrNull("brushhead_usage"),
            handledStamp = o.optLongOrNull("handle_stamp"),
            source = o.optString("source", "app"),
            ignored = o.optBoolean("ignored", false),
        )

        /** Parses the JSON the HA integration returns (started_at is an ISO timestamp). */
        fun fromHaJson(o: JSONObject): Session? {
            val key = o.optString("key").takeIf { it.isNotEmpty() } ?: return null
            val startedRaw = o.optString("started_at", "")
            val started = runCatching { Instant.parse(startedRaw).toEpochMilli() }.getOrNull()
                ?: return null
            return Session(
                key = key,
                sessionId = o.optInt("session_id"),
                startedAt = started,
                duration = o.optInt("duration"),
                routineLength = o.optInt("routine_length", 120),
                mode = o.optStringOrNull("mode"),
                intensity = o.optStringOrNull("intensity"),
                pressureSeconds = o.optDoubleOrNull("pressure_seconds"),
                brushHeadSerial = o.optStringOrNull("brushhead_serial"),
                brushHeadType = o.optStringOrNull("brushhead_type"),
                brushHeadUsage = o.optIntOrNull("brushhead_usage"),
                source = "ha",
            )
        }
    }
}

fun JSONObject.optStringOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key).takeIf { it.isNotEmpty() && it != "null" }
}

/** A daily habit such as flossing, tracked alongside the brushing data. */
data class HabitEntry(
    val date: String,
    val habit: String,
    val done: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("date", date)
        put("habit", habit)
        put("done", done)
    }

    companion object {
        fun fromJson(o: JSONObject): HabitEntry = HabitEntry(
            date = o.optString("date"),
            habit = o.optString("habit"),
            done = o.optBoolean("done", true),
        )
    }
}

/** The habits the app offers on the dashboard. */
object Habits {
    const val FLOSS = "floss"
    const val MOUTHWASH = "mouthwash"
    const val INTERDENTAL = "interdental"

    val all = listOf(FLOSS, MOUTHWASH, INTERDENTAL)
}

/**
 * A physical brush head (identified by its NFC tag id). Usage and limit come
 * from the handle; the usage is kept monotonic because a head can move
 * between handles.
 */
data class BrushHead(
    val serial: String,
    val type: String? = null,
    val kindFamily: String? = null,
    val usageSeconds: Int? = null,
    val limitSeconds: Int? = null,
    val firstSeen: Long = 0L,
    val lastSeen: Long = 0L,
    val sessions: Int = 0,
) {
    val wearPercent: Float?
        get() {
            val u = usageSeconds ?: return null
            return wearPercent(u, limitSeconds ?: DEFAULT_LIMIT_SECONDS)
        }

    val sessionsLeft: Int?
        get() {
            val u = usageSeconds ?: return null
            return sessionsLeft(u, limitSeconds ?: DEFAULT_LIMIT_SECONDS)
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("serial", serial)
        put("type", type ?: JSONObject.NULL)
        put("kind_family", kindFamily ?: JSONObject.NULL)
        put("usage_seconds", usageSeconds ?: JSONObject.NULL)
        put("limit_seconds", limitSeconds ?: JSONObject.NULL)
        put("first_seen", firstSeen)
        put("last_seen", lastSeen)
        put("sessions", sessions)
    }

    companion object {
        const val DEFAULT_LIMIT_SECONDS = 21600 // 6 h, what every head reports

        fun fromJson(o: JSONObject): BrushHead = BrushHead(
            serial = o.optString("serial"),
            type = o.optStringOrNull("type"),
            kindFamily = o.optStringOrNull("kind_family"),
            usageSeconds = if (o.has("usage_seconds") && !o.isNull("usage_seconds")) o.optInt("usage_seconds") else null,
            limitSeconds = if (o.has("limit_seconds") && !o.isNull("limit_seconds")) o.optInt("limit_seconds") else null,
            firstSeen = o.optLong("first_seen", 0),
            lastSeen = o.optLong("last_seen", 0),
            sessions = o.optInt("sessions", 0),
        )
    }
}


/**
 * Wear of a brush head in percent, capped at 100. Single source for the
 * protocol layer, [BrushHead] and the UI.
 */
fun wearPercent(usageSeconds: Int, limitSeconds: Int): Float? {
    if (limitSeconds <= 0) return null
    return (usageSeconds * 100f / limitSeconds).coerceAtMost(100f)
}

/**
 * Rough number of brushing sessions left on a head. Uses [routineSeconds]
 * when the routine length of the handle is known, 2 minutes otherwise.
 */
fun sessionsLeft(usageSeconds: Int, limitSeconds: Int, routineSeconds: Int = 120): Int {
    val routine = if (routineSeconds > 0) routineSeconds else 120
    return (limitSeconds - usageSeconds).coerceAtLeast(0) / routine
}
