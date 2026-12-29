package io.github.tobipeterg.brushcompanion.data

import java.time.LocalDate
import java.time.ZoneId

data class DaySummary(val date: LocalDate, val sessions: Int, val seconds: Int)

data class Stats(
    val totalSessions: Int = 0,
    val todaySessions: Int = 0,
    val todaySeconds: Int = 0,
    val last7: List<DaySummary> = emptyList(),
    val streak: Int = 0,
    val last: Session? = null,
    val last7Seconds: Int = 0,
    /** Average session length over the days in the current streak. */
    val avgStreakDuration: Int = 0,
    val totalSeconds: Int = 0,
)

fun computeStats(
    sessions: List<Session>,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
    dayStartHour: Int = 0,
): Stats {
    // Sessions the user ignored stay in the list but never count anywhere.
    val active = sessions.filterNot { it.ignored }
    if (active.isEmpty()) {
        val days = (7 downTo 1).map { DaySummary(today.minusDays(it.toLong()), 0, 0) }
        return Stats(last7 = days)
    }
    val byDay = active.groupBy { logicalDate(it.startedAt, zone, dayStartHour) }
    // The seven-day chart covers the last seven COMPLETED days: the current
    // day is still running and would show a gap in the chart until it is
    // over.
    val last7 = (7 downTo 1).map { offset ->
        val d = today.minusDays(offset.toLong())
        val list = byDay[d].orEmpty()
        DaySummary(d, list.size, list.sumOf { it.duration })
    }
    // The streak is the run of days with at least one session, ending today
    // when a session already happened today, otherwise ending yesterday.
    var streak = 0
    var cursor = if (byDay[today].isNullOrEmpty()) today.minusDays(1) else today
    var streakSeconds = 0
    while (true) {
        val list = byDay[cursor] ?: break
        streak++
        streakSeconds += list.sumOf { it.duration }
        cursor = cursor.minusDays(1)
    }
    return Stats(
        totalSessions = active.size,
        todaySessions = byDay[today]?.size ?: 0,
        todaySeconds = byDay[today]?.sumOf { it.duration } ?: 0,
        last7 = last7,
        last7Seconds = last7.sumOf { it.seconds },
        avgStreakDuration = if (streak == 0) 0 else streakSeconds / streak,
        streak = streak,
        last = active.maxByOrNull { it.startedAt },
        totalSeconds = active.sumOf { it.duration },
    )
}
