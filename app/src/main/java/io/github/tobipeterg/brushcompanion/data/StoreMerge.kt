package io.github.tobipeterg.brushcompanion.data

/**
 * Pure merge rules of the local store, kept free of Android and file I/O so
 * they can be unit tested directly.
 */

/** Adds sessions that are not known yet (by key); returns the merged list and how many were new. */
fun mergeSessionsById(current: List<Session>, incoming: List<Session>): Pair<List<Session>, Int> {
    val byKey = current.associateBy { it.key }.toMutableMap()
    var added = 0
    for (s in incoming) {
        if (!byKey.containsKey(s.key)) {
            byKey[s.key] = s
            added++
        }
    }
    return byKey.values.sortedByDescending { it.startedAt } to added
}

/** Adds done habit entries that are not stored yet; returns the merged list and whether it changed. */
fun mergeHabits(current: List<HabitEntry>, incoming: List<HabitEntry>): Pair<List<HabitEntry>, Boolean> {
    val byKey = current.associateBy { it.date to it.habit }.toMutableMap()
    var changed = false
    for (h in incoming) {
        if (h.done && !byKey.containsKey(h.date to h.habit)) {
            byKey[h.date to h.habit] = h
            changed = true
        }
    }
    return byKey.values.toList() to changed
}

/**
 * Merge a reported brush head into the tracked one. Usage only grows
 * (a head can move between handles), the limit is kept as reported.
 */
fun mergeBrushHead(existing: BrushHead?, reported: BrushHead, now: Long): BrushHead =
    if (existing == null) {
        reported.copy(firstSeen = if (reported.firstSeen == 0L) now else reported.firstSeen, lastSeen = now)
    } else {
        existing.copy(
            type = reported.type ?: existing.type,
            kindFamily = reported.kindFamily ?: existing.kindFamily,
            usageSeconds = maxOfOrNull(existing.usageSeconds, reported.usageSeconds),
            limitSeconds = reported.limitSeconds ?: existing.limitSeconds,
            lastSeen = now,
        )
    }

/** Count a session for the head it was brushed with and advance its usage. */
fun countSessionForHead(existing: BrushHead, session: Session, now: Long): BrushHead =
    existing.copy(
        sessions = existing.sessions + 1,
        usageSeconds = maxOfOrNull(existing.usageSeconds, session.brushHeadUsage),
        type = session.brushHeadType ?: existing.type,
        lastSeen = now,
    )

private fun maxOfOrNull(a: Int?, b: Int?): Int? = when {
    a == null -> b
    b == null -> a
    else -> maxOf(a, b)
}
