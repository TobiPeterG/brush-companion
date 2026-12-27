package io.github.tobipeterg.brushcompanion.data

/**
 * Handle clocks below this are not a real date: the handle started counting
 * from zero after its first setup (or the value was never set).
 */
const val DATED_TIMESTAMP_MIN = 1_500_000_000L

/** True when a handle timestamp is a plausible Unix time (seconds), not a raw counter. */
fun isDated(ts: Long): Boolean = ts >= DATED_TIMESTAMP_MIN
