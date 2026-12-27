package io.github.tobipeterg.brushcompanion.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Aggregates over the selected period, all derived from the stored sessions. */
data class Analytics(
    val from: LocalDate,
    val to: LocalDate,
    val days: List<DaySummary>,
    val sessions: Int,
    val totalSeconds: Int,
    val avgDuration: Int,
    val avgSessionsPerDay: Float,
    val daysWithBrushing: Int,
    val maxStreak: Int,
    val currentStreak: Int,
    val tooHardSeconds: Int,
    val tooHardSessions: Int,
    val pressureSessions: Int,
    val modeCounts: List<Pair<String, Int>>,
    val intensityCounts: List<Pair<String, Int>>,
    val avgSessionsPerWeekday: List<Float>,
    val longestSession: Int,
    val shortestSession: Int,
    /**
     * First day with a session inside this window, or the period start if
     * that is earlier. Averages (sessions per day, per weekday) divide by
     * this range, not by the empty time before the first session.
     */
    val observedFrom: LocalDate,
    /** Number of days from [observedFrom] to [to], both inclusive. */
    val observedDays: Int,
)

/**
 * Compute analytics for the [days]-day window ending at [today]. Pure, so it
 * can be tested with fixed dates.
 */
fun computeAnalytics(
    sessions: List<Session>,
    today: LocalDate,
    days: Int = 30,
    zone: ZoneId = ZoneId.systemDefault(),
    dayStartHour: Int = 0,
): Analytics {
    val from = today.minusDays((days - 1).toLong())
    val dayList = (0 until days).map { from.plusDays(it.toLong()) }
    // Sessions the user ignored are left out of every aggregate.
    val byDay = sessions
        .filterNot { it.ignored }
        .filter { logicalDate(it.startedAt, zone, dayStartHour) in from..today }
        .groupBy { logicalDate(it.startedAt, zone, dayStartHour) }

    // Averages must not include the empty time before the first session: a
    // 365-day window with three weeks of data would divide by 52 weeks. The
    // observed range starts at the later of the period start and the first
    // day with a session inside the window.
    val firstSession = byDay.keys.minOrNull()
    val observedFrom = if (firstSession != null && firstSession > from) firstSession else from
    val observedDays = (ChronoUnit.DAYS.between(observedFrom, today).toInt() + 1).coerceAtLeast(1)
    val observedDayList = dayList.filter { it >= observedFrom }

    val daySummaries = dayList.map { d ->
        val list = byDay[d].orEmpty()
        DaySummary(d, list.size, list.sumOf { it.duration })
    }
    val inWindow = byDay.values.flatten()
    val totalSeconds = inWindow.sumOf { it.duration }
    val sessionsCount = inWindow.size
    val daysWithBrushing = daySummaries.count { it.sessions > 0 }

    // Streaks within the period, and the current streak ending today.
    var maxStreak = 0
    var run = 0
    for (d in daySummaries) {
        if (d.sessions > 0) run++ else run = 0
        if (run > maxStreak) maxStreak = run
    }
    var current = 0
    var cursor = if (byDay[today].isNullOrEmpty()) today.minusDays(1) else today
    while (cursor >= from && !byDay[cursor].isNullOrEmpty()) {
        current++
        cursor = cursor.minusDays(1)
    }

    val withPressure = inWindow.filter { it.pressureSeconds != null }
    val modeCounts = inWindow.mapNotNull { it.mode }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        .map { it.key to it.value }
    val intensityCounts = inWindow.mapNotNull { it.intensity }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        .map { it.key to it.value }

    // Average sessions per weekday: sessions in the window per occurrence of that weekday.
    val weekdaySessions = DayOfWeek.entries.associateWith { 0 }.toMutableMap()
    for (s in inWindow) {
        val d = logicalDate(s.startedAt, zone, dayStartHour).dayOfWeek
        weekdaySessions[d] = (weekdaySessions[d] ?: 0) + 1
    }
    val weekdayDays = DayOfWeek.entries.associateWith { 0 }.toMutableMap()
    for (d in observedDayList) weekdayDays[d.dayOfWeek] = (weekdayDays[d.dayOfWeek] ?: 0) + 1
    val avgPerWeekday = DayOfWeek.entries.map { wd ->
        val total = weekdaySessions[wd] ?: 0
        val n = weekdayDays[wd]?.coerceAtLeast(1) ?: 1
        total.toFloat() / n
    }

    return Analytics(
        from = from,
        to = today,
        days = daySummaries,
        sessions = sessionsCount,
        totalSeconds = totalSeconds,
        avgDuration = if (sessionsCount == 0) 0 else totalSeconds / sessionsCount,
        avgSessionsPerDay = sessionsCount.toFloat() / observedDays,
        daysWithBrushing = daysWithBrushing,
        maxStreak = maxStreak,
        currentStreak = current,
        tooHardSeconds = withPressure.sumOf { it.pressureSeconds ?: 0.0 }.toInt(),
        tooHardSessions = withPressure.count { (it.pressureSeconds ?: 0.0) > 0.0 },
        pressureSessions = withPressure.size,
        modeCounts = modeCounts,
        intensityCounts = intensityCounts,
        avgSessionsPerWeekday = avgPerWeekday,
        longestSession = inWindow.maxOfOrNull { it.duration } ?: 0,
        shortestSession = inWindow.minOfOrNull { it.duration } ?: 0,
        observedFrom = observedFrom,
        observedDays = observedDays,
    )
}
