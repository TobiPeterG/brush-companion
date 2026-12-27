package io.github.tobipeterg.brushcompanion.data

import org.json.JSONObject
import kotlin.math.abs

/** One observed battery level at a point in time. */
data class BatterySample(
    val at: Long,
    val level: Int,
    val charging: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("at", at)
        put("level", level)
        put("charging", charging)
    }

    companion object {
        fun fromJson(o: JSONObject): BatterySample = BatterySample(
            at = o.optLong("at"),
            level = o.optInt("level"),
            charging = o.optBoolean("charging", false),
        )
    }
}

/** Result of looking at the battery history of the handle. */
data class BatteryForecast(
    /** Current level as reported by the handle. */
    val level: Int?,
    /** Average drop in percentage points per day while not charging. */
    val drainPerDay: Double?,
    /** Days until the level reaches [CHARGE_THRESHOLD] at the current drain. */
    val daysUntilCharge: Double?,
    /** Estimated epoch millis when the charge threshold is reached. */
    val chargeBy: Long?,
    /** Number of days the estimate is based on. */
    val basedOnDays: Int,
    /** True when [level] comes from the history, not from a live connection. */
    val fromHistory: Boolean = false,
)

/**
 * Estimate how fast the battery drains from a list of samples.
 *
 * Only pairs of samples outside the same charging phase are used: a drop
 * counts when the level fell between two samples that were not charging, or
 * when a sample stopped charging and is compared with the next lower sample.
 * The median of the observed rates ignores single outliers (e.g. a nearly
 * empty battery dropping quickly). Pure, so it is covered by unit tests.
 */
fun computeBatteryForecast(
    samples: List<BatterySample>,
    now: Long = System.currentTimeMillis(),
    chargeThreshold: Int = 20,
): BatteryForecast {
    if (samples.isEmpty()) return BatteryForecast(null, null, null, null, 0)
    val sorted = samples.sortedBy { it.at }
    val latest = sorted.last()
    val current = latest.level

    val rates = mutableListOf<Double>()
    // Build "discharge segments": runs between two charging events, compared
    // first-to-last sample of each run.
    val runs = mutableListOf<MutableList<BatterySample>>()
    var run = mutableListOf<BatterySample>()
    for (s in sorted) {
        if (s.charging) {
            if (run.size >= 2) runs.add(run)
            run = mutableListOf()
        } else {
            run.add(s)
        }
    }
    if (run.size >= 2) runs.add(run)

    for (r in runs) {
        val first = r.first()
        val last = r.last()
        val hours = (last.at - first.at) / 3_600_000.0
        val drop = first.level - last.level
        if (hours >= 6.0 && drop > 0) rates.add(drop / (hours / 24.0))
    }
    // Also use simple consecutive pairs for shorter histories.
    if (rates.isEmpty()) {
        for (i in 1 until sorted.size) {
            val a = sorted[i - 1]
            val b = sorted[i]
            if (a.charging || b.charging) continue
            val hours = (b.at - a.at) / 3_600_000.0
            val drop = a.level - b.level
            if (hours >= 1.0 && drop > 0) rates.add(drop / (hours / 24.0))
        }
    }

    val drain = if (rates.isEmpty()) null else rates.sorted()[rates.size / 2]
    val spanDays = if (sorted.size >= 2) {
        ((sorted.last().at - sorted.first().at) / 86_400_000.0).toInt().coerceAtLeast(0)
    } else 0

    if (drain == null || drain <= 0.0) {
        return BatteryForecast(current, null, null, null, spanDays)
    }
    val remaining = (current - chargeThreshold).coerceAtLeast(0)
    val days = remaining / drain
    val chargeBy = if (current > chargeThreshold) now + (days * 86_400_000.0).toLong() else now
    return BatteryForecast(
        level = current,
        drainPerDay = drain,
        daysUntilCharge = days,
        chargeBy = chargeBy,
        basedOnDays = spanDays,
    )
}

/**
 * Keeps battery history compact: the level is recorded when it changed or
 * when the last sample is older than [MAX_SAMPLE_GAP_MS]. If the level never
 * changed, the gap only extends the time span (so drain per day stays right).
 */
fun shouldRecordBattery(last: BatterySample?, level: Int, charging: Boolean, now: Long): Boolean {
    if (last == null) return true
    if (last.charging != charging) return true
    if (last.level != level) return true
    return abs(now - last.at) >= MAX_SAMPLE_GAP_MS
}

const val MAX_SAMPLE_GAP_MS = 6 * 3_600_000L
