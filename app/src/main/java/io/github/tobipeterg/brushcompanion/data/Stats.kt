package io.github.tobipeterg.brushcompanion.data

import java.time.LocalDate
import java.time.ZoneId

data class DaySummary(val date: LocalDate, val sessions: Int, val seconds: Int)

data class Stats(
    val totalSessions: Int = 0,
    val todaySessions: Int = 0,
    val todaySeconds: Int = 0,
    val last7: List<DaySummary> = emptyList(),
    val last7Sessions: Int = 0,
    val avgDuration7: Int = 0,
    val streak: Int = 0,
    val last: Session? = null,
    val last7Seconds: Int = 0,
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
        val days = (6 downTo 0).map { DaySummary(today.minusDays(it.toLong()), 0, 0) }
        return Stats(last7 = days)
    }
    val byDay = active.groupBy { logicalDate(it.startedAt, zone, dayStartHour) }
    val last7 = (6 downTo 0).map { offset ->
        val d = today.minusDays(offset.toLong())
        val list = byDay[d].orEmpty()
        DaySummary(d, list.size, list.sumOf { it.duration })
    }
    val weekDates = (0..6).map { today.minusDays(it.toLong()) }.toSet()
    val weekSessions = byDay.filterKeys { it in weekDates }.values.flatten()
    var streak = 0
    var cursor = if (byDay[today].isNullOrEmpty()) today.minusDays(1) else today
    while (!byDay[cursor].isNullOrEmpty()) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return Stats(
        totalSessions = active.size,
        todaySessions = byDay[today]?.size ?: 0,
        todaySeconds = byDay[today]?.sumOf { it.duration } ?: 0,
        last7 = last7,
        last7Sessions = weekSessions.size,
        last7Seconds = weekSessions.sumOf { it.duration },
        avgDuration7 = if (weekSessions.isEmpty()) 0 else weekSessions.sumOf { it.duration } / weekSessions.size,
        streak = streak,
        last = active.maxByOrNull { it.startedAt },
        totalSeconds = active.sumOf { it.duration },
    )
}
